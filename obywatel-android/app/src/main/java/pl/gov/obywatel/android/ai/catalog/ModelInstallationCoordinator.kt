// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.logging.Logger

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
    fun install(
        modelId: String,
        version: String,
        onState: (ModelInstallState) -> Unit = {}
    ): InstalledModelRecord {
        catalog.assertCurrent()
        val model = catalog.find(modelId, version)
            ?: throw ModelManifestException("Model nie występuje w uwierzytelnionym katalogu.")
        require(registry.list().none { it.id == modelId && it.version == version }) {
            "Ta wersja modelu jest już zarejestrowana."
        }

        var state = ModelInstallState.AVAILABLE
        fun move(next: ModelInstallState) {
            state = ModelInstallStateMachine.transition(state, next)
            onState(state)
        }

        var downloadedFile: File? = null
        var downloadStarted = false
        var downloadCompleted = false
        var preservePartialDownload = false
        var installationCommitted = false
        var primaryFailure: Throwable? = null
        // Reporting and cleanup must not replace the authoritative install outcome.
        fun reportSecondaryFailure(failure: Exception) {
            val primary = primaryFailure
            if (primary != null) {
                if (primary !== failure) primary.addSuppressed(failure)
            } else {
                // Do not log paths, URLs or exception messages from external callbacks.
                try {
                    Logger.getLogger(ModelInstallationCoordinator::class.java.name)
                        .warning("Model installation committed; notification or cleanup failed.")
                } catch (_: Exception) {
                    // Logging is best effort and must not change the committed result.
                }
            }
        }
        try {
            move(ModelInstallState.QUEUED)
            val recovered = artifactStore.findManagedArtifact(model.id, model.version)
            val payload = recovered ?: run {
                move(ModelInstallState.DOWNLOADING)
                downloadStarted = true
                downloader.download(model).also {
                    downloadedFile = it
                    downloadCompleted = true
                }
            }
            move(ModelInstallState.VERIFYING)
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
            move(ModelInstallState.CHECKING_COMPATIBILITY)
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
                catalog.withCurrentProof { registry.upsert(record) }
                installationCommitted = true
            } catch (failure: Throwable) {
                // A failed recovery never deletes the pre-existing artifact.
                if (recovered == null) {
                    try {
                        artifactStore.remove(model.id, model.version, isActive = false)
                    } catch (cleanupFailure: Exception) {
                        failure.addSuppressed(cleanupFailure)
                    }
                }
                throw failure
            }
            try {
                move(ModelInstallState.INSTALLED)
            } catch (notificationFailure: Exception) {
                reportSecondaryFailure(notificationFailure)
            }
            return record
        } catch (failure: Throwable) {
            primaryFailure = failure
            // A transient I/O failure before download completion must keep the
            // .part file and validator metadata so the next attempt can resume.
            if (failure is IOException && downloadStarted && !downloadCompleted) {
                preservePartialDownload = true
            }
            if (state != ModelInstallState.FAILED &&
                ModelInstallStateMachine.canTransition(state, ModelInstallState.FAILED)) {
                try {
                    move(ModelInstallState.FAILED)
                } catch (notificationFailure: Exception) {
                    reportSecondaryFailure(notificationFailure)
                }
            }
            throw failure
        } finally {
            try {
                downloadedFile?.delete()
            } catch (cleanupFailure: Exception) {
                reportSecondaryFailure(cleanupFailure)
            }
            if ((downloadStarted || installationCommitted) && !preservePartialDownload) {
                try {
                    downloader.discard(model)
                } catch (cleanupFailure: Exception) {
                    reportSecondaryFailure(cleanupFailure)
                }
            }
        }
    }

    @Synchronized
    fun activate(modelId: String, version: String) {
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
        // Revalidate and commit activation under the same trust-store lock.
        catalog.withCurrentProof { registry.setActive(modelId, version) }
    }

    @Synchronized
    fun remove(modelId: String, version: String): Boolean = maintenance.remove(modelId, version)
}

