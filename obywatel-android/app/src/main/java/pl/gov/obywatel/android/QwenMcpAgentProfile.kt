// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** A local assistant preference and a future integration boundary, not a loaded model. */
internal object QwenMcpAgentProfile {
    const val DEFAULT_FAMILY = "Qwen2.5-Coder-0.5B-Instruct-GGUF"
    const val DEFAULT_FILE = "qwen2.5-coder-0.5b-instruct-q4_k_m.gguf"
    const val DEFAULT_MODEL_ID = "$DEFAULT_FAMILY/$DEFAULT_FILE"
    // Publisher's immutable discovery revision; not an installation trust anchor.
    const val DEFAULT_SOURCE_REVISION = "bf1da6ca8f02b444067db175f02a14e74f49c5c0"
    const val STATUS = "SKELETON_ONLY"

    fun preferredModel(stored: String?, availableIds: Collection<String>): String? {
        return stored?.takeIf { it in availableIds }
            ?: DEFAULT_MODEL_ID.takeIf { it in availableIds }
    }

    /** These are deterministic metadata functions, not general agent permissions. */
    val metadataTools: List<String> get() = listOf("get_app_version", "get_capabilities")
    val inferenceAvailable: Boolean get() = false
    val autonomousExecutionAvailable: Boolean get() = false
}
