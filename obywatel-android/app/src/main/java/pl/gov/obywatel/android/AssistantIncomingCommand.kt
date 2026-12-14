// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import pl.gov.obywatel.android.ai.catalog.StrictJsonObjectDecoder

/** User-mediated Android UI commands. A valid payload is not authenticated or authorized. */
internal enum class AssistantIncomingAction { SHOW_MESSAGE, OPEN_APP }

internal class AssistantIncomingCommand(
    val requestId: String,
    val action: AssistantIncomingAction,
    val message: String?
) {
    override fun toString() = "AssistantIncomingCommand(redacted)"
}

internal object AssistantIncomingCommandCodec {
    const val MAX_BYTES = 4096
    private val requestIdPattern = Regex("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")

    fun decode(bytes: ByteArray): AssistantIncomingCommand {
        val root = StrictJsonObjectDecoder.decodeObject(bytes, MAX_BYTES, "polecenie Android")
        require(root.get("schemaVersion") == 1 && root.get("kind") == "assistant.android.command")
        val id = root.get("requestId") as? String ?: error("Nieprawidłowy identyfikator.")
        require(requestIdPattern.matches(id))
        val action = when (root.get("action")) {
            "SHOW_MESSAGE" -> AssistantIncomingAction.SHOW_MESSAGE
            "OPEN_APP" -> AssistantIncomingAction.OPEN_APP
            else -> error("Nieobsługiwane polecenie.")
        }
        val fields = setOf("schemaVersion", "kind", "requestId", "action")
        require(root.keys().asSequence().toSet() ==
            if (action == AssistantIncomingAction.SHOW_MESSAGE) fields + "message" else fields)
        val message = if (action == AssistantIncomingAction.SHOW_MESSAGE) {
            (root.get("message") as? String ?: error("Nieprawidłowy komunikat.")).also {
                require(it.isNotBlank() && it.length <= 1000)
                require(it.none { char -> char.isISOControl() && char != '\n' && char != '\t' })
            }
        } else null
        return AssistantIncomingCommand(id, action, message)
    }

    /** Correlation only. The receiver must not treat a user-shared result as an authenticated receipt. */
    fun displayedResult(command: AssistantIncomingCommand): String {
        require(command.action == AssistantIncomingAction.SHOW_MESSAGE)
        return JSONObject().put("schemaVersion", 1)
            .put("kind", "assistant.android.result")
            .put("requestId", command.requestId)
            .put("action", command.action.name)
            .put("status", "MESSAGE_DISPLAYED_LOCAL_UNVERIFIED").toString()
    }
}
