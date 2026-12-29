// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class VoiceProfileStoreTest {
    @Test fun reloadsFourTensorsAndRejectsChangedSampleOrDamagedCache() {
        val file = File.createTempFile("speaker", ".bin")
        try {
            val source = byteArrayOf(3, 5, 7)
            val blocks = List(4) { i ->
                VoiceBlock(longArrayOf(1, 3), ByteArray(if (i == 1) 24 else 12) { (it + i).toByte() })
            }
            VoiceProfileStore.save(file, source, blocks)
            val restored = requireNotNull(VoiceProfileStore.load(file, source))
            for (i in blocks.indices) {
                assertArrayEquals(blocks[i].shape, restored[i].shape)
                assertArrayEquals(blocks[i].data, restored[i].data)
            }
            assertNull(VoiceProfileStore.load(file, byteArrayOf(8)))
            val bytes = file.readBytes()
            bytes[bytes.lastIndex] = 0
            file.writeBytes(bytes)
            assertNull(VoiceProfileStore.load(file, source))
            VoiceProfileStore.erase(file)
            assertFalse(file.exists())
        } finally { file.delete() }
    }
}
