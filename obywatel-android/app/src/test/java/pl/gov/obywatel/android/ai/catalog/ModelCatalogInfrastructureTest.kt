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
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.KeyPair
import java.security.PrivateKey
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger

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
    fun signedManifestRejectsWeakKeysOversizedInputsAndMalformedUtf8() {
        val bytes = manifestBytes()
        fun sign(data: ByteArray, pair: java.security.KeyPair): String =
            Base64.getEncoder().encodeToString(Signature.getInstance("SHA256withRSA").apply {
                initSign(pair.private)
                update(data)
            }.sign())
        fun key(pair: java.security.KeyPair): String =
            Base64.getEncoder().encodeToString(pair.public.encoded)
        val weak = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }.generateKeyPair()
        val strong = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        assertThrows(ModelManifestException::class.java) {
            SignedModelManifestVerifier.verify(bytes, sign(bytes, weak), key(weak))
        }
        val valid = sign(bytes, strong)
        assertEquals(1, SignedModelManifestVerifier.verify(bytes, valid, key(strong)).models.size)
        assertThrows(ModelManifestException::class.java) {
            SignedModelManifestVerifier.verify(bytes, "A".repeat(10_000), key(strong))
        }
        assertThrows(ModelManifestException::class.java) {
            SignedModelManifestVerifier.verify(bytes, valid, "A".repeat(30_000))
        }
        assertThrows(ModelManifestException::class.java) {
            SignedModelManifestVerifier.verify(bytes, valid.trimEnd('='), key(strong))
        }
        val malformed = bytes + byteArrayOf(0xc3.toByte(), 0x28)
        assertThrows(ModelManifestException::class.java) {
            SignedModelManifestVerifier.verify(malformed, sign(malformed, strong), key(strong))
        }
    }

    @Test
    fun registryPersistsRecordsAcrossInstancesAndProtectsActiveModel() {
        val file = File(temporaryFolder.root, "registry/installed.json")
        val registry = FileInstalledModelRegistry(file)
        val record = InstalledModelRecord(
            id = "demo-model", version = "1.0", artifactPath = "/models/demo/model.bin",
            sha256 = "a".repeat(64), installedAtEpochMillis = 1234L,
            task = AiModelTask.LLM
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
    fun registryKeepsAnActiveModelForEachTaskIndependently() {
        val registry = FileInstalledModelRegistry(File(temporaryFolder.root, "task-registry.json"))
        fun record(id: String, task: AiModelTask) = InstalledModelRecord(
            id = id,
            version = "1.0",
            artifactPath = "/models/$id/model.bin",
            sha256 = "b".repeat(64),
            installedAtEpochMillis = 1234L,
            task = task
        )
        registry.upsert(record("llm-one", AiModelTask.LLM))
        registry.upsert(record("llm-two", AiModelTask.LLM))
        registry.upsert(record("asr-one", AiModelTask.ASR))

        registry.setActive("llm-one", "1.0")
        registry.setActive("asr-one", "1.0")
        registry.setActive("llm-two", "1.0")

        val byId = FileInstalledModelRegistry(File(temporaryFolder.root, "task-registry.json"))
            .list().associateBy { it.id }
        assertFalse(byId.getValue("llm-one").active)
        assertTrue(byId.getValue("llm-two").active)
        assertTrue(byId.getValue("asr-one").active)
    }

    @Test
    fun legacyRegistryWithoutTaskIsLoadedInactiveUntilReinstalled() {
        val file = File(temporaryFolder.root, "legacy-registry.json")
        file.writeText(
            JSONObject().put("schemaVersion", 1).put(
                "models",
                JSONArray().put(
                    JSONObject()
                        .put("id", "legacy-model")
                        .put("version", "1.0")
                        .put("artifactPath", "/models/legacy/model.bin")
                        .put("sha256", "c".repeat(64))
                        .put("installedAtEpochMillis", 1234L)
                        .put("active", true)
                )
            ).toString()
        )

        val registry = FileInstalledModelRegistry(file)
        val legacy = registry.list().single()
        assertNull(legacy.task)
        assertFalse(legacy.active)

        val bytes = file.readBytes()
        assertThrows(IllegalStateException::class.java) {
            registry.setActive(legacy.id, legacy.version)
        }
        assertArrayEquals(bytes, file.readBytes())
    }

    @Test
    fun legacyRecordSurvivesUnrelatedWritesAndExplicitRemoval() {
        val file = File(temporaryFolder.root, "legacy-mixed-registry.json")
        val legacyJson = JSONObject()
            .put("id", "legacy-model")
            .put("version", "1.0")
            .put("artifactPath", "/models/legacy/model.bin")
            .put("sha256", "c".repeat(64))
            .put("installedAtEpochMillis", 1234L)
            .put("active", true)
        file.writeText(JSONObject().put("schemaVersion", 1)
            .put("models", JSONArray().put(legacyJson)).toString())
        val registry = FileInstalledModelRegistry(file)
        val legacy = registry.list().single()
        val llm = InstalledModelRecord(
            "new-llm", "1.0", "/models/new-llm/model.bin",
            "a".repeat(64), 4567L, AiModelTask.LLM
        )
        val asr = llm.copy(id = "new-asr", artifactPath = "/models/new-asr/model.bin", task = AiModelTask.ASR)
        registry.upsert(llm)
        registry.upsert(asr)
        registry.setActive(llm.id, llm.version)
        registry.setActive(asr.id, asr.version)

        val reloaded = FileInstalledModelRegistry(file)
        val byId = reloaded.list().associateBy { it.id }
        assertEquals(legacy, byId.getValue(legacy.id))
        assertTrue(byId.getValue(llm.id).active)
        assertTrue(byId.getValue(asr.id).active)
        val root = JSONObject(file.readText())
        assertEquals(2, root.getInt("schemaVersion"))
        val rows = root.getJSONArray("models")
        val persistedLegacy = (0 until rows.length()).map { rows.getJSONObject(it) }
            .single { it.getString("id") == legacy.id }
        assertTrue(persistedLegacy.has("task"))
        assertTrue(persistedLegacy.isNull("task"))
        assertFalse(persistedLegacy.getBoolean("active"))

        assertThrows(IllegalArgumentException::class.java) {
            reloaded.upsert(legacy.copy(id = "new-unknown"))
        }
        reloaded.remove(legacy.id, legacy.version)
        assertEquals(setOf(llm.id, asr.id), reloaded.list().map { it.id }.toSet())
        assertTrue(reloaded.list().all { it.active })
    }

    @Test
    fun coordinatorRejectsMisclassifiedRecordWithoutChangingOtherActiveModels() {
        val bytes = "verified model payload".toByteArray()
        val model = descriptorFor(bytes)
        val downloader = TestDownloader(
            temporaryFolder.newFolder("wrong-task-work"), bytes, interrupt = false
        )
        val coordinator = createCoordinator(model, downloader, "wrong-task")
        val installed = coordinator.install(model.id, model.version)
        val file = File(temporaryFolder.root, "registry-wrong-task.json")
        val registry = FileInstalledModelRegistry(file)
        val previousAsr = installed.copy(id = "existing-asr", task = AiModelTask.ASR, active = false)
        val previousLlm = installed.copy(id = "existing-llm", task = AiModelTask.LLM, active = false)
        registry.upsert(previousAsr)
        registry.upsert(previousLlm)
        registry.setActive(previousAsr.id, previousAsr.version)
        registry.setActive(previousLlm.id, previousLlm.version)
        registry.upsert(installed.copy(task = AiModelTask.ASR))

        val before = file.readBytes()
        assertThrows(ModelManifestException::class.java) {
            coordinator.activate(model.id, model.version)
        }
        assertArrayEquals(before, file.readBytes())
        assertTrue(File(installed.artifactPath).isFile)
        val records = registry.list().associateBy { it.id }
        assertTrue(records.getValue(previousAsr.id).active)
        assertTrue(records.getValue(previousLlm.id).active)
        assertFalse(records.getValue(installed.id).active)

        // The same verified artifact can be activated when the record has the
        // correct task (as it does after a valid installation).
        registry.upsert(installed)
        coordinator.activate(model.id, model.version)
        assertTrue(registry.list().single { it.id == installed.id }.active)
        assertTrue(registry.list().single { it.id == previousAsr.id }.active)
        assertFalse(registry.list().single { it.id == previousLlm.id }.active)
    }

    @Test
    fun interruptedDownloadKeepsPartialFileAndResumeMetadata() {
        val bytes = "a model payload that can be resumed".toByteArray()
        val model = descriptorFor(bytes)
        val workDirectory = temporaryFolder.newFolder("interrupted-work")
        val downloader = TestDownloader(workDirectory, bytes, interrupt = true)
        val coordinator = createCoordinator(model, downloader, "interrupted")

        assertThrows(IOException::class.java) {
            coordinator.install(model.id, model.version)
        }

        assertTrue(downloader.partial.isFile)
        assertTrue(downloader.metadata.isFile)
        assertEquals(0, downloader.discardCalls)
    }

    @Test
    fun transientHttpErrorsPreserveCoordinatorResumeUntilSuccessfulInstall() {
        val bytes = "abcdef".toByteArray()
        val prefix = bytes.copyOf(2)
        val model = descriptorFor(bytes)
        val workDirectory = temporaryFolder.newFolder("retry-http-work")
        val tag = "\"revision-1\""
        val source = URL(model.sourceUri)
        val responses = listOf(
            ModelDownloadConnection(source, 200,
                mapOf("ETag" to tag, "Content-Length" to bytes.size.toString()), prefix),
            ModelDownloadConnection(source, 503, emptyMap(), byteArrayOf()),
            ModelDownloadConnection(source, 429, emptyMap(), byteArrayOf()),
            ModelDownloadConnection(source, 206,
                mapOf("ETag" to tag, "Content-Range" to "bytes 2-5/6",
                    "Content-Length" to "4"), bytes.copyOfRange(2, bytes.size))
        )
        var requestCount = 0
        val downloader = ResumableModelDownloader(workDirectory, 1024L, 1000, 1000) { url ->
            assertEquals(model.sourceUri, url.toExternalForm())
            responses[requestCount++]
        }
        val coordinator = createCoordinator(model, downloader, "retry-http")
        val registry = FileInstalledModelRegistry(File(temporaryFolder.root, "registry-retry-http.json"))

        assertThrows(IOException::class.java) {
            coordinator.install(model.id, model.version)
        }
        val partial = workDirectory.listFiles().orEmpty().single { it.name.endsWith(".part") }
        val metadata = workDirectory.listFiles().orEmpty().single { it.name.endsWith(".resume.json") }
        val savedPartial = partial.readBytes()
        val savedMetadata = metadata.readBytes()
        assertArrayEquals(prefix, savedPartial)
        assertTrue(savedMetadata.isNotEmpty())
        assertTrue(registry.list().isEmpty())
        assertTrue(responses[0].disconnected)
        assertNull(responses[0].getRequestProperty("Range"))

        for (attempt in 1..2) {
            assertThrows(IOException::class.java) {
                coordinator.install(model.id, model.version)
            }
            assertArrayEquals(savedPartial, partial.readBytes())
            assertArrayEquals(savedMetadata, metadata.readBytes())
            assertTrue(registry.list().isEmpty())
            assertEquals("bytes=2-", responses[attempt].getRequestProperty("Range"))
            assertEquals(tag, responses[attempt].getRequestProperty("If-Range"))
            assertTrue(responses.take(requestCount).all { it.disconnected })
        }

        val installed = coordinator.install(model.id, model.version)

        assertEquals(4, requestCount)
        assertEquals("bytes=2-", responses.last().getRequestProperty("Range"))
        assertEquals(tag, responses.last().getRequestProperty("If-Range"))
        assertTrue(responses.all { it.disconnected })
        assertArrayEquals(bytes, File(installed.artifactPath).readBytes())
        assertEquals(installed, registry.list().single())
        assertFalse(installed.active)
        assertFalse(partial.exists())
        assertFalse(metadata.exists())
        assertTrue(workDirectory.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun activationRejectsArtifactTamperedAfterInstallation() {
        val bytes = "verified local model bytes".toByteArray()
        val model = descriptorFor(bytes)
        val downloader = TestDownloader(
            temporaryFolder.newFolder("activation-work"), bytes, interrupt = false
        )
        val coordinator = createCoordinator(model, downloader, "activation")
        val installed = coordinator.install(model.id, model.version)

        val tamperedBytes = bytes.copyOf().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        File(installed.artifactPath).writeBytes(tamperedBytes)

        assertThrows(ModelManifestException::class.java) {
            coordinator.activate(model.id, model.version)
        }
        val persisted = FileInstalledModelRegistry(
            File(temporaryFolder.root, "registry-activation.json")
        ).list().single()
        assertFalse("Tampered model must remain inactive", persisted.active)
    }

    @Test
    fun activationDoesNotRequireSpaceForSecondArtifactButStillChecksRamAndAbi() {
        val bytes = "verified model payload".toByteArray()
        val model = descriptorFor(bytes)
        val downloader = TestDownloader(
            temporaryFolder.newFolder("activation-storage-work"), bytes, interrupt = false
        )
        var profile = DeviceModelProfile(
            supportedAbis = setOf("arm64-v8a"),
            availableRamBytes = 8L * 1024 * 1024 * 1024,
            availableStorageBytes = 8L * 1024 * 1024 * 1024
        )
        val coordinator = createCoordinator(model, downloader, "activation-storage",
            deviceProfile = { profile })
        coordinator.install(model.id, model.version)
        val file = File(temporaryFolder.root, "registry-activation-storage.json")
        val registry = FileInstalledModelRegistry(file)
        val before = file.readBytes()

        profile = profile.copy(availableStorageBytes = 0L, availableRamBytes = 0L)
        assertThrows(ModelManifestException::class.java) {
            coordinator.activate(model.id, model.version)
        }
        assertArrayEquals(before, file.readBytes())

        profile = profile.copy(availableRamBytes = 8L * 1024 * 1024 * 1024, supportedAbis = setOf("x86"))
        assertThrows(ModelManifestException::class.java) {
            coordinator.activate(model.id, model.version)
        }
        assertArrayEquals(before, file.readBytes())

        profile = profile.copy(supportedAbis = setOf("arm64-v8a"))
        coordinator.activate(model.id, model.version)
        assertTrue(registry.list().single().active)
    }

    @Test
    fun activationRejectsValidBytesOutsideManagedArtifactPath() {
        val bytes = "verified model payload".toByteArray()
        val model = descriptorFor(bytes)
        val downloader = TestDownloader(
            temporaryFolder.newFolder("activation-path-work"), bytes, interrupt = false
        )
        val coordinator = createCoordinator(model, downloader, "activation-path")
        val installed = coordinator.install(model.id, model.version)
        val external = temporaryFolder.newFile("external-artifact.bin").apply { writeBytes(bytes) }
        val file = File(temporaryFolder.root, "registry-activation-path.json")
        val registry = FileInstalledModelRegistry(file)
        registry.upsert(installed.copy(artifactPath = external.absolutePath))
        val before = file.readBytes()

        assertThrows(ModelManifestException::class.java) {
            coordinator.activate(model.id, model.version)
        }
        assertArrayEquals(before, file.readBytes())
        assertArrayEquals(bytes, external.readBytes())
        assertTrue(File(installed.artifactPath).isFile)
    }

    @Test
    fun activationRejectsSymlinkAtExpectedArtifactPathEvenWithValidBytes() {
        val bytes = "verified model payload".toByteArray()
        val model = descriptorFor(bytes)
        val downloader = TestDownloader(
            temporaryFolder.newFolder("activation-symlink-work"), bytes, interrupt = false
        )
        val coordinator = createCoordinator(model, downloader, "activation-symlink")
        val installed = coordinator.install(model.id, model.version)
        val artifact = File(installed.artifactPath)
        val external = temporaryFolder.newFile("external-link-target.bin").apply { writeBytes(bytes) }
        assertTrue(artifact.delete())
        java.nio.file.Files.createSymbolicLink(artifact.toPath(), external.toPath())
        try {
            val file = File(temporaryFolder.root, "registry-activation-symlink.json")
            val before = file.readBytes()
            assertThrows(ModelManifestException::class.java) {
                coordinator.activate(model.id, model.version)
            }
            assertArrayEquals(before, file.readBytes())
            assertArrayEquals(bytes, external.readBytes())
        } finally {
            java.nio.file.Files.deleteIfExists(artifact.toPath())
        }
    }

    @Test
    fun interruptedRegistryCommitRecoversVerifiedArtifactWithoutAnotherDownload() {
        val bytes = "completed but unregistered model".toByteArray()
        val model = descriptorFor(bytes)
        val downloader = TestDownloader(
            temporaryFolder.newFolder("recover-work"), bytes, interrupt = true
        )
        val coordinator = createCoordinator(model, downloader, "recover",
            deviceProfile = { DeviceModelProfile(setOf("arm64-v8a"), 8L * 1024 * 1024 * 1024, 0L) })
        val artifact = File(temporaryFolder.root, "models-recover/${model.id}/${model.version}/model.bin")
        artifact.parentFile!!.mkdirs()
        artifact.writeBytes(bytes)
        val states = mutableListOf<ModelInstallState>()

        val recovered = coordinator.install(model.id, model.version) { states += it }

        assertEquals(artifact.canonicalPath, recovered.artifactPath)
        assertFalse(recovered.active)
        assertArrayEquals(bytes, artifact.readBytes())
        assertFalse(downloader.partial.exists())
        assertEquals(listOf(ModelInstallState.QUEUED, ModelInstallState.VERIFYING,
            ModelInstallState.CHECKING_COMPATIBILITY, ModelInstallState.INSTALLED), states)
        val registry = FileInstalledModelRegistry(File(temporaryFolder.root, "registry-recover.json"))
        assertEquals(recovered, registry.list().single())
        coordinator.activate(model.id, model.version)
        assertTrue(registry.list().single().active)
    }

    @Test
    fun interruptedRegistryCommitDoesNotAdoptOrOverwriteInvalidArtifact() {
        val bytes = "valid bytes".toByteArray()
        val model = descriptorFor(bytes)
        val downloader = TestDownloader(
            temporaryFolder.newFolder("recover-invalid-work"), bytes, interrupt = true
        )
        val coordinator = createCoordinator(model, downloader, "recover-invalid")
        val artifact = File(temporaryFolder.root, "models-recover-invalid/${model.id}/${model.version}/model.bin")
        artifact.parentFile!!.mkdirs()
        val invalid = bytes.copyOf().apply { this[0] = 0 }
        artifact.writeBytes(invalid)
        val states = mutableListOf<ModelInstallState>()

        assertThrows(ModelManifestException::class.java) {
            coordinator.install(model.id, model.version) { states += it }
        }

        assertArrayEquals(invalid, artifact.readBytes())
        assertFalse(downloader.partial.exists())
        assertEquals(0, downloader.discardCalls)
        assertEquals(listOf(ModelInstallState.QUEUED, ModelInstallState.VERIFYING,
            ModelInstallState.FAILED), states)
        assertTrue(FileInstalledModelRegistry(
            File(temporaryFolder.root, "registry-recover-invalid.json")
        ).list().isEmpty())
    }

    @Test
    fun interruptedRegistryCommitRechecksCurrentTrustAndPreservesArtifact() {
        val bytes = "completed model".toByteArray()
        val model = descriptorFor(bytes)
        val fixture = createVerifiedCatalog(model, "recover-revoked")
        val revokedBundle = trustBundle(2L, fixture.modelKey, status = "REVOKED")
        val downloader = TestDownloader(
            temporaryFolder.newFolder("recover-revoked-work"), bytes, interrupt = true
        )
        val coordinator = createCoordinator(model, downloader, "recover-revoked", fixture.catalog,
            deviceProfile = {
                fixture.trustStore.installSignedBundle(
                    revokedBundle, sign(revokedBundle, fixture.rootKey.private)
                )
                DeviceModelProfile(setOf("arm64-v8a"), 8L * 1024 * 1024 * 1024, 0L)
            })
        val artifact = File(temporaryFolder.root, "models-recover-revoked/${model.id}/${model.version}/model.bin")
        artifact.parentFile!!.mkdirs()
        artifact.writeBytes(bytes)

        assertThrows(ModelManifestException::class.java) {
            coordinator.install(model.id, model.version)
        }
        assertArrayEquals(bytes, artifact.readBytes())
        assertFalse(downloader.partial.exists())
        assertTrue(FileInstalledModelRegistry(
            File(temporaryFolder.root, "registry-recover-revoked.json")
        ).list().isEmpty())
    }

    @Test
    fun removalClearsStaleInactiveRecordAfterArtifactDirectoryWasAlreadyDeleted() {
        val bytes = "verified model payload".toByteArray()
        val model = descriptorFor(bytes)
        val downloader = TestDownloader(
            temporaryFolder.newFolder("remove-stale-work"), bytes, interrupt = false
        )
        val coordinator = createCoordinator(model, downloader, "remove-stale")
        val installed = coordinator.install(model.id, model.version)
        val registry = FileInstalledModelRegistry(File(temporaryFolder.root, "registry-remove-stale.json"))
        assertTrue(File(installed.artifactPath).parentFile!!.deleteRecursively())
        assertTrue(coordinator.remove(model.id, model.version))
        assertTrue(registry.list().isEmpty())
        assertFalse(coordinator.remove(model.id, model.version))
        val reinstalled = coordinator.install(model.id, model.version)
        assertArrayEquals(bytes, File(reinstalled.artifactPath).readBytes())
    }

    @Test
    fun successfulInstallDiscardsTemporaryDownloadAndPersistsTask() {
        val bytes = "verified local model bytes".toByteArray()
        val model = descriptorFor(bytes)
        val workDirectory = temporaryFolder.newFolder("successful-work")
        val downloader = TestDownloader(workDirectory, bytes, interrupt = false)
        val coordinator = createCoordinator(model, downloader, "successful")

        val installed = coordinator.install(model.id, model.version)

        assertEquals(AiModelTask.LLM, installed.task)
        assertTrue(File(installed.artifactPath).isFile)
        assertEquals(1, downloader.discardCalls)
        assertFalse(downloader.partial.exists())
        assertFalse(downloader.metadata.exists())
    }

    @Test(timeout = 20_000)
    fun lateInstallerDoesNotOverwriteAnotherCoordinatorsActiveRecord() {
        val result = interleavedInstallation("concurrent-active") { coordinator, model, _ ->
            coordinator.activate(model.id, model.version)
        }
        val winner = result.secondRecord.copy(active = true)

        assertEquals(winner, result.registry.list().single())
        assertArrayEquals(result.bytes, result.artifact.readBytes())
        if (result.secondFinishedBeforeFirstResumed) {
            result.firstResult.onSuccess { assertEquals(winner, it) }
        } else {
            assertEquals(result.secondRecord, result.firstResult.getOrThrow())
        }
    }

    @Test(timeout = 20_000)
    fun lateInstallerDoesNotRegisterAnArtifactRemovedByAnotherCoordinator() {
        val result = interleavedInstallation("concurrent-remove") { coordinator, model, _ ->
            assertTrue(coordinator.remove(model.id, model.version))
        }

        if (result.secondFinishedBeforeFirstResumed) {
            assertTrue("An installation without an artifact must fail", result.firstResult.isFailure)
            assertFalse(result.firstStates.contains(ModelInstallState.INSTALLED))
        } else {
            // A committed before B acquired the lifecycle guard and removed it.
            assertEquals(result.secondRecord, result.firstResult.getOrThrow())
            assertTrue(result.firstStates.contains(ModelInstallState.INSTALLED))
        }
        assertTrue(result.registry.list().isEmpty())
        assertFalse(result.artifact.exists())
    }

    @Test(timeout = 20_000)
    fun failedLateCommitDoesNotDeleteAnotherCoordinatorsRegisteredArtifact() {
        val result = interleavedInstallation("concurrent-revocation") { _, _, fixture ->
            val revokedBundle = trustBundle(2L, fixture.modelKey, status = "REVOKED")
            fixture.trustStore.installSignedBundle(
                revokedBundle, sign(revokedBundle, fixture.rootKey.private)
            )
        }

        if (result.secondFinishedBeforeFirstResumed) {
            assertTrue(result.firstResult.exceptionOrNull() is ModelManifestException)
        } else {
            // Revocation followed A's completed, authorized installation.
            assertEquals(result.secondRecord, result.firstResult.getOrThrow())
        }
        assertEquals(result.secondRecord, result.registry.list().single())
        assertTrue("Rollback must preserve an artifact already registered by another installer", result.artifact.isFile)
        assertArrayEquals(result.bytes, result.artifact.readBytes())
    }

    private data class InterleavedInstallationResult(
        val firstResult: Result<InstalledModelRecord>,
        val secondRecord: InstalledModelRecord,
        val firstStates: List<ModelInstallState>,
        val registry: FileInstalledModelRegistry,
        val artifact: File,
        val bytes: ByteArray,
        val secondFinishedBeforeFirstResumed: Boolean
    )

    private fun interleavedInstallation(
        suffix: String,
        afterSecondCommit: (ModelInstallationCoordinator, AiModelDescriptor, VerifiedCatalogFixture) -> Unit
    ): InterleavedInstallationResult {
        val bytes = "shared verified installation payload".toByteArray()
        val model = descriptorFor(bytes)
        val fixture = createVerifiedCatalog(model, suffix)
        val directory = temporaryFolder.newFolder("models-$suffix")
        val artifact = File(directory, "${model.id}/${model.version}/model.bin")
        val registry = FileInstalledModelRegistry(File(temporaryFolder.root, "registry-$suffix.json"))
        val published = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val secondFinished = CountDownLatch(1)
        val firstResult = AtomicReference<Result<InstalledModelRecord>>()
        val secondResult = AtomicReference<Result<InstalledModelRecord>>()
        val firstStates = mutableListOf<ModelInstallState>()
        val first = createCoordinator(model,
            TestDownloader(temporaryFolder.newFolder("$suffix-first-download"), bytes, false),
            suffix, fixture.catalog, artifactDirectory = directory, nowEpochMillis = {
                // This boundary follows publication but precedes the registry commit.
                published.countDown()
                check(releaseFirst.await(10, TimeUnit.SECONDS)) { "Paused installer was not released" }
                111L
            })
        val second = createCoordinator(model,
            TestDownloader(temporaryFolder.newFolder("$suffix-second-download"), bytes, true),
            suffix, fixture.catalog, artifactDirectory = directory, nowEpochMillis = { 222L })
        val firstThread = Thread({
            firstResult.set(runCatching { first.install(model.id, model.version) { firstStates += it } })
        }, "$suffix-first").apply { isDaemon = true }
        val secondThread = Thread({
            try {
                secondResult.set(runCatching {
                    val installed = try {
                        second.install(model.id, model.version)
                    } catch (duplicate: IllegalArgumentException) {
                        // A serialized contender may find A already committed.
                        // Keep the winning record, then perform the requested action.
                        val existing = registry.list().singleOrNull {
                            it.id == model.id && it.version == model.version &&
                                it.sha256 == model.sha256 && it.task == model.task &&
                                it.artifactPath == artifact.absolutePath
                        }
                        if (duplicate is ModelManifestException || existing == null) throw duplicate
                        existing
                    }
                    afterSecondCommit(second, model, fixture)
                    installed
                })
            } finally {
                secondFinished.countDown()
            }
        }, "$suffix-second").apply { isDaemon = true }
        var secondFinishedBeforeFirstResumed = false
        firstThread.start()
        try {
            assertTrue("First installer did not publish its artifact", published.await(5, TimeUnit.SECONDS))
            assertArrayEquals(bytes, artifact.readBytes())
            secondThread.start()
            secondFinishedBeforeFirstResumed = awaitInterleavedSecondOutcome(secondThread, secondFinished)
            if (secondFinishedBeforeFirstResumed) secondResult.get().getOrThrow()
        } finally {
            releaseFirst.countDown()
            firstThread.join(5_000)
            if (secondThread.isAlive) secondThread.join(5_000)
        }
        assertFalse("First installer did not finish", firstThread.isAlive)
        assertFalse("Second installer did not finish", secondThread.isAlive)
        return InterleavedInstallationResult(firstResult.get(), secondResult.get().getOrThrow(),
            firstStates.toList(), registry, artifact, bytes, secondFinishedBeforeFirstResumed)
    }

    private fun awaitInterleavedSecondOutcome(thread: Thread, completed: CountDownLatch): Boolean {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (System.nanoTime() < deadline) {
            if (completed.count == 0L) return true
            if (thread.state == Thread.State.WAITING && thread.stackTrace.any {
                    it.className == "java.util.concurrent.locks.ReentrantLock" &&
                        it.methodName == "lockInterruptibly"
                }) return false
            Thread.sleep(1)
        }
        throw AssertionError("Second coordinator neither completed nor waited for its lifecycle guard")
    }

    private fun descriptorFor(bytes: ByteArray): AiModelDescriptor {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        return AiModelDescriptor(
            id = "demo-model",
            version = "1.0",
            task = AiModelTask.LLM,
            displayName = "Demo",
            languages = setOf("pl"),
            runtimeId = "test-runtime",
            artifactFormat = "GGUF",
            artifactSizeBytes = bytes.size.toLong(),
            sha256 = digest,
            minimumRamBytes = 1024L,
            requiredAbis = setOf("arm64-v8a"),
            licenseId = "Apache-2.0",
            sourceUri = "https://models.example.org/demo.gguf",
            capabilities = setOf("chat")
        )
    }

    private class TestTrustVersionAnchor : ModelTrustVersionAnchor {
        private var checkpoint = ModelTrustCheckpoint(0L, null)

        @Synchronized
        override fun readCheckpoint(): ModelTrustCheckpoint = checkpoint

        @Synchronized
        override fun advanceTo(checkpoint: ModelTrustCheckpoint) {
            check(checkpoint.version >= this.checkpoint.version) { "Kotwica nie może się cofać." }
            check(checkpoint.version != this.checkpoint.version || checkpoint == this.checkpoint) {
                "Ta sama wersja kotwicy nie może wskazywać innego pakietu."
            }
            this.checkpoint = checkpoint
        }
    }

    private class TestManifestFreshnessAnchor(
        initial: ModelManifestCheckpoint
    ) : ModelManifestFreshnessAnchor {
        private var checkpoint = initial
        @Synchronized override fun readCheckpoint(): ModelManifestCheckpoint = checkpoint
        @Synchronized fun publish(next: ModelManifestCheckpoint) {
            require(next.revision >= checkpoint.revision) { "Checkpoint manifestu nie może się cofać." }
            require(next.revision != checkpoint.revision || next.manifestSha256 == checkpoint.manifestSha256) {
                "Ta sama rewizja nie może wskazywać różnych manifestów."
            }
            checkpoint = next
        }
    }

    private data class VerifiedCatalogFixture(
        val catalog: VerifiedAiModelCatalog,
        val freshnessAnchor: TestManifestFreshnessAnchor,
        val trustStore: ModelManifestTrustStore,
        val rootKey: KeyPair,
        val modelKey: KeyPair,
        val manifestBytes: ByteArray,
        val trustBundleBytes: ByteArray
    )

    private fun keyPair(): KeyPair =
        KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    private fun sign(bytes: ByteArray, privateKey: PrivateKey): String {
        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(privateKey)
        signer.update(bytes)
        return Base64.getEncoder().encodeToString(signer.sign())
    }

    private fun trustBundle(
        version: Long,
        modelKey: KeyPair,
        status: String = "ACTIVE",
        keyId: String = "catalog-key"
    ): ByteArray =
        JSONObject()
            .put("schemaVersion", ModelManifestTrustStore.SCHEMA_VERSION)
            .put("version", version)
            .put(
                "keys",
                JSONArray().put(
                    JSONObject()
                        .put("keyId", keyId)
                        .put("publicKeyX509", Base64.getEncoder().encodeToString(modelKey.public.encoded))
                        .put("status", status)
                )
            )
            .toString()
            .toByteArray(Charsets.UTF_8)

    private fun manifestBytes(model: AiModelDescriptor, revision: Long = 1L): ByteArray {
        val descriptor = JSONObject()
            .put("id", model.id)
            .put("version", model.version)
            .put("task", model.task.name)
            .put("displayName", model.displayName)
            .put("languages", JSONArray(model.languages.sorted()))
            .put("runtimeId", model.runtimeId)
            .put("artifactFormat", model.artifactFormat)
            .put("artifactSizeBytes", model.artifactSizeBytes)
            .put("sha256", model.sha256)
            .put("minimumRamBytes", model.minimumRamBytes ?: JSONObject.NULL)
            .put("requiredAbis", JSONArray(model.requiredAbis.sorted()))
            .put("licenseId", model.licenseId)
            .put("sourceUri", model.sourceUri)
            .put("capabilities", JSONArray(model.capabilities.sorted()))
        return JSONObject()
            .put("schemaVersion", AiModelManifestParser.CURRENT_SCHEMA_VERSION)
            .put("revision", revision)
            .put("models", JSONArray().put(descriptor))
            .toString()
            .toByteArray(Charsets.UTF_8)
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun createVerifiedCatalog(model: AiModelDescriptor, suffix: String): VerifiedCatalogFixture {
        val rootKey = keyPair()
        val modelKey = keyPair()
        val trustStore = ModelManifestTrustStore(
            File(temporaryFolder.root, "trust-$suffix/trust.json"),
            rootKey.public,
            TestTrustVersionAnchor()
        )
        val trustBundleBytes = trustBundle(1L, modelKey)
        trustStore.installSignedBundle(trustBundleBytes, sign(trustBundleBytes, rootKey.private))
        val manifestBytes = manifestBytes(model)
        val manifestSignature = sign(manifestBytes, modelKey.private)
        val freshnessAnchor = TestManifestFreshnessAnchor(
            ModelManifestCheckpoint(1L, sha256(manifestBytes))
        )
        val catalog = VerifiedAiModelCatalog.verify(
            manifestBytes,
            manifestSignature,
            "catalog-key",
            trustStore,
            freshnessAnchor
        )
        return VerifiedCatalogFixture(
            catalog, freshnessAnchor, trustStore, rootKey, modelKey, manifestBytes, trustBundleBytes
        )
    }

    @Test
    fun committedInstallRetainsObserverAndCleanupDiagnosticsWithoutReportingFailure() {
        val bytes = "installed despite ancillary failures".toByteArray()
        val model = descriptorFor(bytes)
        val delegate = TestDownloader(temporaryFolder.newFolder("diagnostic-work"), bytes, false)
        val earlyObserver = IllegalStateException("queued observer")
        val installedObserver = IllegalStateException("installed observer")
        val cleanupFailure = IOException("discard failed")
        var discardCalls = 0
        val downloader = object : ModelArtifactDownloader by delegate {
            override fun discard(model: AiModelDescriptor) {
                discardCalls++
                throw cleanupFailure
            }
        }
        val coordinator = createCoordinator(model, downloader, "diagnostics")
        val states = mutableListOf<ModelInstallState>()

        val report = coordinator.installWithDiagnostics(model.id, model.version) { state ->
            states += state
            when (state) {
                ModelInstallState.QUEUED -> throw earlyObserver
                ModelInstallState.INSTALLED -> throw installedObserver
                else -> Unit
            }
        }

        assertEquals(listOf(ModelInstallState.QUEUED, ModelInstallState.DOWNLOADING,
            ModelInstallState.VERIFYING, ModelInstallState.CHECKING_COMPATIBILITY,
            ModelInstallState.INSTALLED), states)
        assertEquals(listOf(earlyObserver, installedObserver, cleanupFailure),
            report.diagnostics.map { it.failure })
        assertEquals(listOf(ModelInstallDiagnosticPhase.STATE_OBSERVER,
            ModelInstallDiagnosticPhase.STATE_OBSERVER, ModelInstallDiagnosticPhase.DOWNLOAD_CLEANUP),
            report.diagnostics.map { it.phase })
        assertEquals(report.record, FileInstalledModelRegistry(
            File(temporaryFolder.root, "registry-diagnostics.json")).list().single())
        assertArrayEquals(bytes, File(report.record.artifactPath).readBytes())
        assertFalse(delegate.partial.exists())
        assertEquals(1, discardCalls)
    }

    @Test
    fun legacyInstallReturnsCommittedRecordWhenDiscardFails() {
        val bytes = "legacy successful installation".toByteArray()
        val model = descriptorFor(bytes)
        val delegate = TestDownloader(temporaryFolder.newFolder("legacy-cleanup-work"), bytes, false)
        val downloader = object : ModelArtifactDownloader by delegate {
            override fun discard(model: AiModelDescriptor) { throw IOException("cleanup only") }
        }
        val coordinator = createCoordinator(model, downloader, "legacy-cleanup")
        val record = coordinator.install(model.id, model.version)
        assertArrayEquals(bytes, File(record.artifactPath).readBytes())
        assertEquals(record, FileInstalledModelRegistry(
            File(temporaryFolder.root, "registry-legacy-cleanup.json")).list().single())
    }

    @Test
    fun legacyInstallEmitsOneRedactedWarningForCommittedDiagnostics() {
        val bytes = "model with private diagnostic details".toByteArray()
        val model = descriptorFor(bytes).copy(
            id = "private-model-123",
            displayName = "Confidential model name",
            sourceUri = "https://models.example.org/private-model.gguf"
        )
        val delegate = TestDownloader(temporaryFolder.newFolder("redacted-legacy-work"), bytes, false)
        val privateDetails = "${model.id} ${model.displayName} ${model.sourceUri} ${delegate.partial.absolutePath}"
        val observerFailure = IllegalStateException("observer secret: $privateDetails")
        val cleanupFailure = IOException("cleanup secret: $privateDetails")
        val downloader = object : ModelArtifactDownloader by delegate {
            override fun discard(model: AiModelDescriptor) {
                delegate.discard(model)
                throw cleanupFailure
            }
        }
        val coordinator = createCoordinator(model, downloader, "redacted-legacy")
        val warnings = mutableListOf<LogRecord>()
        val handler = object : Handler() {
            override fun publish(record: LogRecord?) { warnings += checkNotNull(record) }
            override fun flush() {}
            override fun close() {}
        }

        val installed = withModelInstallLogger(handler) {
            coordinator.install(model.id, model.version) {
                if (it == ModelInstallState.INSTALLED) throw observerFailure
            }
        }

        assertEquals(1, warnings.size)
        val warning = warnings.single()
        assertEquals(Level.WARNING, warning.level)
        assertTrue(warning.message.isNotBlank())
        assertNull(warning.thrown)
        assertNull(warning.parameters)
        listOf(model.id, model.displayName, model.sourceUri, delegate.partial.absolutePath,
            observerFailure.message.orEmpty(), cleanupFailure.message.orEmpty()).forEach { privateValue ->
            assertFalse(warning.message.contains(privateValue))
        }
        assertEquals(1, delegate.discardCalls)
        assertEquals(installed, FileInstalledModelRegistry(
            File(temporaryFolder.root, "registry-redacted-legacy.json")).list().single())
        assertArrayEquals(bytes, File(installed.artifactPath).readBytes())
    }

    @Test
    fun legacyInstallKeepsCommittedSuccessWhenWarningLoggerThrows() {
        val bytes = "committed installation with unavailable logger".toByteArray()
        val model = descriptorFor(bytes)
        val delegate = TestDownloader(temporaryFolder.newFolder("failed-logger-work"), bytes, false)
        val downloader = object : ModelArtifactDownloader by delegate {
            override fun discard(model: AiModelDescriptor) {
                delegate.discard(model)
                throw IOException("cleanup failed")
            }
        }
        val coordinator = createCoordinator(model, downloader, "failed-logger")
        var warningAttempts = 0
        val handler = object : Handler() {
            override fun publish(record: LogRecord?) {
                warningAttempts++
                throw IllegalStateException("logger failed")
            }
            override fun flush() {}
            override fun close() {}
        }
        val states = mutableListOf<ModelInstallState>()

        val installed = withModelInstallLogger(handler) {
            coordinator.install(model.id, model.version) {
                states += it
                if (it == ModelInstallState.INSTALLED) throw IllegalStateException("observer failed")
            }
        }

        assertEquals(1, warningAttempts)
        assertEquals(ModelInstallState.INSTALLED, states.last())
        assertFalse(states.contains(ModelInstallState.FAILED))
        assertEquals(1, delegate.discardCalls)
        assertFalse(delegate.partial.exists())
        assertFalse(delegate.metadata.exists())
        assertEquals(installed, FileInstalledModelRegistry(
            File(temporaryFolder.root, "registry-failed-logger.json")).list().single())
        assertArrayEquals(bytes, File(installed.artifactPath).readBytes())
    }

    private fun <T> withModelInstallLogger(handler: Handler, action: () -> T): T {
        val logger = Logger.getLogger(ModelInstallationCoordinator::class.java.name)
        val previousLevel = logger.level
        val previousFilter = logger.filter
        val previousUseParentHandlers = logger.useParentHandlers
        val previousHandlers = logger.handlers
        try {
            logger.level = Level.ALL
            logger.filter = null
            logger.useParentHandlers = false
            previousHandlers.forEach { logger.removeHandler(it) }
            logger.addHandler(handler)
            return action()
        } finally {
            logger.removeHandler(handler)
            previousHandlers.forEach { logger.addHandler(it) }
            logger.useParentHandlers = previousUseParentHandlers
            logger.filter = previousFilter
            logger.level = previousLevel
        }
    }

    @Test
    fun originalInstallFailureSurvivesFailedNotificationAndDiscard() {
        val model = descriptorFor("expected model".toByteArray())
        val primary = IllegalStateException("original download failure")
        val observer = IllegalArgumentException("failed-state observer")
        val cleanup = IOException("discard failure")
        var discardCalls = 0
        val downloader = object : ModelArtifactDownloader {
            override fun download(model: AiModelDescriptor): File = throw primary
            override fun discard(model: AiModelDescriptor) {
                discardCalls++
                throw cleanup
            }
        }
        val coordinator = createCoordinator(model, downloader, "primary-failure")
        val failure = assertThrows(IllegalStateException::class.java) {
            coordinator.install(model.id, model.version) {
                if (it == ModelInstallState.FAILED) throw observer
            }
        }
        assertSame(primary, failure)
        assertEquals(setOf(observer, cleanup), failure.suppressed.toSet())
        assertEquals(1, discardCalls)
        assertTrue(FileInstalledModelRegistry(
            File(temporaryFolder.root, "registry-primary-failure.json")).list().isEmpty())
    }

    @Test
    fun failedObserverDoesNotDiscardResumableInterruptedTransfer() {
        val model = descriptorFor("resumable model bytes".toByteArray())
        val delegate = TestDownloader(temporaryFolder.newFolder("observer-resume-work"),
            "resumable model bytes".toByteArray(), true)
        val observer = IllegalStateException("failed observer")
        var original: IOException? = null
        val downloader = object : ModelArtifactDownloader by delegate {
            override fun download(model: AiModelDescriptor): File = try {
                delegate.download(model)
            } catch (failure: IOException) {
                original = failure
                throw failure
            }
        }
        val coordinator = createCoordinator(model, downloader, "observer-resume")
        val failure = assertThrows(IOException::class.java) {
            coordinator.install(model.id, model.version) {
                if (it == ModelInstallState.FAILED) throw observer
            }
        }
        assertSame(original, failure)
        assertEquals(listOf(observer), failure.suppressed.toList())
        assertTrue(delegate.partial.exists())
        assertTrue(delegate.metadata.exists())
        assertEquals(0, delegate.discardCalls)
    }

    @Test
    fun repeatedExceptionInstanceDoesNotCauseSelfSuppression() {
        val model = descriptorFor("same failure".toByteArray())
        val primary = IllegalStateException("shared failure")
        val downloader = object : ModelArtifactDownloader {
            override fun download(model: AiModelDescriptor): File = throw primary
            override fun discard(model: AiModelDescriptor) { throw primary }
        }
        val coordinator = createCoordinator(model, downloader, "same-failure")
        val failure = assertThrows(IllegalStateException::class.java) {
            coordinator.install(model.id, model.version) {
                if (it == ModelInstallState.FAILED) throw primary
            }
        }
        assertSame(primary, failure)
        assertTrue(failure.suppressed.isEmpty())
    }

    @Test
    fun observerCancellationStillStopsBeforeDownload() {
        val model = descriptorFor("cancelled model".toByteArray())
        val cancelled = java.util.concurrent.CancellationException("cancelled")
        var downloadCalls = 0
        val downloader = object : ModelArtifactDownloader {
            override fun download(model: AiModelDescriptor): File {
                downloadCalls++
                throw AssertionError("Download must not start after cancellation")
            }
            override fun discard(model: AiModelDescriptor) {
                throw AssertionError("No download to discard")
            }
        }
        val coordinator = createCoordinator(model, downloader, "observer-cancel")
        val failure = assertThrows(java.util.concurrent.CancellationException::class.java) {
            coordinator.install(model.id, model.version) {
                if (it == ModelInstallState.QUEUED) throw cancelled
            }
        }
        assertSame(cancelled, failure)
        assertEquals(0, downloadCalls)
        assertTrue(FileInstalledModelRegistry(
            File(temporaryFolder.root, "registry-observer-cancel.json")).list().isEmpty())
    }

    @Test
    fun secondaryControlFailurePropagatesAndRetainsTheOriginalInstallFailure() {
        val scenarios = listOf(
            "observer-cancel" to java.util.concurrent.CancellationException("observer cancellation"),
            "cleanup-cancel" to java.util.concurrent.CancellationException("cleanup cancellation"),
            "observer-fatal" to AssertionError("observer fatal failure"),
            "cleanup-fatal" to AssertionError("cleanup fatal failure")
        )
        for ((suffix, controlFailure) in scenarios) {
            val model = descriptorFor("control failure model".toByteArray())
            val original = IllegalStateException("original install failure")
            val downloader = object : ModelArtifactDownloader {
                override fun download(model: AiModelDescriptor): File = throw original
                override fun discard(model: AiModelDescriptor) {
                    if (suffix.startsWith("cleanup")) throw controlFailure
                }
            }
            val coordinator = createCoordinator(model, downloader, suffix)
            val failure = assertThrows(Throwable::class.java) {
                coordinator.install(model.id, model.version) {
                    if (it == ModelInstallState.FAILED && suffix.startsWith("observer")) throw controlFailure
                }
            }
            assertSame(suffix, controlFailure, failure)
            assertEquals(suffix, listOf(original), failure.suppressed.toList())
            assertTrue(FileInstalledModelRegistry(
                File(temporaryFolder.root, "registry-$suffix.json")).list().isEmpty())
        }
    }

    @Test
    fun failedPayloadDeletionStillAttemptsDownloaderCleanup() {
        val bytes = "verified temporary payload".toByteArray()
        val model = descriptorFor(bytes)
        val payload = File(temporaryFolder.newFolder("payload-cleanup-work"), "payload.part")
            .apply { writeBytes(bytes) }
        val undeletableView = object : File(payload.absolutePath) {
            override fun delete(): Boolean = false
        }
        var discardCalls = 0
        val downloader = object : ModelArtifactDownloader {
            override fun download(model: AiModelDescriptor): File = undeletableView
            override fun discard(model: AiModelDescriptor) {
                discardCalls++
                payload.delete()
            }
        }
        val coordinator = createCoordinator(model, downloader, "payload-cleanup")
        val report = coordinator.installWithDiagnostics(model.id, model.version)
        assertEquals(1, discardCalls)
        assertFalse(payload.exists())
        assertArrayEquals(bytes, File(report.record.artifactPath).readBytes())
        assertEquals(ModelInstallDiagnosticPhase.DOWNLOAD_CLEANUP, report.diagnostics.single().phase)
        assertTrue(report.diagnostics.single().failure is IOException)
    }

    private fun createCoordinator(
        model: AiModelDescriptor,
        downloader: ModelArtifactDownloader,
        suffix: String,
        catalog: VerifiedAiModelCatalog = createVerifiedCatalog(model, suffix).catalog,
        deviceProfile: () -> DeviceModelProfile = {
            DeviceModelProfile(
                supportedAbis = setOf("arm64-v8a"),
                availableRamBytes = 8L * 1024 * 1024 * 1024,
                availableStorageBytes = 8L * 1024 * 1024 * 1024
            )
        },
        artifactDirectory: File = temporaryFolder.newFolder("models-$suffix"),
        nowEpochMillis: () -> Long = { 123L }
    ) = ModelInstallationCoordinator(
        catalog = catalog,
        downloader = downloader,
        artifactStore = FileModelArtifactStore(artifactDirectory),
        registry = FileInstalledModelRegistry(File(temporaryFolder.root, "registry-$suffix.json")),
        deviceProfile = deviceProfile,
        nowEpochMillis = nowEpochMillis
    )

    private class ModelDownloadConnection(
        url: URL,
        private val status: Int,
        private val headers: Map<String, String>,
        private val payload: ByteArray
    ) : HttpURLConnection(url) {
        var disconnected = false
            private set

        override fun connect() = Unit
        override fun disconnect() { disconnected = true }
        override fun usingProxy() = false
        override fun getResponseCode() = status
        override fun getHeaderField(name: String?): String? =
            headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
        override fun getInputStream() = ByteArrayInputStream(payload)
    }

    private class TestDownloader(
        private val workDirectory: File,
        private val bytes: ByteArray,
        private val interrupt: Boolean,
        private val afterDownload: (() -> Unit)? = null
    ) : ModelArtifactDownloader {
        val partial = File(workDirectory, "demo-model-1.0.part")
        val metadata = File(workDirectory, "demo-model-1.0.resume.json")
        var discardCalls = 0

        override fun download(model: AiModelDescriptor): File {
            if (!workDirectory.exists()) workDirectory.mkdirs()
            if (interrupt) {
                partial.writeBytes(bytes.copyOfRange(0, (bytes.size / 2).coerceAtLeast(1)))
                metadata.writeText("validator")
                throw IOException("Przerwane połączenie.")
            }
            partial.writeBytes(bytes)
            metadata.writeText("validator")
            afterDownload?.invoke()
            return partial
        }

        override fun discard(model: AiModelDescriptor) {
            discardCalls++
            partial.delete()
            metadata.delete()
        }
    }

    @Test
    fun coordinatorRejectsInstallIfTrustChangesDuringDownload() {
        val bytes = "verified local model bytes".toByteArray()
        val model = descriptorFor(bytes)
        val fixture = createVerifiedCatalog(model, "revoked-during-download")
        val revokedBundle = trustBundle(2L, fixture.modelKey, status = "REVOKED")
        val downloader = TestDownloader(
            temporaryFolder.newFolder("revoked-during-download-work"),
            bytes,
            interrupt = false,
            afterDownload = {
                fixture.trustStore.installSignedBundle(
                    revokedBundle,
                    sign(revokedBundle, fixture.rootKey.private)
                )
            }
        )
        val coordinator = createCoordinator(
            model, downloader, "revoked-during-download", fixture.catalog
        )

        assertThrows(ModelManifestException::class.java) {
            coordinator.install(model.id, model.version)
        }
        assertTrue(
            FileInstalledModelRegistry(
                File(temporaryFolder.root, "registry-revoked-during-download.json")
            ).list().isEmpty()
        )
        assertEquals(1, downloader.discardCalls)
        assertFalse(
            File(temporaryFolder.root, "models-revoked-during-download/demo-model/1.0/model.bin").exists()
        )
    }

    @Test
    fun coordinatorRejectsActivationAfterManifestSigningKeyIsRevoked() {
        val bytes = "verified local model bytes".toByteArray()
        val model = descriptorFor(bytes)
        val fixture = createVerifiedCatalog(model, "revoked-activation")
        val downloader = TestDownloader(
            temporaryFolder.newFolder("revoked-activation-work"), bytes, interrupt = false
        )
        val coordinator = createCoordinator(model, downloader, "revoked-activation", fixture.catalog)
        val installed = coordinator.install(model.id, model.version)

        val revokedBundle = trustBundle(2L, fixture.modelKey, status = "REVOKED")
        fixture.trustStore.installSignedBundle(
            revokedBundle,
            sign(revokedBundle, fixture.rootKey.private)
        )

        assertThrows(ModelManifestException::class.java) {
            coordinator.activate(model.id, model.version)
        }
        val persisted = FileInstalledModelRegistry(
            File(temporaryFolder.root, "registry-revoked-activation.json")
        ).list().single()
        assertEquals(installed.artifactPath, persisted.artifactPath)
        assertFalse("Revoked catalog must not activate an installed artifact", persisted.active)
    }


    @Test
    fun coordinatorRejectsInstallIfFreshnessAdvancesDuringDownload() {
        val bytes = "verified model before checkpoint advance".toByteArray()
        val model = descriptorFor(bytes)
        val fixture = createVerifiedCatalog(model, "freshness-during-download")
        val downloader = TestDownloader(
            temporaryFolder.newFolder("freshness-during-download-work"),
            bytes,
            interrupt = false,
            afterDownload = {
                fixture.freshnessAnchor.publish(ModelManifestCheckpoint(2L, "a".repeat(64)))
            }
        )
        val coordinator = createCoordinator(model, downloader, "freshness-during-download", fixture.catalog)
        assertThrows(ModelManifestException::class.java) {
            coordinator.install(model.id, model.version)
        }
        assertTrue(FileInstalledModelRegistry(
            File(temporaryFolder.root, "registry-freshness-during-download.json")
        ).list().isEmpty())
        assertEquals(1, downloader.discardCalls)
        assertFalse(File(temporaryFolder.root, "models-freshness-during-download/demo-model/1.0/model.bin").exists())
    }

    @Test
    fun freshnessAnchorRejectsRollbackAndSameRevisionEquivocation() {
        val anchor = TestManifestFreshnessAnchor(
            ModelManifestCheckpoint(4L, "4".repeat(64))
        )
        assertThrows(IllegalArgumentException::class.java) {
            anchor.publish(ModelManifestCheckpoint(3L, "3".repeat(64)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            anchor.publish(ModelManifestCheckpoint(4L, "5".repeat(64)))
        }
        anchor.publish(ModelManifestCheckpoint(5L, "5".repeat(64)))
        assertEquals(5L, anchor.readCheckpoint().revision)
    }

    @Test
    fun verifiedCatalogRejectsReplayAfterFreshnessCheckpointAdvances() {
        val model = descriptorFor("freshness replay".toByteArray())
        val fixture = createVerifiedCatalog(model, "freshness-replay")
        fixture.catalog.assertCurrent()
        fixture.freshnessAnchor.publish(ModelManifestCheckpoint(2L, "a".repeat(64)))
        assertThrows(ModelManifestException::class.java) { fixture.catalog.assertCurrent() }
        assertThrows(ModelManifestException::class.java) { fixture.catalog.withCurrentProof { "must not commit" } }
    }

    @Test
    fun verifiedCatalogRejectsSameRevisionWithDifferentManifestDigest() {
        val model = descriptorFor("same revision equivocation".toByteArray())
        val rootKey = keyPair()
        val modelKey = keyPair()
        val trustStore = ModelManifestTrustStore(
            File(temporaryFolder.root, "trust-same-revision/trust.json"),
            rootKey.public,
            TestTrustVersionAnchor()
        )
        val bundle = trustBundle(1L, modelKey)
        trustStore.installSignedBundle(bundle, sign(bundle, rootKey.private))
        val bytes = manifestBytes(model, revision = 7L)
        val signature = sign(bytes, modelKey.private)
        val anchor = TestManifestFreshnessAnchor(ModelManifestCheckpoint(7L, "0".repeat(64)))
        assertThrows(ModelManifestException::class.java) {
            VerifiedAiModelCatalog.verify(bytes, signature, "catalog-key", trustStore, anchor)
        }
    }

    @Test
    fun verifiedCatalogRejectsManifestWithoutMonotonicRevision() {
        val model = descriptorFor("missing revision".toByteArray())
        val rootKey = keyPair()
        val modelKey = keyPair()
        val trustStore = ModelManifestTrustStore(
            File(temporaryFolder.root, "trust-missing-revision/trust.json"),
            rootKey.public,
            TestTrustVersionAnchor()
        )
        val bundle = trustBundle(1L, modelKey)
        trustStore.installSignedBundle(bundle, sign(bundle, rootKey.private))
        val bytes = JSONObject()
            .put("schemaVersion", AiModelManifestParser.CURRENT_SCHEMA_VERSION)
            .put("models", JSONArray().put(JSONObject()
                .put("id", model.id).put("version", model.version).put("task", model.task.name)
                .put("displayName", model.displayName).put("languages", JSONArray(model.languages.toList()))
                .put("runtimeId", model.runtimeId).put("artifactFormat", model.artifactFormat)
                .put("artifactSizeBytes", model.artifactSizeBytes).put("sha256", model.sha256)
                .put("minimumRamBytes", JSONObject.NULL).put("requiredAbis", JSONArray())
                .put("licenseId", model.licenseId).put("sourceUri", model.sourceUri)
                .put("capabilities", JSONArray())))
            .toString().toByteArray(Charsets.UTF_8)
        val anchor = TestManifestFreshnessAnchor(ModelManifestCheckpoint(1L, sha256(bytes)))
        assertThrows(ModelManifestException::class.java) {
            VerifiedAiModelCatalog.verify(bytes, sign(bytes, modelKey.private), "catalog-key", trustStore, anchor)
        }
    }

    @Test
    fun verifiedCatalogBindsManifestAndExactTrustCheckpoint() {
        val model = descriptorFor("verified model".toByteArray())
        val fixture = createVerifiedCatalog(model, "provenance")

        assertEquals(sha256(fixture.manifestBytes), fixture.catalog.provenance.manifestSha256)
        assertEquals("catalog-key", fixture.catalog.provenance.signingKeyId)
        assertEquals(1L, fixture.catalog.provenance.trustBundleVersion)
        assertEquals(sha256(fixture.trustBundleBytes), fixture.catalog.provenance.trustBundleSha256)
        fixture.catalog.assertCurrent()

        val rotatedBundle = trustBundle(2L, fixture.modelKey, status = "ACTIVE")
        fixture.trustStore.installSignedBundle(
            rotatedBundle,
            sign(rotatedBundle, fixture.rootKey.private)
        )
        assertThrows(ModelManifestException::class.java) {
            fixture.catalog.assertCurrent()
        }
    }

    @Test
    fun verifiedCatalogDoesNotExposeMutableDescriptorCollections() {
        val model = descriptorFor("immutable metadata".toByteArray())
        val fixture = createVerifiedCatalog(model, "immutable-metadata")
        val descriptor = requireNotNull(fixture.catalog.find(model.id, model.version))

        @Suppress("UNCHECKED_CAST")
        val languages = descriptor.languages as MutableSet<String>
        assertThrows(UnsupportedOperationException::class.java) {
            languages.add("en")
        }

        @Suppress("UNCHECKED_CAST")
        val listed = fixture.catalog.list() as MutableList<AiModelDescriptor>
        assertThrows(UnsupportedOperationException::class.java) {
            listed.clear()
        }
        assertNotNull(fixture.catalog.find(model.id, model.version))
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

    @Test(timeout = 20_000)
    fun lifecycleGuardInterruptsWaitingInstallerWithoutSideEffects() {
        val suffix = "lifecycle-interrupted-waiter"
        val bytes = "verified lifecycle payload".toByteArray()
        val probe = LifecycleGuardProbe(temporaryFolder.newFolder("$suffix-second-download"), bytes)
        val secondResult = AtomicReference<Result<InstalledModelRecord>>()
        val secondInterrupted = AtomicReference(false)
        val secondFinished = CountDownLatch(1)
        var secondThread: Thread? = null
        try {
            withLifecycleGuardPausedInstall(suffix, bytes) { model, catalog, directory ->
                val second = createCoordinator(model, probe, suffix, catalog,
                    artifactDirectory = directory, nowEpochMillis = probe::nowEpochMillis)
                val worker = Thread({
                    try {
                        secondResult.set(runCatching {
                            second.install(model.id, model.version) { probe.states += it }
                        })
                    } finally {
                        secondInterrupted.set(Thread.currentThread().isInterrupted)
                        secondFinished.countDown()
                    }
                }, "$suffix-second").apply { isDaemon = true }
                secondThread = worker
                worker.start()
                assertTrue("Same-version installer did not wait on an interruptible lifecycle guard",
                    awaitLifecycleGuardWait(worker, secondFinished))
                probe.assertUntouched()

                worker.interrupt()
                assertTrue("Interrupted waiter did not finish", secondFinished.await(5, TimeUnit.SECONDS))
                assertTrue(secondResult.get().exceptionOrNull() is InterruptedException)
                assertTrue("Interrupted waiter must preserve its interrupt flag", secondInterrupted.get())
                probe.assertUntouched()
            }
        } finally {
            stopLifecycleGuardThread(secondThread)
        }
        assertFalse("Waiting installer was left running", secondThread!!.isAlive)
    }

    @Test(timeout = 20_000)
    fun lifecycleGuardAllowsDifferentModelOnTheSameRegistryToComplete() {
        val suffix = "lifecycle-independent-model"
        val bytes = "verified independent model payload".toByteArray()
        val otherModel = descriptorFor(bytes).copy(id = "other-model")
        val otherCatalog = createVerifiedCatalog(otherModel, "$suffix-other").catalog
        val secondResult = AtomicReference<Result<InstalledModelRecord>>()
        val secondFinished = CountDownLatch(1)
        var secondThread: Thread? = null
        val registry = FileInstalledModelRegistry(File(temporaryFolder.root, "registry-$suffix.json"))
        try {
            withLifecycleGuardPausedInstall(suffix, bytes) { _, _, directory ->
                val second = createCoordinator(otherModel,
                    TestDownloader(temporaryFolder.newFolder("$suffix-second-download"), bytes, false),
                    suffix, otherCatalog, artifactDirectory = directory, nowEpochMillis = { 222L })
                val worker = Thread({
                    try {
                        secondResult.set(runCatching { second.install(otherModel.id, otherModel.version) })
                    } finally {
                        secondFinished.countDown()
                    }
                }, "$suffix-second").apply { isDaemon = true }
                secondThread = worker
                worker.start()
                assertTrue("A different model must complete while the first model is paused",
                    secondFinished.await(5, TimeUnit.SECONDS))
                val installed = secondResult.get().getOrThrow()
                assertEquals(otherModel.id, installed.id)
                assertEquals(listOf(installed), registry.list())
                assertArrayEquals(bytes, File(installed.artifactPath).readBytes())
            }
        } finally {
            stopLifecycleGuardThread(secondThread)
        }
        assertFalse("Independent installer was left running", secondThread!!.isAlive)
        assertEquals(setOf("demo-model", otherModel.id), registry.list().map { it.id }.toSet())
    }

    @Test(timeout = 20_000)
    fun lifecycleGuardRejectsSameThreadNestedInstallAcrossCoordinators() {
        val suffix = "lifecycle-nested-install"
        val bytes = "verified nested installation payload".toByteArray()
        val model = descriptorFor(bytes)
        val catalog = createVerifiedCatalog(model, suffix).catalog
        val directory = temporaryFolder.newFolder("models-$suffix")
        val probe = LifecycleGuardProbe(temporaryFolder.newFolder("$suffix-second-download"), bytes)
        val second = createCoordinator(model, probe, suffix, catalog,
            artifactDirectory = directory, nowEpochMillis = probe::nowEpochMillis)
        val nestedResult = AtomicReference<Result<InstalledModelRecord>>()
        val firstResult = AtomicReference<Result<InstalledModelRecord>>()
        val firstFinished = CountDownLatch(1)
        val first = createCoordinator(model,
            TestDownloader(temporaryFolder.newFolder("$suffix-first-download"), bytes, false),
            suffix, catalog, artifactDirectory = directory, nowEpochMillis = {
                nestedResult.set(runCatching {
                    second.install(model.id, model.version) { probe.states += it }
                })
                111L
            })
        val worker = Thread({
            try {
                firstResult.set(runCatching { first.install(model.id, model.version) })
            } finally {
                firstFinished.countDown()
            }
        }, "$suffix-first").apply { isDaemon = true }
        worker.start()
        try {
            assertTrue("Same-thread nested installation must reject promptly without deadlocking",
                firstFinished.await(5, TimeUnit.SECONDS))
            val installed = firstResult.get().getOrThrow()
            assertTrue(nestedResult.get().exceptionOrNull() is IllegalStateException)
            probe.assertUntouched()
            assertEquals(111L, installed.installedAtEpochMillis)
            assertEquals(installed, FileInstalledModelRegistry(
                File(temporaryFolder.root, "registry-$suffix.json")
            ).list().single())
            assertArrayEquals(bytes, File(installed.artifactPath).readBytes())
        } finally {
            stopLifecycleGuardThread(worker)
        }
        assertFalse("Nested installation was left running", worker.isAlive)
    }

    private fun withLifecycleGuardPausedInstall(
        suffix: String,
        bytes: ByteArray,
        action: (AiModelDescriptor, VerifiedAiModelCatalog, File) -> Unit
    ) {
        val model = descriptorFor(bytes)
        val catalog = createVerifiedCatalog(model, suffix).catalog
        val directory = temporaryFolder.newFolder("models-$suffix")
        val artifact = File(directory, "${model.id}/${model.version}/model.bin")
        val published = CountDownLatch(1)
        val releaseFirst = CountDownLatch(1)
        val firstResult = AtomicReference<Result<InstalledModelRecord>>()
        val first = createCoordinator(model,
            TestDownloader(temporaryFolder.newFolder("$suffix-first-download"), bytes, false),
            suffix, catalog, artifactDirectory = directory, nowEpochMillis = {
                published.countDown()
                check(releaseFirst.await(10, TimeUnit.SECONDS)) { "Paused installer was not released" }
                111L
            })
        val worker = Thread({
            firstResult.set(runCatching { first.install(model.id, model.version) })
        }, "$suffix-first").apply { isDaemon = true }
        worker.start()
        try {
            assertTrue("First installer did not publish its artifact", published.await(5, TimeUnit.SECONDS))
            assertArrayEquals(bytes, artifact.readBytes())
            action(model, catalog, directory)
        } finally {
            releaseFirst.countDown()
            worker.join(5_000)
            if (worker.isAlive) stopLifecycleGuardThread(worker)
        }
        assertFalse("First installer was left running", worker.isAlive)
        val installed = firstResult.get().getOrThrow()
        assertEquals(111L, installed.installedAtEpochMillis)
        assertEquals(installed, FileInstalledModelRegistry(
            File(temporaryFolder.root, "registry-$suffix.json")
        ).list().single { it.id == model.id && it.version == model.version })
        assertArrayEquals(bytes, artifact.readBytes())
    }

    private fun awaitLifecycleGuardWait(worker: Thread, finished: CountDownLatch): Boolean {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (System.nanoTime() < deadline && finished.count != 0L) {
            if (worker.state == Thread.State.WAITING && worker.stackTrace.any {
                it.className == "java.util.concurrent.locks.ReentrantLock" &&
                    it.methodName == "lockInterruptibly"
            }) return true
            finished.await(10, TimeUnit.MILLISECONDS)
        }
        return false
    }

    private fun stopLifecycleGuardThread(worker: Thread?) {
        worker ?: return
        worker.interrupt()
        worker.join(1_000)
    }

    private class LifecycleGuardProbe(directory: File, bytes: ByteArray) : ModelArtifactDownloader {
        private val delegate = TestDownloader(directory, bytes, false)
        private val downloadCalls = java.util.concurrent.atomic.AtomicInteger()
        private val clockCalls = java.util.concurrent.atomic.AtomicInteger()
        val states = java.util.concurrent.CopyOnWriteArrayList<ModelInstallState>()

        override fun download(model: AiModelDescriptor): File {
            downloadCalls.incrementAndGet()
            return delegate.download(model)
        }

        override fun discard(model: AiModelDescriptor) = delegate.discard(model)

        fun nowEpochMillis(): Long {
            clockCalls.incrementAndGet()
            return 222L
        }

        fun assertUntouched() {
            assertTrue("Waiting or nested installer emitted progress", states.isEmpty())
            assertEquals(0, downloadCalls.get())
            assertEquals(0, clockCalls.get())
            assertEquals(0, delegate.discardCalls)
            assertFalse(delegate.partial.exists())
            assertFalse(delegate.metadata.exists())
        }
    }
}

