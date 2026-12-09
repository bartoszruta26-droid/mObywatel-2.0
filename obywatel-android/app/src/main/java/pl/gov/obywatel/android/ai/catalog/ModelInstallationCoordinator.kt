// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import java.io.File
import java.io.FileInputStream
import java.io.IOException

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
        var downloadCompleted = false
        var preservePartialDownload = false
        move(ModelInstallState.QUEUED)
        try {
            move(ModelInstallState.DOWNLOADING)
            downloadedFile = downloader.download(model)
            downloadCompleted = true
            move(ModelInstallState.VERIFYING)
            FileInputStream(downloadedFile).use { input ->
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
            val compatibility = ModelCompatibilityChecker.check(model, deviceProfile())
            if (!compatibility.compatible) {
                throw ModelManifestException(
                    "Urządzenie nie spełnia wymagań modelu: ${compatibility.reasons.joinToString(" ")}"
                )
            }
            // Recheck after the network transfer and immediately before writing the artifact.
            catalog.assertCurrent()
            val installedFile = FileInputStream(downloadedFile).use { input ->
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
            } catch (failure: Throwable) {
                artifactStore.remove(model.id, model.version, isActive = false)
                throw failure
            }
            move(ModelInstallState.INSTALLED)
            return record
        } catch (failure: Throwable) {
            // A transient I/O failure before download completion must keep the
            // .part file and validator metadata so the next attempt can resume.
            if (failure is IOException && !downloadCompleted) {
                preservePartialDownload = true
            }
            if (state != ModelInstallState.FAILED &&
                ModelInstallStateMachine.canTransition(state, ModelInstallState.FAILED)) {
                move(ModelInstallState.FAILED)
            }
            throw failure
        } finally {
            downloadedFile?.delete()
            if (!preservePartialDownload) downloader.discard(model)
        }
    }

    @Synchronized
    fun activate(modelId: String, version: String) {
        catalog.assertCurrent()
        val record = registry.list().singleOrNull { it.id == modelId && it.version == version }
            ?: throw IllegalArgumentException("Model nie jest zainstalowany.")
        val artifact = File(record.artifactPath)
        require(artifact.isFile && artifact.length() > 0L) {
            "Plik zainstalowanego modelu jest niedostępny."
        }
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
        val compatibility = ModelCompatibilityChecker.check(descriptor, deviceProfile())
        if (!compatibility.compatible) {
            throw ModelManifestException(
                "Urządzenie nie spełnia aktualnych wymagań modelu: ${compatibility.reasons.joinToString(" ")}"
            )
        }
        // Revalidate and commit activation under the same trust-store lock.
        catalog.withCurrentProof { registry.setActive(modelId, version) }
    }

    @Synchronized
    fun remove(modelId: String, version: String): Boolean {
        val record = registry.list().singleOrNull { it.id == modelId && it.version == version }
            ?: return false
        require(!record.active) { "Najpierw dezaktywuj model." }
        val removed = artifactStore.remove(modelId, version, isActive = false)
        if (removed) registry.remove(modelId, version)
        return removed
    }
}
