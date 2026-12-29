// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.*
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.*

internal object VoiceArchive {
    private const val CHUNK = 262144
    private const val MAGIC = 0x564f4301
    private fun key(password: String, salt: ByteArray): SecretKeySpec {
        require(password.length >= 12) { "Hasło musi mieć co najmniej 12 znaków" }
        val spec = PBEKeySpec(password.toCharArray(), salt, 600000, 256)
        return try {
            SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        } finally { spec.clearPassword() }
    }

    private fun block(key: SecretKeySpec, mode: Int, index: Long, bytes: ByteArray, n: Int): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val nonce = ByteBuffer.allocate(12).putInt(MAGIC).putLong(index).array()
        cipher.init(mode, key, GCMParameterSpec(128, nonce))
        return cipher.doFinal(bytes, 0, n)
    }

    suspend fun seal(input: InputStream, target: OutputStream, password: String) {
        val salt = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val secret = key(password, salt)
        val out = DataOutputStream(target)
        out.writeInt(MAGIC)
        out.write(salt)
        val data = ByteArray(CHUNK)
        var index = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = input.read(data)
            if (n == 0) continue
            val encrypted = block(secret, Cipher.ENCRYPT_MODE, index++, data, n.coerceAtLeast(0))
            out.writeInt(encrypted.size)
            out.write(encrypted)
            if (n < 0) break
        }
        out.flush()
    }

    suspend fun open(source: InputStream, target: OutputStream, password: String) {
        val input = DataInputStream(source)
        require(input.readInt() == MAGIC) { "Nieznany format kopii głosów" }
        val salt = ByteArray(32).also { input.readFully(it) }
        val secret = key(password, salt)
        var index = 0L
        var total = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val size = input.readInt()
            require(size in 16..CHUNK + 16)
            val bytes = ByteArray(size).also { input.readFully(it) }
            val plain = block(secret, Cipher.DECRYPT_MODE, index++, bytes, size)
            if (plain.isEmpty()) break
            total += plain.size
            require(total <= 5600000000L)
            target.write(plain)
        }
        require(input.read() == -1)
    }
}
