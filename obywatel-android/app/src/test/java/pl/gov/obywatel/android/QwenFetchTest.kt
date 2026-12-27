// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class QwenFetchTest {
    @Test fun medicalStudyUsesSmallTextModelsAndPreservesSource() {
        val models = qwenPacks.filter { it.medical }
        assertEquals(3, models.size)
        assertTrue(models.all { it.fitsAvailable(2_000_000_000L, 400_000_000L) })
        for (topic in MedicalStudy.entries) {
            assertTrue(topic.prompt("Bez zmian 12 mm").endsWith("Bez zmian 12 mm"))
        }
    }

    @Test fun distillVariantsDoNotShareInstallationOrWorkKeys() {
        val variants = qwenPacks.filter { it.repo == "piskle/Qwen3.8-0.6B-GGUF" }
        assertEquals(8, variants.size)
        assertEquals(8, variants.map { it.key }.distinct().size)
        assertTrue(variants.all { it.fitsAvailable(2_000_000_000L, 400_000_000L) })
        assertFalse(variants.any { it.fitsAvailable(900_000_000L, 100_000_000L) })
    }

    @Test fun smallModelsHaveIndependentKeysAndRealisticMemoryFilter() {
        val small = qwenPacks.filter { it.compact }
        assertTrue(small.size >= 15)
        assertEquals(2, small.count { it.onnx })
        for (pack in small) {
            assertEquals(pack, selectablePack(pack.key))
            val expected = pack.parts.sumOf { it.size } + when { pack.onnx -> 960_000_000L; pack.isDistill38 && pack.repo.startsWith("empero-ai/") -> 1_024_000_000L; else -> 768_000_000L }
            assertEquals(expected, pack.requiredRam)
            assertEquals(expected < 1_800_000_000L, pack.fitsAvailable(2_000_000_000L, 200_000_000L))
            assertTrue(pack.fitsAvailable(expected + 1, 0L))
            assertFalse(pack.fitsAvailable(pack.requiredRam, 1))
            assertTrue(pack.parts.all { '/' !in it.name && it.name == it.name.trim() })
        }
    }

    @Test fun polishModelFitsTabletFilterAndRequiresExactAnswer() {
        val pack = qwenPacks.single { it.repo == BIELIK_REPO }
        assertTrue(pack.tabletCandidate(8_000_000_000L))
        assertEquals(pack, selectablePack(pack.key))
        assertTrue(pl.gov.obywatel.android.ai.assistant.data.passedPolishCheck(" Warszawa.\n"))
        for (bad in listOf("", "Warsaw", "Kraków", "To nie jest Warszawa."))
            assertFalse(pl.gov.obywatel.android.ai.assistant.data.passedPolishCheck(bad))
    }

    @Test fun packsHaveUniquePinnedParts() {
        assertEquals(qwenPacks.size, qwenPacks.map { it.key }.distinct().size)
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
        assertNull(selectablePack(qwenPacks.single { it.parts.size > 1 && !it.onnx }.key))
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
    @Test fun bielikAcceptsAndroidRootAliasButRejectsLinkedFilesAndFolders() {
        val temp = java.nio.file.Files.createTempDirectory("bielik")
        val root = java.nio.file.Files.createDirectory(temp.resolve("data"))
        val alias = java.nio.file.Files.createSymbolicLink(temp.resolve("alias"), root)
        val pack = qwenPacks.single { it.repo == BIELIK_REPO }
        val dir = java.nio.file.Files.createDirectory(root.resolve(pack.key))
        val file = dir.resolve(pack.parts.single().name)
        val external = java.nio.file.Files.createFile(temp.resolve("other"))
        try {
            java.nio.file.Files.createFile(file)
            assertEquals(file.toFile(), downloadedModelFile(alias.toFile(), pack))
            java.nio.file.Files.delete(file)
            java.nio.file.Files.createSymbolicLink(file, external)
            assertTrue(runCatching { downloadedModelFile(alias.toFile(), pack) }.isFailure)
            java.nio.file.Files.delete(file)
            java.nio.file.Files.delete(dir)
            java.nio.file.Files.createSymbolicLink(dir, temp)
            assertTrue(runCatching { downloadedModelFile(alias.toFile(), pack) }.isFailure)
        } finally {
            if (java.nio.file.Files.isSymbolicLink(dir)) java.nio.file.Files.deleteIfExists(dir)
            java.nio.file.Files.deleteIfExists(alias)
            temp.toFile().deleteRecursively()
        }
    }
}
