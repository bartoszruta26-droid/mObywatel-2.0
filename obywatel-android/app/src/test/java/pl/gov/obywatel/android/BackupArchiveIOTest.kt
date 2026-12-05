// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.ByteArrayInputStream
import java.security.GeneralSecurityException
import org.junit.Assert.*
import org.junit.Test

class BackupArchiveIOTest {
    private val fields = mapOf("firstNames" to "Test", "notes" to "Zażółć gęślą jaźń")
    private val password = "test-only passphrase".toCharArray()

    @Test
    fun encryptedBackupIsDetectedAndRestoredExactly() {
        val bytes = BackupArchiveIO.encodeEncrypted(fields, password)
        val input = BackupArchiveIO.read(ByteArrayInputStream(bytes))
        assertTrue(input is BackupArchiveIO.ImportInput.Encrypted)
        assertEquals(fields, BackupArchiveIO.decodeEncrypted(
            (input as BackupArchiveIO.ImportInput.Encrypted).envelope, password))
    }

    @Test
    fun legacyImportRemainsAvailable() {
        val bytes = VCardCodec.encodeArchive(fields).toByteArray(Charsets.UTF_8)
        val input = BackupArchiveIO.read(ByteArrayInputStream(bytes))
        assertEquals(fields, (input as BackupArchiveIO.ImportInput.Legacy).fields)
    }

    @Test
    fun rejectsWrongPasswordAndUnknownEnvelopeVersion() {
        val encrypted = BackupArchiveIO.encodeEncrypted(fields, password)
        assertThrows(GeneralSecurityException::class.java) {
            BackupArchiveIO.decodeEncrypted(encrypted, "not the password".toCharArray())
        }
        val unknown = encrypted.copyOf().apply { this[4] = 99 }
        val input = BackupArchiveIO.read(ByteArrayInputStream(unknown))
        assertTrue(input is BackupArchiveIO.ImportInput.Encrypted)
        assertThrows(IllegalArgumentException::class.java) {
            BackupArchiveIO.decodeEncrypted(unknown, password)
        }
    }

    @Test
    fun rejectsWeakLengthAndWhitespaceOnlyNewPasswords() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupArchiveIO.encodeEncrypted(fields, "short".toCharArray())
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupArchiveIO.encodeEncrypted(fields, CharArray(12) { ' ' })
        }
    }

    @Test
    fun boundedReadRejectsExtraBytesWithoutReturningPartialData() {
        val bytes = byteArrayOf(1, 2, 3, 4)
        assertArrayEquals(bytes, BackupArchiveIO.readBounded(ByteArrayInputStream(bytes), 4))
        assertThrows(IllegalArgumentException::class.java) {
            BackupArchiveIO.readBounded(ByteArrayInputStream(bytes), 3)
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupArchiveIO.read(ByteArrayInputStream(byteArrayOf()))
        }
    }
}
