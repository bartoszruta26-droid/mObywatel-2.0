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

    @Test fun neverPublishEmptyOrUnverifiedFiles() {
        for (prefix in listOf("OWDB", "BEGIN:VCARD")) {
            val bytes = prefix.toByteArray()
            for (empty in listOf(true, false)) {
                val events = mutableListOf<String>()
                val target = ByteArrayOutputStream()
                val result = runCatching {
                    ArchiveWrite.publishVerified(
                        create = { target },
                        write = { stream ->
                            ArchiveWrite.verified(bytes, { stream }, {
                                (if (empty) byteArrayOf() else stream.toByteArray()).inputStream()
                            })
                            events.add("verified")
                        },
                        publish = { events.add("published") },
                        discard = { events.add("removed") }
                    )
                }
                assertEquals(!empty, result.isSuccess)
                assertEquals(if (empty) listOf("removed") else listOf("verified", "published"), events)
            }
        }
    }

    @Test fun removePendingItemWhenPublicationFails() {
        var removed = false
        assertThrows(IllegalStateException::class.java) {
            ArchiveWrite.publishVerified({ "new" }, {}, { error("publish") }, { removed = true })
        }
        assertTrue(removed)
    }
}
