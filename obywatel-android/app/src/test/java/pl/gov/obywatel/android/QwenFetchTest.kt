// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class QwenFetchTest {
    @Test fun polishModelFitsTabletFilterAndRequiresExactAnswer() {
        val pack = qwenPacks.single { it.repo == BIELIK_REPO }
        assertTrue(pack.tabletCandidate(8_000_000_000L))
        assertEquals(pack, selectablePack(pack.key))
        assertTrue(pl.gov.obywatel.android.ai.assistant.data.passedPolishCheck(" Warszawa.\n"))
        for (bad in listOf("", "Warsaw", "Kraków", "To nie jest Warszawa."))
            assertFalse(pl.gov.obywatel.android.ai.assistant.data.passedPolishCheck(bad))
    }

    @Test fun packsHaveUniquePinnedParts() {
        assertEquals(5, qwenPacks.map { it.key }.distinct().size)
        for (pack in qwenPacks) {
            assertTrue(pack.revision.matches(Regex("[a-f0-9]{40}")))
            assertEquals(pack.parts.size, pack.parts.map { it.name }.distinct().size)
            assertTrue(pack.parts.all { it.size > 0 && it.hash.matches(Regex("[a-f0-9]{64}")) })
        }
    }
    @Test fun tabletFilterExcludesOversizedShards() {
        for (ram in listOf(8_000_000_000L, 16_000_000_000L)) {
            val candidates = qwenPacks.filter { it.title.startsWith("Qwen4") && it.tabletCandidate(ram) }
            assertEquals("Qwen4-9B-Preview.gguf", candidates.single().parts.single().name)
        }
    }
    @Test fun resumeChecksLongOffsetsAndTotal() {
        assertTrue(validQwenRange("bytes 3000000000-4999999999/5000000000",3000000000L,5000000000L))
        assertFalse(validQwenRange("bytes 0-99/100",50,100))
        assertFalse(validQwenRange(null,0,100))
    }

    @Test fun onlyPinnedSingleFilesCanBeSelected() {
        assertNull(selectablePack("unknown"))
        assertNull(selectablePack(qwenPacks.single { it.parts.size > 1 }.key))
        for (pack in qwenPacks.filter { it.parts.size == 1 }) assertEquals(pack, selectablePack(pack.key))
    }
    @Test fun rejectsSameSizeCorruption() = kotlinx.coroutines.runBlocking {
        val file = java.io.File.createTempFile("qwen", ".gguf")
        try {
            val p = QwenPart("test", 3, "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
            file.writeText("abc")
            verifyQwenFile(file,p)
            file.writeText("abd")
            assertTrue(runCatching { verifyQwenFile(file,p) }.isFailure)
        } finally { file.delete() }
    }
}
