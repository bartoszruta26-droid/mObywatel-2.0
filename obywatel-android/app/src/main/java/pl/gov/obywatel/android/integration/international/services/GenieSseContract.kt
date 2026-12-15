// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import org.json.JSONObject

internal enum class GenieStreamStatus { COMPLETE, INCOMPLETE, INVALID, REMOTE_ERROR, TOO_LARGE }
internal data class GenieStreamPreview(
    val status: GenieStreamStatus,
    val text: String = "",
    val translationFailed: Boolean? = null,
    val sourceCount: Int? = null
)

/** Bounded offline decoding of complete captured SSE text from the documented GENIE BFF.
 * It does not open a stream, resolve sources, execute content or verify claims. */
internal object GenieSseContract {
    const val PATH = "/api/queries/stream"
    private const val MAX_INPUT = 200_000
    private const val MAX_TEXT = 32_000
    private const val MAX_FRAMES = 2000

    fun inspect(raw: String): GenieStreamPreview {
        if (raw.length > MAX_INPUT) return GenieStreamPreview(GenieStreamStatus.TOO_LARGE)
        val answer = StringBuilder()
        val data = mutableListOf<String>()
        var frameCount = 0
        var sources: Int? = null
        var completed = false
        var translationFailed: Boolean? = null
        return try {
            for (line in raw.lineSequence()) {
                if (line.isEmpty()) {
                    if (data.isEmpty()) continue
                    if (completed) return GenieStreamPreview(GenieStreamStatus.INVALID)
                    if (++frameCount > MAX_FRAMES) return GenieStreamPreview(GenieStreamStatus.TOO_LARGE)
                    val event = JSONObject(data.joinToString("\n"))
                    data.clear()
                    when (event.opt("type")) {
                        "chunk", "translation" -> {
                            val content = event.opt("content") as? String ?: error("Missing content")
                            if (event.opt("type") == "translation") answer.setLength(0)
                            if (content.length > MAX_TEXT - answer.length) return GenieStreamPreview(GenieStreamStatus.TOO_LARGE)
                            answer.append(content)
                        }
                        "metadata" -> {
                            val array = event.optJSONArray("source_documents")
                            if (array != null) sources = array.length()
                        }
                        "done" -> {
                            require((event.opt("queryId") as? String)?.isNotBlank() == true)
                            translationFailed = event.opt("translationFailed") as? Boolean
                            completed = true
                        }
                        "error" -> return GenieStreamPreview(GenieStreamStatus.REMOTE_ERROR)
                        else -> return GenieStreamPreview(GenieStreamStatus.INVALID)
                    }
                } else if (line.startsWith("data:")) {
                    data.add(line.substring(5).removePrefix(" "))
                } else if (line == "data") {
                    data.add("")
                }
            }
            if (!completed || data.isNotEmpty()) GenieStreamPreview(GenieStreamStatus.INCOMPLETE)
            else GenieStreamPreview(GenieStreamStatus.COMPLETE, answer.toString(), translationFailed, sources)
        } catch (_: Exception) {
            GenieStreamPreview(GenieStreamStatus.INVALID)
        }
    }
}
