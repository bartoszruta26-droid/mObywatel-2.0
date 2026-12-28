// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import java.io.File

internal object QnnHtp {
    val backends = linkedMapOf("GPU" to "libQnnGpu.so", "DSP" to "libQnnDsp.so", "QNN" to "libQnnHtp.so")
    val labels = mapOf("GPU" to "QNN GPU", "DSP" to "QNN DSP V66", "QNN" to "QNN HTP")
    fun available(): Boolean = BuildConfig.QNN_INCLUDED &&
        OrtEnvironment.getAvailableProviders().any { it.name == "QNN" }

    fun register(options: OrtSession.SessionOptions, backend: String) {
        val settings = mutableMapOf("backend_path" to backends.getValue(backend))
        if (backend == "QNN") settings["htp_performance_mode"] = "balanced"
        options.addQnn(settings)
    }

    fun retryable(e: Exception) = e is OrtException || e is UnsupportedOperationException ||
        e is IllegalArgumentException || e is java.io.IOException
}

// Profile only the first evaluation. Never infer acceleration from registration alone.
internal class QnnProbe(cache: File) : java.io.Closeable {
    private val dir = File(cache, "qnn-" + java.util.UUID.randomUUID())
    fun start(options: OrtSession.SessionOptions) {
        require(dir.mkdir())
        options.enableProfiling(File(dir, "run").path)
    }
    fun verify(session: OrtSession) {
        val file = File(session.endProfiling())
        require(file.canonicalFile.parentFile == dir.canonicalFile && file.isFile)
        require(file.useLines { lines -> lines.any { BackendRace.qnnEvent(it) } }) {
            "Brak operatorów QNN w profilu"
        }
    }
    override fun close() { dir.deleteRecursively() }
}
