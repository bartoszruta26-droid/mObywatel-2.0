// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class BackupModelTest {
    @Test fun onlyRestoreMatchingCatalogModelWithNoActiveSelection() {
        val pack = qwenPacks.first()
        val raw = BackupModel.snapshot(pack).getValue(BackupModel.FIELD)
        assertFalse(raw.contains("https://"))
        assertEquals(pack, BackupModel.match(raw, listOf(pack), null))
        assertNull(BackupModel.match(raw, listOf(pack), pack))
        assertNull(BackupModel.match(raw, emptyList(), null))
        assertNull(BackupModel.match(raw.replace(pack.parts.first().hash, "bad"), listOf(pack), null))
        assertNull(BackupModel.match(null, listOf(pack), null))
        assertTrue(BackupModel.snapshot(null).isEmpty())
    }

    @Test fun diskCopyChecksSizeAndHash() = kotlinx.coroutines.runBlocking {
        val bytes = ByteArray(530000) { it.toByte() }
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val part = QwenPart("model.gguf",bytes.size.toLong(),hash)
        val out = java.io.ByteArrayOutputStream()
        ModelDisk.transfer(bytes.inputStream(),out,part)
        assertArrayEquals(bytes,out.toByteArray())
        assertEquals(ModelDisk.name(part),ModelDisk.name(part.copy(name="other.gguf")))
        for (bad in listOf(bytes.copyOf(20),bytes.copyOf(bytes.size+1),bytes.clone().also { it[1]=0 })) {
            assertTrue(runCatching { ModelDisk.transfer(bad.inputStream(),java.io.ByteArrayOutputStream(),part) }.isFailure)
        }
    }
}
