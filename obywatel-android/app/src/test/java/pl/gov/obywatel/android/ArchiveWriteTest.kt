// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream

class ArchiveWriteTest {
    @Test fun verifiesMultiBufferWriteAndFallback() {
        val data = ByteArray(50001) { it.toByte() }
        val target = ByteArrayOutputStream()
        val modes = mutableListOf<String>()
        ArchiveWrite.verified(data, {
            modes.add(it)
            if (it == "wt") throw java.io.FileNotFoundException()
            target
        }, { target.toByteArray().inputStream() })
        assertEquals(listOf("wt", "w"), modes)
        assertArrayEquals(data, target.toByteArray())
    }

    @Test fun rejectsEmptyTruncatedCorruptedAndTrailingData() {
        for (saved in listOf(byteArrayOf(), byteArrayOf(1), byteArrayOf(1,3), byteArrayOf(1,2,3))) {
            assertThrows(IllegalStateException::class.java) {
                ArchiveWrite.verified(byteArrayOf(1,2), { ByteArrayOutputStream() }, { saved.inputStream() })
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            ArchiveWrite.verified(byteArrayOf(), { error("Opened empty archive") }, { null })
        }
    }
}
