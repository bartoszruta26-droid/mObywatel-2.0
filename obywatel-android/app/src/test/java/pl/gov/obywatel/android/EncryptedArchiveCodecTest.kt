// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.security.GeneralSecurityException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class EncryptedArchiveCodecTest {
    private val payload = "BEGIN:VCARD\r\nFN:Zażółć\r\nEND:VCARD".toByteArray(Charsets.UTF_8)
    private val password = "test-only passphrase".toCharArray()

    @Test
    fun portableRoundTripAndRandomizedEnvelopes() {
        val first = EncryptedArchiveCodec.encrypt(payload, password)
        val second = EncryptedArchiveCodec.encrypt(payload, password)
        assertFalse(first.contentEquals(second))
        assertArrayEquals(payload, EncryptedArchiveCodec.decrypt(first, password))
        assertArrayEquals(payload, EncryptedArchiveCodec.decrypt(second, password))
    }

    @Test
    fun wrongPasswordAndChangedCiphertextAreRejected() {
        val envelope = EncryptedArchiveCodec.encrypt(payload, password)
        assertThrows(GeneralSecurityException::class.java) {
            EncryptedArchiveCodec.decrypt(envelope, "wrong passphrase".toCharArray())
        }
        val tampered = envelope.copyOf().apply {
            this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte()
        }
        assertThrows(GeneralSecurityException::class.java) {
            EncryptedArchiveCodec.decrypt(tampered, password)
        }
    }

    @Test
    fun changedHeaderAndTruncatedEnvelopeAreRejected() {
        val envelope = EncryptedArchiveCodec.encrypt(payload, password)
        val changedSalt = envelope.copyOf().apply { this[5] = (this[5].toInt() xor 1).toByte() }
        assertThrows(GeneralSecurityException::class.java) {
            EncryptedArchiveCodec.decrypt(changedSalt, password)
        }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedArchiveCodec.decrypt(envelope.copyOf(12), password)
        }
        val changedVersion = envelope.copyOf().apply { this[4] = 2 }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedArchiveCodec.decrypt(changedVersion, password)
        }
    }

    @Test
    fun invalidInputsFailBeforeCryptographicWork() {
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedArchiveCodec.encrypt(byteArrayOf(), password)
        }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedArchiveCodec.encrypt(payload, charArrayOf())
        }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedArchiveCodec.encrypt(payload, CharArray(1025))
        }
    }
}
