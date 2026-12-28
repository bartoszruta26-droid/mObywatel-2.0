// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession

internal object QnnHtp {
    fun available(): Boolean = BuildConfig.QNN_INCLUDED &&
        OrtEnvironment.getAvailableProviders().any { it.name == "QNN" }

    fun register(options: OrtSession.SessionOptions) {
        options.addQnn(mapOf("backend_path" to "libQnnHtp.so",
            "htp_performance_mode" to "balanced"))
    }

    fun retryable(e: Exception) = e is OrtException || e is UnsupportedOperationException ||
        e is IllegalArgumentException
}
