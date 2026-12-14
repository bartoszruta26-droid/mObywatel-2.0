// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest

class AiModelCatalogTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val artifact = "local test model".toByteArray()
    private val digest: String
        get() = MessageDigest.getInstance("SHA-256").digest(artifact)
            .joinToString("") { "%02x".format(it) }

    private fun modelJson(
        id: String = "qwen-small",
        source: String = "https://models.example.org/qwen/model.gguf",
        sha: String = digest,
        size: Long = artifact.size.toLong()
    ) = JSONObject()
        .put("id", id)
        .put("version", "1.0.0")
        .put("task", "llm")
        .put("displayName", "Qwen small")
        .put("languages", JSONArray(listOf("pl", "en")))
        .put("runtimeId", "llama.cpp")
        .put("artifactFormat", "GGUF")
        .put("artifactSizeBytes", size)
        .put("sha256", sha)
        .put("minimumRamBytes", 2_000_000_000L)
        .put("requiredAbis", JSONArray(listOf("arm64-v8a")))
        .put("licenseId", "Apache-2.0")
        .put("sourceUri", source)
        .put("capabilities", JSONArray(listOf("chat", "streaming")))

    private fun manifest(vararg models: JSONObject): String =
        JSONObject()
            .put("schemaVersion", AiModelManifestParser.CURRENT_SCHEMA_VERSION)
            .put("models", JSONArray(models.toList()))
            .toString()

    @Test
    fun parsesValidManifestAndNormalizesDigest() {
        val parsed = AiModelManifestParser.parse(manifest(modelJson(sha = digest.uppercase())))
        assertEquals(1, parsed.models.size)
        assertEquals(AiModelTask.LLM, parsed.models.single().task)
        assertEquals(setOf("pl", "en"), parsed.models.single().languages)
        assertEquals(digest, parsed.models.single().sha256)
        assertEquals("Apache-2.0", parsed.models.single().licenseId)
    }

    @Test
    fun rejectsUnsupportedSchemaAndDuplicateIdentity() {
        val unsupported = JSONObject(manifest(modelJson())).put("schemaVersion", 99).toString()
        assertThrows(ModelManifestException::class.java) { AiModelManifestParser.parse(unsupported) }
        assertThrows(ModelManifestException::class.java) {
            AiModelManifestParser.parse(manifest(modelJson(), modelJson()))
        }
    }

    @Test
    fun rejectsCoercedTypesAndDuplicateJsonMembers() {
        val invalid = listOf(
            JSONObject(manifest(modelJson())).put("schemaVersion", "1").toString(),
            manifest(modelJson().put("artifactSizeBytes", "10")),
            manifest(modelJson().put("artifactSizeBytes", 1.5)),
            manifest(modelJson().put("displayName", 123)),
            manifest(modelJson().put("languages", "pl")),
            manifest(modelJson().put("languages", JSONArray().put(123))),
            """{"schemaVersion":1,"schemaVersion":1,"models":[]}"""
        )
        invalid.forEach { raw ->
            assertThrows(ModelManifestException::class.java) { AiModelManifestParser.parse(raw) }
        }
    }

    @Test
    fun acceptsPositiveRevisionAndRejectsInvalidRevision() {
        val base = manifest(modelJson())
        assertNull(AiModelManifestParser.parse(base).revision)
        assertEquals(7L, AiModelManifestParser.parse(JSONObject(base).put("revision", 7).toString()).revision)
        listOf(0, -1, "7", 1.5, JSONObject.NULL).forEach { value ->
            assertThrows(ModelManifestException::class.java) {
                AiModelManifestParser.parse(JSONObject(base).put("revision", value).toString())
            }
        }
    }

    @Test
    fun rejectsOverflowManifestRevisionAndSchemaVersion() {
        val base = manifest(modelJson())
        val overflow = base.replace("\"models\"", "\"revision\":9223372036854775808,\"models\"")
        assertThrows(ModelManifestException::class.java) { AiModelManifestParser.parse(overflow) }
        val invalidSchema = JSONObject(base).put("schemaVersion", 4_294_967_297L).toString()
        assertThrows(ModelManifestException::class.java) { AiModelManifestParser.parse(invalidSchema) }
    }

    @Test
    fun rejectsCoercedResourceLimitsIdentitiesAndAbiRestrictions() {
        val invalidModels = listOf(
            modelJson().put("minimumRamBytes", "4096"),
            modelJson().put("id", 42),
            modelJson().put("requiredAbis", "arm64-v8a"),
            modelJson().put("languages", JSONArray().put(true))
        )
        invalidModels.forEach { model ->
            assertThrows(ModelManifestException::class.java) { AiModelManifestParser.parse(manifest(model)) }
        }
        val optional = modelJson().apply {
            remove("requiredAbis")
            put("minimumRamBytes", JSONObject.NULL)
        }
        val parsed = AiModelManifestParser.parse(manifest(optional)).models.single()
        assertTrue(parsed.requiredAbis.isEmpty())
        assertNull(parsed.minimumRamBytes)
    }

    @Test
    fun rejectsUnsafeIdsAndNonHttpsSources() {
        assertThrows(ModelManifestException::class.java) {
            AiModelManifestParser.parse(manifest(modelJson(id = "../escape")))
        }
        assertThrows(ModelManifestException::class.java) {
            AiModelManifestParser.parse(manifest(modelJson(source = "http://models.example.org/model.gguf")))
        }
        assertThrows(ModelManifestException::class.java) {
            AiModelManifestParser.parse(manifest(modelJson(source = "https://user:pass@models.example.org/model.gguf")))
        }
    }

    @Test
    fun rejectsInvalidDigestAndUnreasonableArtifactSize() {
        assertThrows(ModelManifestException::class.java) {
            AiModelManifestParser.parse(manifest(modelJson(sha = "1234")))
        }
        assertThrows(ModelManifestException::class.java) {
            AiModelManifestParser.parse(manifest(modelJson(size = 0)))
        }
        assertThrows(ModelManifestException::class.java) {
            AiModelManifestParser.parse(manifest(modelJson(size = AiModelManifestParser.MAX_ARTIFACT_BYTES + 1)))
        }
    }

    @Test
    fun verifierChecksLengthAndDigest() {
        val valid = ModelIntegrityVerifier.verify(
            ByteArrayInputStream(artifact), artifact.size.toLong(), digest
        )
        assertEquals(artifact.size.toLong(), valid.bytesRead)
        assertTrue(valid.matchesExpectedDigest)

        val mismatch = ModelIntegrityVerifier.verify(
            ByteArrayInputStream(artifact), artifact.size.toLong(), "0".repeat(64)
        )
        assertFalse(mismatch.matchesExpectedDigest)
    }

    @Test
    fun verifierRejectsTruncatedAndOversizedStreams() {
        assertThrows(ModelManifestException::class.java) {
            ModelIntegrityVerifier.verify(ByteArrayInputStream(byteArrayOf(1)), 2, digest)
        }
        assertThrows(ModelManifestException::class.java) {
            ModelIntegrityVerifier.verify(ByteArrayInputStream(byteArrayOf(1, 2, 3)), 2, digest)
        }
    }

    @Test
    fun stateMachineRequiresVerificationAndCompatibilityBeforeInstall() {
        assertFalse(ModelInstallStateMachine.canTransition(
            ModelInstallState.DOWNLOADING, ModelInstallState.INSTALLED
        ))
        assertEquals(
            ModelInstallState.VERIFYING,
            ModelInstallStateMachine.transition(
                ModelInstallState.DOWNLOADING, ModelInstallState.VERIFYING
            )
        )
        assertTrue(ModelInstallStateMachine.canTransition(
            ModelInstallState.CHECKING_COMPATIBILITY, ModelInstallState.INSTALLED
        ))
        assertThrows(IllegalArgumentException::class.java) {
            ModelInstallStateMachine.transition(
                ModelInstallState.AVAILABLE, ModelInstallState.ACTIVE
            )
        }
    }

    @Test
    fun artifactStoreInstallsVerifiedBytesAndDoesNotOverwrite() {
        val descriptor = AiModelManifestParser.parse(manifest(modelJson())).models.single()
        val store = FileModelArtifactStore(temporaryFolder.newFolder("models"))
        val installed = store.install(descriptor, ByteArrayInputStream(artifact))
        assertTrue(installed.isFile)
        assertArrayEquals(artifact, installed.readBytes())
        assertThrows(IllegalStateException::class.java) {
            store.install(descriptor, ByteArrayInputStream(artifact))
        }
    }

    @Test
    fun artifactStoreRejectsTamperingAndActiveRemoval() {
        val descriptor = AiModelManifestParser.parse(manifest(modelJson())).models.single()
        val store = FileModelArtifactStore(temporaryFolder.newFolder("models"))
        assertThrows(ModelManifestException::class.java) {
            store.install(descriptor, ByteArrayInputStream("local test modeX".toByteArray()))
        }
        assertThrows(IllegalArgumentException::class.java) {
            store.remove(descriptor.id, descriptor.version, isActive = true)
        }
        assertFalse(File(temporaryFolder.root, "models/qwen-small/1.0.0/model.bin").exists())
    }

    @Test
    fun catalogFiltersByTaskAndLanguage() {
        val parsed = AiModelManifestParser.parse(manifest(modelJson()))
        val catalog: AiModelCatalog = ManifestBackedAiModelCatalog(parsed)
        assertEquals(1, catalog.list(task = AiModelTask.LLM, language = "pl").size)
        assertTrue(catalog.list(task = AiModelTask.TTS).isEmpty())
        assertNotNull(catalog.find("qwen-small", "1.0.0"))
        assertNull(catalog.find("missing", "1.0.0"))
    }

    @Test
    fun compatibilityCheckerReportsAbiRamAndStorageGaps() {
        val descriptor = AiModelManifestParser.parse(manifest(modelJson())).models.single()
        val result = ModelCompatibilityChecker.check(
            descriptor,
            DeviceModelProfile(
                supportedAbis = setOf("x86_64"),
                availableRamBytes = 1L,
                availableStorageBytes = 1L
            )
        )
        assertFalse(result.compatible)
        assertEquals(3, result.reasons.size)
    }

    @Test
    fun artifactStoreRemovalDoesNotFollowNestedDirectorySymlink() {
        val descriptor = AiModelManifestParser.parse(manifest(modelJson())).models.single()
        val store = FileModelArtifactStore(temporaryFolder.newFolder("models-safe-removal"))
        val installed = store.install(descriptor, ByteArrayInputStream(artifact))
        val outside = temporaryFolder.newFolder("outside-model-store")
        val protectedFile = File(outside, "preserve.txt").apply { writeText("keep") }
        val link = File(installed.parentFile, "linked-directory")
        java.nio.file.Files.createSymbolicLink(link.toPath(), outside.toPath())
        try {
            assertTrue(store.remove(descriptor.id, descriptor.version, isActive = false))
            assertEquals("keep", protectedFile.readText())
            assertFalse(installed.parentFile!!.exists())
        } finally {
            java.nio.file.Files.deleteIfExists(link.toPath())
        }
    }

    @Test
    fun artifactStoreRemovesOnlyInactiveVersion() {
        val descriptor = AiModelManifestParser.parse(manifest(modelJson())).models.single()
        val store = FileModelArtifactStore(temporaryFolder.newFolder("models"))
        store.install(descriptor, ByteArrayInputStream(artifact))
        assertTrue(store.remove(descriptor.id, descriptor.version, isActive = false))
        assertFalse(store.remove(descriptor.id, descriptor.version, isActive = false))
    }
    @Test
    fun catalogUsesStableIdentityTieBreakers() {
        val first = modelJson(id = "qwen-a").put("version", "1.0.0")
        val second = modelJson(id = "qwen-a").put("version", "2.0.0")
        val third = modelJson(id = "qwen-b").put("displayName", "QWEN SMALL")
        val expected = listOf("qwen-a" to "1.0.0", "qwen-a" to "2.0.0", "qwen-b" to "1.0.0")
        for (entries in listOf(listOf(first, second, third), listOf(third, second, first))) {
            val catalog = ManifestBackedAiModelCatalog(AiModelManifestParser.parse(manifest(*entries.toTypedArray())))
            assertEquals(expected, catalog.list(task = AiModelTask.LLM).map { it.id to it.version })
        }
    }
}
