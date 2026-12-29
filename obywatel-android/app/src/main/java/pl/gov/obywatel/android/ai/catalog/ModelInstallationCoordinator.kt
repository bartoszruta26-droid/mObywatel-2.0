// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import java.io.File
import pl.gov.obywatel.android.ai.assistant.data.LlamaCppProvider
import pl.gov.obywatel.android.ai.assistant.data.LlamaGenerationCheck
import pl.gov.obywatel.android.ai.assistant.data.LlamaGenerationCheckResult
import pl.gov.obywatel.android.ai.assistant.data.LlamaModelSource
import pl.gov.obywatel.android.ai.assistant.data.LlamaLocalReply
import pl.gov.obywatel.android.ai.assistant.data.LocalReplyMetrics
import pl.gov.obywatel.android.ai.assistant.data.LocalInferenceResources
import pl.gov.obywatel.android.ai.assistant.data.LocalInferenceAdmission
import pl.gov.obywatel.android.ai.assistant.data.LocalReplyProfile
import pl.gov.obywatel.android.ai.assistant.data.VerifiedLlamaModelSource
import pl.gov.obywatel.android.ai.assistant.data.LlamaModelUnavailableException
import pl.gov.obywatel.android.ai.assistant.data.LlamaDeviceIncompatibleException
import pl.gov.obywatel.android.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import pl.gov.obywatel.android.ai.assistant.domain.LlmModelId
import pl.gov.obywatel.android.ai.assistant.domain.LlmMessage
import java.io.FileInputStream
import java.io.IOException
import java.util.concurrent.CancellationException
import java.util.logging.Logger
import pl.gov.obywatel.android.DiagnosticComponent
import pl.gov.obywatel.android.DiagnosticProtocol
import pl.gov.obywatel.android.DiagnosticStage
import pl.gov.obywatel.android.observeCommunication

/** Snapshot of verified local artifact state, not proof of successful inference. */
internal enum class ActiveModelPreflight { VERIFIED_ARTIFACT, NO_ACTIVE_MODEL, MODEL_UNAVAILABLE, DEVICE_INCOMPATIBLE, BUSY, FAILED }

enum class ModelInstallDiagnosticPhase { STATE_OBSERVER, DOWNLOAD_CLEANUP }

/** Ancillary failure; it does not undo an already committed installation. */
data class ModelInstallDiagnostic(
    val phase: ModelInstallDiagnosticPhase,
    val failure: Exception,
    val state: ModelInstallState? = null
)

data class ModelInstallationReport(
    val record: InstalledModelRecord,
    val diagnostics: List<ModelInstallDiagnostic>
)

private fun Throwable.keepInstallationSecondary(secondary: Throwable) {
    // A callback/downloader may throw the same exception instance again.
    if (secondary !== this && suppressed.none { it === secondary }) addSuppressed(secondary)
}

private fun Throwable.installationFailurePriority(): Int = when {
    this !is Exception -> 2
    this is CancellationException || this is InterruptedException -> 1
    else -> 0
}

private fun Throwable.isInstallationControlFailure(): Boolean = installationFailurePriority() > 0

private fun Throwable.withInstallationSecondary(secondary: Throwable): Throwable =
    if (secondary.installationFailurePriority() > installationFailurePriority()) {
        secondary.apply { keepInstallationSecondary(this@withInstallationSecondary) }
    } else {
        apply { keepInstallationSecondary(secondary) }
    }

/**
 * Orchestrates installation from an already authenticated catalog entry.
 *
 * Call from a background worker/IO dispatcher. The coordinator does not own
 * signing keys: the supplied catalog must have been built from a verified,
 * signed manifest by the application trust layer.
 */
