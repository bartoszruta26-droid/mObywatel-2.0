// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64

class ModelCatalogInfrastructureTest {
    @get:Rule val temporaryFolder = TemporaryFolder()

    private fun manifestBytes(): ByteArray {
        val model = JSONObject()
            .put("id", "demo-model").put("version", "1.0")
            .put("task", "llm").put("displayName", "Demo")
            .put("languages", JSONArray(listOf("pl")))
            .put("runtimeId", "test-runtime").put("artifactFormat", "GGUF")
            .put("artifactSizeBytes", 1).put("sha256", "a".repeat(64))
            .put("minimumRamBytes", JSONObject.NULL)
            .put("requiredAbis", JSONArray())
            .put("licenseId", "Apache-2.0")
            .put("sourceUri", "https://models.example.org/demo.gguf")
            .put("capabilities", JSONArray())
        return JSONObject().put("schemaVersion", 1).put("models", JSONArray().put(model))
            .toString().toByteArray(Charsets.UTF_8)
    }

    @Test
    fun registryPersistsRecordsAcrossInstancesAndProtectsActiveModel() {
        val file = File(temporaryFolder.root, "registry/installed.json")
        val registry = FileInstalledModelRegistry(file)
        val record = InstalledModelRecord(
            id = "demo-model", version = "1.0", artifactPath = "/models/demo/model.bin",
            sha256 = "a".repeat(64), installedAtEpochMillis = 1234L
        )
        registry.upsert(record)
        assertEquals(record, FileInstalledModelRegistry(file).list().single())
        registry.setActive("demo-model", "1.0")
        assertTrue(FileInstalledModelRegistry(file).list().single().active)
        assertThrows(IllegalArgumentException::class.java) { registry.remove("demo-model", "1.0") }
        registry.setActive("demo-model", "1.0") // remains active and durable
        assertTrue(file.isFile)
    }

    @Test
    fun registryRejectsActivationOfMissingModel() {
        val registry = FileInstalledModelRegistry(File(temporaryFolder.root, "registry.json"))
        assertThrows(IllegalArgumentException::class.java) {
            registry.setActive("missing", "1.0")
        }
    }

    @Test
    fun signedManifestVerifierAcceptsTrustedSignatureAndRejectsTampering() {
        val bytes = manifestBytes()
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(pair.private)
        signer.update(bytes)
        val signature = Base64.getEncoder().encodeToString(signer.sign())
        val publicKey = Base64.getEncoder().encodeToString(pair.public.encoded)

        val parsed = SignedModelManifestVerifier.verify(bytes, signature, publicKey)
        assertEquals("demo-model", parsed.models.single().id)
        assertThrows(ModelManifestException::class.java) {
            SignedModelManifestVerifier.verify(bytes + byteArrayOf(0), signature, publicKey)
        }
        assertThrows(ModelManifestException::class.java) {
            SignedModelManifestVerifier.verify(bytes, Base64.getEncoder().encodeToString(byteArrayOf(1)), publicKey)
        }
    }
}
