// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

/**
 * One independently encrypted field-map file. Existing wire format is unchanged:
 * 12-byte GCM nonce followed by ciphertext and authentication tag.
 * Each store must retain a single instance to serialize local read/write operations.
 * This is not a transaction across multiple stores.
 */
internal class EncryptedFieldMapStore(private val alias: String, private val filename: String) {
    private fun key(create: Boolean): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        check(create && !ks.containsAlias(alias)) { "Brak klucza zaszyfrowanego magazynu." }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true).build())
        }.generateKey()
    }

    private fun file(context: Context) = File(context.noBackupFilesDir, filename)
    private fun hasCommittedFile(file: File) = file.exists() || File(file.path + ".bak").exists()

    @Synchronized
    fun loadStrict(context: Context): Map<String, Map<String, String>> {
        val file = file(context)
        val encrypted = try {
            AtomicFile(file).readFully()
        } catch (missing: FileNotFoundException) {
            if (hasCommittedFile(file)) throw missing
            return emptyMap()
        }
        require(encrypted.size >= 28) { "Nieprawidłowy zaszyfrowany magazyn." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(false), GCMParameterSpec(128, encrypted.copyOfRange(0, 12)))
        val plaintext = cipher.doFinal(encrypted, 12, encrypted.size - 12)
        return try {
            val root = JSONObject(String(plaintext, Charsets.UTF_8))
            buildMap {
                root.keys().forEach { id ->
                    val item = root.getJSONObject(id)
                    put(id, buildMap {
                        item.keys().forEach { field ->
                            val value = item.get(field)
                            require(value is String) { "Nieprawidłowy typ pola magazynu." }
                            put(field, value)
                        }
                    })
                }
            }
        } finally {
            plaintext.fill(0)
        }
    }

    @Synchronized
    fun save(context: Context, data: Map<String, Map<String, String>>) {
        val file = file(context)
        val existing = hasCommittedFile(file)
        // Do not turn a failed read into a destructive replacement.
        if (existing) loadStrict(context)
        val root = JSONObject()
        data.forEach { (id, fields) ->
            val item = JSONObject()
            fields.forEach { (k, v) -> item.put(k, v) }
            root.put(id, item)
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(!existing))
        val plaintext = root.toString().toByteArray(Charsets.UTF_8)
        val encrypted = try { cipher.iv + cipher.doFinal(plaintext) } finally { plaintext.fill(0) }
        val atomic = AtomicFile(file)
        val stream = atomic.startWrite()
        try {
            stream.write(encrypted)
            atomic.finishWrite(stream)
        } catch (failure: Exception) {
            atomic.failWrite(stream)
            throw failure
        }
        check(loadStrict(context) == data) { "Nie potwierdzono zapisu magazynu." }
        if (filename != "automatic-recovery-config.enc") runCatching { AutomaticRecoveryStore.request(context) }
    }
}
