// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import java.io.File
import java.io.FilterInputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import pl.gov.obywatel.android.ai.assistant.domain.LlmModelId
import pl.gov.obywatel.android.ai.catalog.AiModelTask
import pl.gov.obywatel.android.ai.catalog.DeviceModelProfile
import pl.gov.obywatel.android.ai.catalog.FileInstalledModelRegistry
import pl.gov.obywatel.android.ai.catalog.FileModelArtifactStore
import pl.gov.obywatel.android.ai.catalog.ModelCompatibilityChecker
import pl.gov.obywatel.android.ai.catalog.ModelIntegrityVerifier
import pl.gov.obywatel.android.ai.catalog.VerifiedAiModelCatalog

internal fun interface LlamaModelSource {
    /** Called on the inference worker, never on the main thread. */
    suspend fun resolve(modelId: LlmModelId): LlamaModelFile
}

internal class LlamaModelFile(val file: File, val assertCurrent: () -> Unit) {
    override fun toString(): String = "LlamaModelFile"
}

/** Registry metadata alone is never permission to load executable model data. */
internal class VerifiedLlamaModelSource(
    private val catalog: VerifiedAiModelCatalog,
    private val registry: FileInstalledModelRegistry,
    private val artifacts: FileModelArtifactStore,
    private val deviceProfile: () -> DeviceModelProfile
) : LlamaModelSource {
    override suspend fun resolve(modelId: LlmModelId): LlamaModelFile =
        resolveVersion(modelId, null)

    suspend fun resolveVersion(modelId: LlmModelId, expectedVersion: String?): LlamaModelFile {
        val coroutine = currentCoroutineContext()
        coroutine.ensureActive()
        catalog.assertCurrent()
        val record = registry.list().singleOrNull {
            it.id == modelId.value && it.task == AiModelTask.LLM && it.active
        } ?: throw LlamaModelUnavailableException()
        if (expectedVersion != null && record.version != expectedVersion) {
            throw LlamaModelUnavailableException()
        }
        val descriptor = catalog.find(record.id, record.version)
            ?: throw LlamaModelUnavailableException()
        if (descriptor.task != AiModelTask.LLM || descriptor.runtimeId != RUNTIME_ID ||
            !descriptor.artifactFormat.equals("GGUF", ignoreCase = true) ||
            !descriptor.sha256.equals(record.sha256, ignoreCase = true)
        ) throw LlamaModelUnavailableException()
        if (!ModelCompatibilityChecker.checkForActivation(descriptor, deviceProfile()).compatible) {
            throw LlamaDeviceIncompatibleException()
        }
        val file = artifacts.requireInstalledArtifact(record.id, record.version, record.artifactPath)
        val verified = object : FilterInputStream(file.inputStream()) {
            override fun read(): Int { coroutine.ensureActive(); return super.read() }
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                coroutine.ensureActive()
                return super.read(buffer, offset, length)
            }
        }.use {
            ModelIntegrityVerifier.verify(it, descriptor.artifactSizeBytes, descriptor.sha256)
        }
        if (!verified.matchesExpectedDigest) throw LlamaModelUnavailableException()
        val checkCurrent = {
            catalog.assertCurrent()
            if (registry.list().none { it == record }) throw LlamaModelUnavailableException()
            artifacts.requireInstalledArtifact(record.id, record.version, record.artifactPath)
            Unit
        }
        checkCurrent()
        // Hash verification may take appreciable time for a large artifact.
        // Refresh compatibility before native allocation; do not enforce the
        // pre-load free-memory threshold again after the model is loaded.
        coroutine.ensureActive()
        if (!ModelCompatibilityChecker.checkForActivation(descriptor, deviceProfile()).compatible) {
            throw LlamaDeviceIncompatibleException()
        }
        checkCurrent()
        return LlamaModelFile(file, checkCurrent)
    }

    companion object {
        const val RUNTIME_ID = "llama.cpp"
    }
}

internal class LlamaModelUnavailableException : RuntimeException()
internal class LlamaDeviceIncompatibleException : RuntimeException()
