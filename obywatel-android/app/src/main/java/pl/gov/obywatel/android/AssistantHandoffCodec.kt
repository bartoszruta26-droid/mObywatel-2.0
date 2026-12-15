// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import pl.gov.obywatel.android.ai.catalog.StrictJsonObjectDecoder
import java.util.UUID

/** User-mediated text exchange, never authenticated remote execution. */
internal data class AssistantHandoffRequest(val requestId: String, val command: String) {
    override fun toString() = "AssistantHandoffRequest(redacted)"

    fun json(): String = JSONObject().put("schemaVersion", 1)
        .put("kind", "assistant.request").put("requestId", requestId)
        .put("command", command).toString()
}

internal object AssistantHandoffCodec {
    private val idPattern = Regex("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")
    const val MAX_REPLY_BYTES = 16 * 1024
    private fun wellFormedUtf16(text: String): Boolean {
        var index = 0
        while (index < text.length) {
            val ch = text[index++]
            if (Character.isHighSurrogate(ch)) {
                if (index >= text.length || !Character.isLowSurrogate(text[index++])) return false
            } else if (Character.isLowSurrogate(ch)) return false
        }
        return true
    }

    fun request(command: String): AssistantHandoffRequest {
        require(command.isNotBlank() && command.length <= 2000 && wellFormedUtf16(command))
        return AssistantHandoffRequest(UUID.randomUUID().toString(), command)
    }

    fun reply(bytes: ByteArray, expectedId: String): String {
        require(idPattern.matches(expectedId))
        val root = StrictJsonObjectDecoder.decodeObject(bytes, MAX_REPLY_BYTES, "odpowiedź asystenta")
        require(root.keys().asSequence().toSet() == setOf("schemaVersion", "kind", "requestId", "answer"))
        require(root.get("schemaVersion") == 1 && root.get("kind") == "assistant.reply")
        require(root.get("requestId") == expectedId) { "Odpowiedź dotyczy innego polecenia." }
        val answer = root.get("answer") as? String ?: error("Odpowiedź musi być tekstem.")
        require(answer.isNotBlank() && answer.length <= 8000 && wellFormedUtf16(answer))
        return answer
    }
}