class ModelInstallationCoordinator(
    private val catalog: VerifiedAiModelCatalog,
    private val downloader: ModelArtifactDownloader,
    private val artifactStore: FileModelArtifactStore,
    private val registry: FileInstalledModelRegistry,
    private val deviceProfile: () -> DeviceModelProfile,
    private val nowEpochMillis: () -> Long = System::currentTimeMillis
) {
    private val maintenance = FileInstalledModelMaintenance(registry, artifactStore)

    @Synchronized
    internal fun backupFile(model: AiModelDescriptor): File {
        catalog.assertCurrent()
        require(model.task == AiModelTask.LLM && catalog.find(model.id, model.version) == model)
        val record = registry.list().single { it.id == model.id && it.version == model.version }
        return artifactStore.requireInstalledArtifact(model.id, model.version, record.artifactPath)
    }

    @Synchronized
    internal fun restoreFile(model: AiModelDescriptor, input: java.io.InputStream) {
        catalog.assertCurrent()
        require(model.task == AiModelTask.LLM && catalog.find(model.id, model.version) == model)
        check(registry.list().none { it.id == model.id && it.version == model.version })
        val recovered = artifactStore.findManagedArtifact(model.id, model.version)
        if (recovered == null) {
            val checkResult = ModelCompatibilityChecker.check(model, deviceProfile())
            check(checkResult.compatible) { checkResult.reasons.joinToString(" ") }
            // The store verifies byte count and SHA-256 before publishing model.bin.
            artifactStore.install(model, input)
        }
        // Reuse normal verification, compatibility and registration. Never download here.
        installInternal(model.id, model.version, {}, true)
    }

    fun install(
        modelId: String,
        version: String,
        onState: (ModelInstallState) -> Unit = {}
    ): InstalledModelRecord {
        val report = installWithDiagnostics(modelId, version, onState)
        if (report.diagnostics.isNotEmpty()) {
            try {
                // Legacy callers receive one warning without callback or model data.
                Logger.getLogger(ModelInstallationCoordinator::class.java.name)
                    .warning("Model installation committed; notification or cleanup failed.")
            } catch (failure: Exception) {
                if (failure is InterruptedException) Thread.currentThread().interrupt()
                if (failure.isInstallationControlFailure()) throw failure
                // Ordinary logging failures cannot change the committed result.
            }
        }
        return report.record
    }

    /**
     * State observers only report progress. Their ordinary exceptions, and
     * best-effort download cleanup failures, cannot turn a committed record
     * into a failed installation. Successful callers can inspect them here;
     * failed callers receive the original failure with ordinary secondary
     * failures suppressed. Cancellation/interruption takes precedence over
     * ordinary failures; fatal errors take precedence over either. Earlier
     * failures remain available as suppressed exceptions.
     */
    @Synchronized
    fun installWithDiagnostics(
        modelId: String,
        version: String,
        onState: (ModelInstallState) -> Unit = {}
    ): ModelInstallationReport = installInternal(modelId, version, onState, false)

    private fun installInternal(modelId: String, version: String, onState: (ModelInstallState) -> Unit,
                                localOnly: Boolean): ModelInstallationReport {
        val model = observeCommunication(DiagnosticComponent.AI, DiagnosticProtocol.LOCAL, DiagnosticStage.AI_CATALOG_CHECK) {
            catalog.assertCurrent()
            val entry = catalog.find(modelId, version)
                ?: throw ModelManifestException("Model nie występuje w uwierzytelnionym katalogu.")
            require(registry.list().none { it.id == modelId && it.version == version }) {
                "Ta wersja modelu jest już zarejestrowana."
            }
            entry
        }

        val diagnostics = mutableListOf<ModelInstallDiagnostic>()
        var state = ModelInstallState.AVAILABLE
        fun move(next: ModelInstallState) {
            state = ModelInstallStateMachine.transition(state, next)
            try {
                onState(state)
            } catch (failure: Exception) {
                if (failure.isInstallationControlFailure()) throw failure
                diagnostics += ModelInstallDiagnostic(
                    ModelInstallDiagnosticPhase.STATE_OBSERVER, failure, state
                )
            }
        }

        var downloadedFile: File? = null
        var downloadStarted = false
        var downloadCompleted = false
        var preservePartialDownload = false
        var installationCommitted = false
        var installedRecord: InstalledModelRecord? = null
        var primaryFailure: Throwable? = null
        fun cleanup(action: () -> Unit) {
            try {
                action()
            } catch (failure: Throwable) {
                if (failure is InterruptedException) Thread.currentThread().interrupt()
                val primary = primaryFailure
                when {
                    primary != null -> primaryFailure = primary.withInstallationSecondary(failure)
                    failure.isInstallationControlFailure() -> primaryFailure = failure
                    else -> diagnostics += ModelInstallDiagnostic(
                        ModelInstallDiagnosticPhase.DOWNLOAD_CLEANUP, failure as Exception
                    )
                }
            }
        }
        try {
            move(ModelInstallState.QUEUED)
            val recovered = artifactStore.findManagedArtifact(model.id, model.version)
            val payload = recovered ?: run {
                check(!localOnly) { "Brak lokalnego pliku modelu" }
                move(ModelInstallState.DOWNLOADING)
                downloadStarted = true
                observeCommunication(DiagnosticComponent.AI, DiagnosticProtocol.LOCAL, DiagnosticStage.AI_MODEL_DOWNLOAD) {
                    downloader.download(model)
                }.also {
                    downloadedFile = it
                    downloadCompleted = true
                }
            }
            move(ModelInstallState.VERIFYING)
            observeCommunication(DiagnosticComponent.AI, DiagnosticProtocol.LOCAL, DiagnosticStage.AI_MODEL_VERIFY) {
            FileInputStream(payload).use { input ->
                val verification = ModelIntegrityVerifier.verify(
                    input,
                    expectedSizeBytes = model.artifactSizeBytes,
                    expectedSha256 = model.sha256
                )
                if (!verification.matchesExpectedDigest) {
                    throw ModelManifestException("Suma SHA-256 pobranego modelu jest niezgodna.")
                }
            }
            }
            move(ModelInstallState.CHECKING_COMPATIBILITY)
            observeCommunication(DiagnosticComponent.AI, DiagnosticProtocol.LOCAL, DiagnosticStage.AI_MODEL_COMPATIBILITY) {
            val profile = deviceProfile()
            val compatibility = if (recovered != null) {
                ModelCompatibilityChecker.checkForActivation(model, profile)
            } else {
                ModelCompatibilityChecker.check(model, profile)
            }
            if (!compatibility.compatible) {
                throw ModelManifestException(
                    "Urządzenie nie spełnia wymagań modelu: ${compatibility.reasons.joinToString(" ")}"
                )
            }
            }
            // Recheck after the network transfer and immediately before writing the artifact.
            catalog.assertCurrent()
            val installedFile = recovered ?: FileInputStream(payload).use { input ->
                artifactStore.install(model, input)
            }
            val record = InstalledModelRecord(
                id = model.id,
                version = model.version,
                artifactPath = installedFile.absolutePath,
                sha256 = model.sha256,
                installedAtEpochMillis = nowEpochMillis(),
                task = model.task
            )
            try {
                // The trust-store lock prevents a key revocation/rotation from racing
                // the short local commit that makes the artifact visible as installed.
                observeCommunication(DiagnosticComponent.AI, DiagnosticProtocol.LOCAL, DiagnosticStage.AI_MODEL_COMMIT) {
                    catalog.withCurrentProof { registry.upsert(record) }
                }
                installationCommitted = true
                installedRecord = record
            } catch (failure: Throwable) {
                var commitFailure = failure
                // A failed recovery never deletes the pre-existing artifact.
                if (recovered == null) {
                    try {
                        artifactStore.remove(model.id, model.version, isActive = false)
                    } catch (cleanupFailure: Throwable) {
                        if (cleanupFailure is InterruptedException) Thread.currentThread().interrupt()
                        commitFailure = commitFailure.withInstallationSecondary(cleanupFailure)
                    }
                }
                throw commitFailure
            }
            move(ModelInstallState.INSTALLED)
        } catch (failure: Throwable) {
            primaryFailure = failure
            if (failure is InterruptedException) Thread.currentThread().interrupt()
            // A transient I/O failure before download completion must keep the
            // .part file and validator metadata so the next attempt can resume.
            if (failure is IOException && downloadStarted && !downloadCompleted) {
                preservePartialDownload = true
            }
            if (!installationCommitted && state != ModelInstallState.FAILED &&
                ModelInstallStateMachine.canTransition(state, ModelInstallState.FAILED)) {
                try {
                    move(ModelInstallState.FAILED)
                } catch (notificationFailure: Throwable) {
                    if (notificationFailure is InterruptedException) Thread.currentThread().interrupt()
                    primaryFailure = failure.withInstallationSecondary(notificationFailure)
                }
            }
        } finally {
            // Attempt both independent cleanup operations even if one fails.
            // No finally exception may replace the original install failure.
            downloadedFile?.let { file ->
                cleanup {
                    if (!file.delete() && file.exists()) {
                        throw IOException("Nie można usunąć pliku roboczego modelu.")
                    }
                }
            }
            if ((downloadStarted || installationCommitted) && !preservePartialDownload) {
                cleanup { downloader.discard(model) }
            }
        }
        primaryFailure?.let { failure ->
            diagnostics.forEach { failure.keepInstallationSecondary(it.failure) }
            throw failure
        }
        return ModelInstallationReport(checkNotNull(installedRecord), diagnostics.toList())
    }

    /** Read-only revalidation of an installed artifact. This does not load a model,
     * establish runtime readiness, or alter the selected version. Run on IO. */
    @Synchronized
    fun verifyInstalledForActivation(modelId: String, version: String) {
        validateInstalledForActivation(modelId, version)
        catalog.withCurrentProof { Unit }
    }

    @Synchronized
    fun activate(modelId: String, version: String) {
        validateInstalledForActivation(modelId, version)
        // Revalidate and commit activation under the same trust-store lock.
        catalog.withCurrentProof { registry.setActive(modelId, version) }
    }

    private fun validateInstalledForActivation(modelId: String, version: String) {
        catalog.assertCurrent()
        val record = registry.list().singleOrNull { it.id == modelId && it.version == version }
            ?: throw IllegalArgumentException("Model nie jest zainstalowany.")
        val descriptor = catalog.find(modelId, version)
            ?: throw ModelManifestException("Model nie występuje już w uwierzytelnionym katalogu.")
        // The registry is local metadata, not an authority for a model's task.
        // Never activate a legacy or misclassified record under another task.
        if (record.task != descriptor.task) {
            throw ModelManifestException("Zadanie modelu w rejestrze nie odpowiada uwierzytelnionemu katalogowi; wymagana jest ponowna instalacja.")
        }
        require(descriptor.sha256.equals(record.sha256, ignoreCase = true)) {
            "Suma kontrolna rekordu instalacji nie odpowiada uwierzytelnionemu katalogowi."
        }
        val artifact = artifactStore.requireInstalledArtifact(modelId, version, record.artifactPath)
        val verification = FileInputStream(artifact).use { input ->
            ModelIntegrityVerifier.verify(
                input,
                expectedSizeBytes = descriptor.artifactSizeBytes,
                expectedSha256 = descriptor.sha256
            )
        }
        if (!verification.matchesExpectedDigest) {
            throw ModelManifestException("Plik modelu zmienił się po instalacji; aktywacja została odrzucona.")
        }
        val compatibility = ModelCompatibilityChecker.checkForActivation(descriptor, deviceProfile())
        if (!compatibility.compatible) {
            throw ModelManifestException(
                "Urządzenie nie spełnia aktualnych wymagań modelu: ${compatibility.reasons.joinToString(" ")}"
            )
        }
    }

    /** Explicit preflight: verify exact active artifact without starting JNI. */
    internal suspend fun preflightActiveModel(diagnosticLog: DiagnosticBuffer = AppDiagnostics.log): ActiveModelPreflight = LocalInferenceAdmission.shared.runOrBusy(
        onBusy = { ActiveModelPreflight.BUSY }
    ) {
        val operation = DiagnosticOperationIds.next()
        val startedAt = System.nanoTime()
        fun record(level: DiagnosticLevel, outcome: DiagnosticOutcome, error: DiagnosticError? = null) {
            diagnosticLog.record(level, DiagnosticComponent.AI, DiagnosticProtocol.LOCAL,
                DiagnosticStage.AI_MODEL_VERIFY, outcome, error = error, operationId = operation,
                elapsedMillis = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(0))
        }
        record(DiagnosticLevel.VERBOSE, DiagnosticOutcome.START)
        val result = try {
            withContext(Dispatchers.IO) {
                catalog.assertCurrent()
                val record = registry.list().singleOrNull { it.task == AiModelTask.LLM && it.active }
                    ?: return@withContext ActiveModelPreflight.NO_ACTIVE_MODEL
                val source = VerifiedLlamaModelSource(catalog, registry, artifactStore, deviceProfile)
                source.resolveVersion(LlmModelId(record.id), record.version).assertCurrent()
                ActiveModelPreflight.VERIFIED_ARTIFACT
            }
        } catch (cancelled: CancellationException) {
            record(DiagnosticLevel.DEBUG, DiagnosticOutcome.CANCELLED)
            throw cancelled
        } catch (_: LlamaDeviceIncompatibleException) {
            ActiveModelPreflight.DEVICE_INCOMPATIBLE
        } catch (_: LlamaModelUnavailableException) {
            ActiveModelPreflight.MODEL_UNAVAILABLE
        } catch (_: ModelManifestException) {
            ActiveModelPreflight.MODEL_UNAVAILABLE
        } catch (_: Exception) {
            ActiveModelPreflight.FAILED
        }
        try {
            currentCoroutineContext().ensureActive()
        } catch (cancelled: CancellationException) {
            record(DiagnosticLevel.DEBUG, DiagnosticOutcome.CANCELLED)
            throw cancelled
        }
        when (result) {
            ActiveModelPreflight.VERIFIED_ARTIFACT -> record(DiagnosticLevel.DEBUG, DiagnosticOutcome.OK)
            ActiveModelPreflight.FAILED -> record(DiagnosticLevel.ERROR, DiagnosticOutcome.ERROR, DiagnosticError.OTHER)
            else -> record(DiagnosticLevel.ERROR, DiagnosticOutcome.ERROR, DiagnosticError.SERVICE_UNAVAILABLE)
        }
        result
    }

    /** Local diagnostic, limited to a verified active model and a fixed synthetic prompt.
     * The resolver revalidates the precise version on the inference worker. */
    internal suspend fun checkLocalGeneration(modelId: String, version: String): LlamaGenerationCheckResult = LocalInferenceAdmission.shared.runOrBusy(
        onBusy = { LlamaGenerationCheckResult.BUSY }
    ) {
        val id = LlmModelId(modelId)
        val source = VerifiedLlamaModelSource(catalog, registry, artifactStore, deviceProfile)
        val provider = LlamaCppProvider(
            models = LlamaModelSource { requested ->
                require(requested == id)
                source.resolveVersion(requested, version)
            },
            contextTokens = 512,
            threads = 2
        )
        LlamaGenerationCheck.check(provider, id)
    }

    /** User-initiated bounded local reply with a currently selected verified model.
     * Selection is read locally; the worker rechecks the exact artifact and version. */
    internal suspend fun generateLocalReply(question: String, history: List<LlmMessage> = emptyList(),
        onPreview: (String) -> Unit = {},
        onMetrics: (LocalReplyMetrics) -> Unit = {},
        preferredThreads: Int = LocalInferenceResources.DEFAULT_THREADS,
        profile: LocalReplyProfile = LocalReplyProfile.STANDARD): String? = LocalInferenceAdmission.shared.runOrBusy(
        onBusy = { null }
    ) {
        val record = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            catalog.assertCurrent()
            registry.list().singleOrNull { it.task == AiModelTask.LLM && it.active }
        } ?: return@runOrBusy null
        val id = LlmModelId(record.id)
        val source = VerifiedLlamaModelSource(catalog, registry, artifactStore, deviceProfile)
        val provider = LlamaCppProvider(
            models = LlamaModelSource { requested ->
                require(requested == id)
                source.resolveVersion(requested, record.version)
            },
            contextTokens = profile.contextTokens,
            threads = LocalInferenceResources.threads(preferredThreads)
        )
        LlamaLocalReply.generate(provider, id, question, history, onPreview = onPreview, onMetrics = onMetrics, profile = profile)
    }

    @Synchronized
    fun remove(modelId: String, version: String): Boolean = maintenance.remove(modelId, version)
}

