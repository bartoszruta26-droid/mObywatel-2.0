// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import java.io.File
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.util.Base64
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import pl.gov.obywatel.android.ai.assistant.domain.LlmModelId
import pl.gov.obywatel.android.ai.catalog.*
import pl.gov.obywatel.android.DiagnosticBuffer
import pl.gov.obywatel.android.DiagnosticLevel
import pl.gov.obywatel.android.DiagnosticOutcome
import pl.gov.obywatel.android.DiagnosticStage
import pl.gov.obywatel.android.DiagnosticError

/** Synthetic signed fixtures verify the production resolver, never provision an application key. */
class VerifiedLlamaModelSourceTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun resolvesOnlyCurrentVerifiedActiveArtifactWithoutRequiringAnotherDiskCopy() = runBlocking {
        val f = fixture()
        val resolved = f.source.resolve(LlmModelId("synthetic"))
        assertEquals(f.artifact.canonicalFile, resolved.file.canonicalFile)
        resolved.assertCurrent()
        assertFalse(resolved.toString().contains(folder.root.absolutePath))
    }

    @Test fun registryHashIsNotAReplacementForTheSignedHash() = runBlocking {
        val f = fixture()
        f.registry.upsert(f.record.copy(sha256 = "f".repeat(64)))
        expect<LlamaModelUnavailableException> { f.source.resolve(LlmModelId("synthetic")) }
    }

    @Test fun modifiedBytesWithUnchangedLengthAreRejected() = runBlocking {
        val f = fixture()
        f.artifact.writeBytes(ByteArray(f.artifact.length().toInt()) { 42 })
        expect<LlamaModelUnavailableException> { f.source.resolve(LlmModelId("synthetic")) }
    }

    @Test fun externalPathIsRejectedEvenWithMatchingBytesAndSignedDigest() = runBlocking {
        val f = fixture()
        val external = folder.newFile("outside.gguf").apply { writeBytes(f.bytes) }
        f.registry.upsert(f.record.copy(artifactPath = external.absolutePath))
        expect<IllegalArgumentException> { f.source.resolve(LlmModelId("synthetic")) }
        assertArrayEquals(f.bytes, external.readBytes())
    }

    @Test fun inactiveOrUnknownModelsCannotBeLoaded() = runBlocking {
        val f = fixture()
        expect<LlamaModelUnavailableException> { f.source.resolve(LlmModelId("unknown")) }
        f.registry.upsert(f.record.copy(active = false))
        expect<LlamaModelUnavailableException> { f.source.resolve(LlmModelId("synthetic")) }
    }

    @Test fun wrongRuntimeFormatOrTaskCannotBeSentToNativeLlama() = runBlocking {
        for (changes in listOf(
            mapOf("runtimeId" to "different-runtime"), mapOf("artifactFormat" to "ONNX"), mapOf("task" to "TTS")
        )) {
            val f = fixture(changes)
            expect<LlamaModelUnavailableException> { f.source.resolve(LlmModelId("synthetic")) }
        }
    }

    @Test fun insufficientRamAndUnsupportedAbiAreRejectedBeforeNativeLoad() = runBlocking {
        val f = fixture()
        for (profile in listOf(DeviceModelProfile(setOf("arm64-v8a"), 1, 0),
            DeviceModelProfile(setOf("armeabi-v7a"), 1_000_000, 0))) {
            val source = VerifiedLlamaModelSource(f.catalog, f.registry, f.store) { profile }
            expect<LlamaDeviceIncompatibleException> { source.resolve(LlmModelId("synthetic")) }
        }
    }

    @Test fun rechecksAvailableRamAfterHashVerification() = runBlocking {
        val f = fixture()
        var samples = 0
        val source = VerifiedLlamaModelSource(f.catalog, f.registry, f.store) {
            samples++
            DeviceModelProfile(setOf("arm64-v8a"), if (samples == 1) 1_000_000L else 1L, 0)
        }
        expect<LlamaDeviceIncompatibleException> { source.resolve(LlmModelId("synthetic")) }
        assertEquals(2, samples)
        assertEquals(f.record, f.registry.list().single())
    }

    @Test fun sufficientRamAtBothChecksPermitsResolutionWithoutPollingAfterLoad() = runBlocking {
        val f = fixture()
        var samples = 0
        val source = VerifiedLlamaModelSource(f.catalog, f.registry, f.store) {
            samples++
            DeviceModelProfile(setOf("arm64-v8a"), 1_000_000, 0)
        }
        val model = source.resolve(LlmModelId("synthetic"))
        repeat(3) { model.assertCurrent() }
        assertEquals(2, samples)
    }

    @Test fun revokingSigningKeyInvalidatesBothNewResolutionAndExistingProof() = runBlocking {
        val f = fixture()
        val resolved = f.source.resolve(LlmModelId("synthetic"))
        f.revokeKey()
        expect<ModelManifestException> { f.source.resolve(LlmModelId("synthetic")) }
        expect<ModelManifestException> { resolved.assertCurrent() }
    }

    @Test fun changingManifestCheckpointOrActivationInvalidatesExistingProof() = runBlocking {
        val f = fixture()
        val resolved = f.source.resolve(LlmModelId("synthetic"))
        f.registry.upsert(f.record.copy(active = false))
        expect<LlamaModelUnavailableException> { resolved.assertCurrent() }
        f.registry.upsert(f.record)
        f.anchor.value = ModelManifestCheckpoint(2, "a".repeat(64))
        expect<ModelManifestException> { resolved.assertCurrent() }
    }

    @Test fun installedArtifactPreflightDoesNotActivateAnInactiveModel() {
        val f = fixture()
        f.registry.upsert(f.record.copy(active = false))
        val before = f.registry.list()
        val coordinator = coordinator(f)
        coordinator.verifyInstalledForActivation(f.record.id, f.record.version)
        assertEquals(before, f.registry.list())
        assertFalse(f.registry.list().single().active)
        coordinator.activate(f.record.id, f.record.version)
        assertTrue(f.registry.list().single().active)
    }

    @Test fun preflightRejectsTamperedArtifactWithoutChangingRegistry() {
        val f = fixture()
        f.registry.upsert(f.record.copy(active = false))
        val before = f.registry.list()
        f.artifact.writeBytes(ByteArray(f.bytes.size) { 42 })
        assertThrows(ModelManifestException::class.java) {
            coordinator(f).verifyInstalledForActivation(f.record.id, f.record.version)
        }
        assertEquals(before, f.registry.list())
    }

    @Test fun exactActiveVersionMustMatchTheRequestedVersion() = runBlocking {
        val f = fixture()
        expect<LlamaModelUnavailableException> { f.source.resolveVersion(LlmModelId("synthetic"), "2") }
        val model = f.source.resolveVersion(LlmModelId("synthetic"), "1")
        assertEquals(f.artifact.canonicalFile, model.file.canonicalFile)
    }

    @Test fun activePreflightDoesNotModifyRegistryOrRequireNativeModel() = runBlocking {
        val f = fixture()
        val before = f.registry.list()
        assertEquals(ActiveModelPreflight.VERIFIED_ARTIFACT, coordinator(f).preflightActiveModel())
        assertEquals(before, f.registry.list())
        f.registry.upsert(f.record.copy(active = false))
        assertEquals(ActiveModelPreflight.NO_ACTIVE_MODEL, coordinator(f).preflightActiveModel())
        assertFalse(f.registry.list().single().active)
    }

    @Test fun activePreflightRejectsChangedBytesAndRevokedProof() = runBlocking {
        val f = fixture()
        f.artifact.writeBytes(ByteArray(f.bytes.size) { 42 })
        assertEquals(ActiveModelPreflight.MODEL_UNAVAILABLE, coordinator(f).preflightActiveModel())
        f.artifact.writeBytes(f.bytes)
        f.revokeKey()
        assertEquals(ActiveModelPreflight.MODEL_UNAVAILABLE, coordinator(f).preflightActiveModel())
    }

    @Test fun activePreflightCorrelatesTypedDiagnosticsWithoutArtifactPaths() = runBlocking {
        val f = fixture()
        val log = DiagnosticBuffer().apply { setLevel(DiagnosticLevel.VERBOSE) }
        assertEquals(ActiveModelPreflight.VERIFIED_ARTIFACT, coordinator(f).preflightActiveModel(log))
        val success = log.state.value.events
        assertEquals(listOf(DiagnosticLevel.VERBOSE, DiagnosticLevel.DEBUG), success.map { it.level })
        assertEquals(listOf(DiagnosticOutcome.START, DiagnosticOutcome.OK), success.map { it.outcome })
        assertNotNull(success.first().operationId)
        assertEquals(success.first().operationId, success.last().operationId)
        assertTrue(success.all { it.stage == DiagnosticStage.AI_MODEL_VERIFY })
        f.registry.upsert(f.record.copy(active = false))
        assertEquals(ActiveModelPreflight.NO_ACTIVE_MODEL, coordinator(f).preflightActiveModel(log))
        val failure = log.state.value.events.takeLast(2)
        assertEquals(DiagnosticLevel.ERROR, failure.last().level)
        assertEquals(DiagnosticError.SERVICE_UNAVAILABLE, failure.last().error)
        assertEquals(failure.first().operationId, failure.last().operationId)
        assertNotEquals(success.first().operationId, failure.first().operationId)
        assertEquals(listOf(success.last(), failure.last()), log.state.value.notificationEvents)
        assertFalse(log.report().contains(f.artifact.absolutePath))
    }

    private fun coordinator(f: Fixture) = ModelInstallationCoordinator(
        f.catalog, object : ModelArtifactDownloader {
            override fun download(model: AiModelDescriptor): File = error("No download expected")
            override fun discard(model: AiModelDescriptor) = Unit
        }, f.store, f.registry,
        { DeviceModelProfile(setOf("arm64-v8a"), 1_000_000, 0) }
    )

    private suspend inline fun <reified T : Throwable> expect(crossinline action: suspend () -> Unit) {
        try { action(); fail("Expected ${T::class.java.simpleName}") }
        catch (failure: Throwable) { if (failure !is T) throw failure }
    }

    private fun fixture(changes: Map<String, String> = emptyMap()): Fixture {
        val directory = folder.newFolder()
        val bytes = "synthetic signed model bytes".toByteArray()
        val root = keyPair()
        val modelKey = keyPair()
        val trust = ModelManifestTrustStore(File(directory, "trust.json"), root.public, TrustAnchor())
        val bundle = bundle(modelKey, 1, "ACTIVE")
        trust.installSignedBundle(bundle, sign(bundle, root))
        val descriptor = JSONObject()
            .put("id", "synthetic").put("version", "1").put("task", "LLM")
            .put("displayName", "Synthetic test model").put("runtimeId", "llama.cpp")
            .put("artifactFormat", "GGUF").put("artifactSizeBytes", bytes.size)
            .put("sha256", sha(bytes)).put("minimumRamBytes", 1_024)
            .put("requiredAbis", JSONArray().put("arm64-v8a"))
            .put("licenseId", "MIT").put("sourceUri", "https://example.org/synthetic.gguf")
        changes.forEach { (key, value) -> descriptor.put(key, value) }
        val manifest = JSONObject().put("schemaVersion", 1).put("revision", 1)
            .put("models", JSONArray().put(descriptor)).toString().toByteArray()
        val anchor = FreshnessAnchor(ModelManifestCheckpoint(1, sha(manifest)))
        val catalog = VerifiedAiModelCatalog.verify(manifest, sign(manifest, modelKey), "catalog-test", trust, anchor)
        val store = FileModelArtifactStore(File(directory, "models"))
        val artifact = store.install(catalog.find("synthetic", "1")!!, bytes.inputStream())
        val registry = FileInstalledModelRegistry(File(directory, "registry.json"))
        val record = InstalledModelRecord("synthetic", "1", artifact.absolutePath, sha(bytes), 1,
            active = true, task = AiModelTask.valueOf(changes["task"] ?: "LLM"))
        registry.upsert(record)
        val source = VerifiedLlamaModelSource(catalog, registry, store) {
            DeviceModelProfile(setOf("arm64-v8a"), 1_000_000, 0)
        }
        return Fixture(source, store, registry, catalog, artifact, record, anchor, bytes) {
            val revoked = bundle(modelKey, 2, "REVOKED")
            trust.installSignedBundle(revoked, sign(revoked, root))
        }
    }

    private data class Fixture(
        val source: VerifiedLlamaModelSource,
        val store: FileModelArtifactStore,
        val registry: FileInstalledModelRegistry,
        val catalog: VerifiedAiModelCatalog,
        val artifact: File,
        val record: InstalledModelRecord,
        val anchor: FreshnessAnchor,
        val bytes: ByteArray,
        val revokeKey: () -> Unit
    )

    private class FreshnessAnchor(var value: ModelManifestCheckpoint) : ModelManifestFreshnessAnchor {
        override fun readCheckpoint() = value
    }
    private class TrustAnchor : ModelTrustVersionAnchor {
        private var value = ModelTrustCheckpoint(0, null)
        override fun readCheckpoint() = value
        override fun advanceTo(checkpoint: ModelTrustCheckpoint) {
            require(checkpoint.version >= value.version)
            value = checkpoint
        }
    }
    private fun keyPair() = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun sign(bytes: ByteArray, pair: KeyPair): String = Base64.getEncoder().encodeToString(
        Signature.getInstance("SHA256withRSA").run { initSign(pair.private); update(bytes); sign() })
    private fun bundle(key: KeyPair, version: Long, status: String) = JSONObject().put("schemaVersion", 1)
        .put("version", version).put("keys", JSONArray().put(JSONObject().put("keyId", "catalog-test")
            .put("publicKeyX509", Base64.getEncoder().encodeToString(key.public.encoded)).put("status", status)))
        .toString().toByteArray()
}
