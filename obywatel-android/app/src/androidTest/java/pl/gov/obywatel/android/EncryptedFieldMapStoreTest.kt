// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.content.ContextWrapper
import android.util.AtomicFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.security.KeyStore
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EncryptedFieldMapStoreTest {
    private fun isolated(block: (Context, File, String, EncryptedFieldMapStore) -> Unit) {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val id = UUID.randomUUID().toString()
        val directory = File(app.cacheDir, "field-store-test-$id")
        check(directory.mkdirs())
        val context = object : ContextWrapper(app) {
            override fun getNoBackupFilesDir(): File = directory
        }
        val alias = "owd.test.field-store.$id"
        val file = File(directory, "fields.enc")
        try {
            block(context, file, alias, EncryptedFieldMapStore(alias, file.name))
        } finally {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) }
            directory.deleteRecursively()
        }
    }

    @Test
    fun roundTripAndInterruptedReplacementPreservePriorData() = isolated { context, file, _, store ->
        assertTrue(store.loadStrict(context).isEmpty())
        val before = mapOf("test" to mapOf("notes" to "Łódź", "empty" to ""))
        store.save(context, before)
        assertEquals(before, store.loadStrict(context))
        val atomic = AtomicFile(file)
        val stream = atomic.startWrite()
        try {
            stream.write(byteArrayOf(1, 2, 3))
        } finally {
            atomic.failWrite(stream)
        }
        assertEquals(before, store.loadStrict(context))
        store.save(context, emptyMap())
        assertTrue(store.loadStrict(context).isEmpty())
    }

    @Test
    fun syntheticMailPasswordRoundTripPreservesAllCharacters() = isolated { context, file, alias, store ->
        val fixtures = listOf(
            "  synthetic Żółć ! @ # \\ \"  ",
            "  ",
            "🔑e\u0301",
            "x".repeat(1025)
        )
        for (fixture in fixtures) {
            val expected = mapOf("secret" to mapOf("account" to "fixture", "password" to fixture))
            store.save(context, expected)
            assertEquals(expected, store.loadStrict(context))
            // A fresh instance must read the same value after reconstruction.
            val reopened = EncryptedFieldMapStore(alias, file.name)
            assertEquals(fixture, reopened.loadStrict(context).getValue("secret").getValue("password"))
        }
    }

    @Test
    fun corruptExistingCiphertextCannotBeSilentlyOverwritten() = isolated { context, file, _, store ->
        store.save(context, mapOf("test" to mapOf("value" to "old")))
        val damaged = file.readBytes().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }
        file.writeBytes(damaged)
        assertThrows(Exception::class.java) { store.loadStrict(context) }
        assertThrows(Exception::class.java) { store.save(context, emptyMap()) }
        assertArrayEquals(damaged, file.readBytes())
    }

    @Test
    fun legacyNonceCiphertextFormatCanBeReadWithoutMigration() = isolated { context, file, alias, store ->
        val key = javax.crypto.KeyGenerator.getInstance("AES", "AndroidKeyStore").apply {
            init(android.security.keystore.KeyGenParameterSpec.Builder(alias,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                    android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding")
                .setRandomizedEncryptionRequired(true).build())
        }.generateKey()
        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key)
        file.writeBytes(cipher.iv + cipher.doFinal("""{"test":{"value":"legacy"}}""".toByteArray(Charsets.UTF_8)))
        assertEquals(mapOf("test" to mapOf("value" to "legacy")), store.loadStrict(context))
        store.save(context, mapOf("test" to mapOf("value" to "new")))
        assertEquals(mapOf("test" to mapOf("value" to "new")), store.loadStrict(context))
    }

    @Test
    fun missingKeyDoesNotGenerateReplacementOrOverwriteCiphertext() = isolated { context, file, alias, store ->
        store.save(context, mapOf("test" to mapOf("value" to "old")))
        val encrypted = file.readBytes()
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) }
        assertThrows(IllegalStateException::class.java) { store.loadStrict(context) }
        assertThrows(IllegalStateException::class.java) { store.save(context, emptyMap()) }
        assertArrayEquals(encrypted, file.readBytes())
        ks.load(null)
        assertFalse(ks.containsAlias(alias))
    }
}
