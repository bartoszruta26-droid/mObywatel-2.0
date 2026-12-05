// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.ByteArrayInputStream
import java.security.GeneralSecurityException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PortableArchiveDeviceTest {
    @Test
    fun androidCryptoProviderAuthenticatesPortableArchiveBeforeDecoding() {
        val fields = mapOf("firstNames" to "Test", "notes" to "Zażółć gęślą jaźń")
        val password = "test-only archive password".toCharArray()
        try {
            val encoded = PortableArchiveIO.encodeProtected(fields, password)
            val read = PortableArchiveIO.readForImport(ByteArrayInputStream(encoded))
            assertArrayEquals(encoded, read)
            assertEquals(fields, PortableArchiveIO.decodeProtected(read, password))
            val wrong = "test-only wrong password".toCharArray()
            try {
                assertThrows(GeneralSecurityException::class.java) {
                    PortableArchiveIO.decodeProtected(read, wrong)
                }
            } finally {
                wrong.fill(0.toChar())
            }
            read[read.lastIndex] = (read.last().toInt() xor 1).toByte()
            assertThrows(GeneralSecurityException::class.java) {
                PortableArchiveIO.decodeProtected(read, password)
            }
        } finally {
            password.fill(0.toChar())
        }
    }
}
