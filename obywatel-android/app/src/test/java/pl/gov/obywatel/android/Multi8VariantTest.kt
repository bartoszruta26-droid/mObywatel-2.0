// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class Multi8VariantTest {
    @Test fun missingManifestAndSameSizeCorruptionAreRejected() {
        val root = java.nio.file.Files.createTempDirectory("multi8qdq").toFile()
        try {
            val model = File(root,"decoder-128.onnx")
            model.writeText("abc")
            assertTrue(runCatching { multi8VerifiedVariant(model) }.isFailure)
            val id = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
            File(model.path + ".sha256").writeText(id)
            assertEquals(id,multi8VerifiedVariant(model))
            model.writeText("abd")
            assertTrue(runCatching { multi8VerifiedVariant(model) }.isFailure)
        } finally { root.deleteRecursively() }
    }
}
