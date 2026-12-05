// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.ByteArrayInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PortableArchiveIOTest {
    @Test
    fun boundedReadAcceptsExactLimitAndRejectsExcess() {
        val bytes = byteArrayOf(1, 2, 3, 4)
        assertArrayEquals(bytes, PortableArchiveIO.readBounded(ByteArrayInputStream(bytes), 4))
        assertThrows(IllegalArgumentException::class.java) {
            PortableArchiveIO.readBounded(ByteArrayInputStream(bytes), 3)
        }
    }

    @Test
    fun encryptedFamilyDetectionRejectsUnknownVersionAsLegacy() {
        val bytes = byteArrayOf(0x4f, 0x57, 0x44, 0x42, 0x7f)
        assertTrue(PortableArchiveIO.hasEncryptedMagic(bytes))
        assertFalse(PortableArchiveIO.hasEncryptedMagic(byteArrayOf(0x4f, 0x57, 0x44)))
        assertThrows(IllegalArgumentException::class.java) {
            PortableArchiveIO.decodeLegacy(bytes)
        }
    }

    @Test
    fun protectedRoundTripPreservesFieldsExactlyAndRequiresNewPasswordLength() {
        val fields = mapOf("firstNames" to "Zażółć", "notes" to "Linia 1\nLinia 2", "legacy" to "Ä…")
        val password = "test archive password".toCharArray()
        val envelope = PortableArchiveIO.encodeProtected(fields, password)
        assertTrue(PortableArchiveIO.hasEncryptedMagic(envelope))
        assertEquals(fields, PortableArchiveIO.decodeProtected(envelope, password))
        assertThrows(IllegalArgumentException::class.java) {
            PortableArchiveIO.encodeProtected(fields, "short".toCharArray())
        }
    }

    @Test
    fun legacyContactsRemainReadable() {
        val vcard = VCardCodec.encodeContact(mapOf("FN" to "Jan Kowalski", "N" to "Kowalski;Jan;;;"))
        val fields = PortableArchiveIO.decodeLegacy(vcard.toByteArray(Charsets.UTF_8))
        assertEquals("Jan", fields["firstNames"])
        assertEquals("Kowalski", fields["lastName"])
    }
}
