// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AssistantIncomingCommandTest {
    private val id = "12345678-abcd-1234-abcd-123456789abc"
    private fun payload(action: String = "SHOW_MESSAGE"): JSONObject =
        JSONObject().put("schemaVersion", 1).put("kind", "assistant.android.command")
            .put("requestId", id).put("action", action).apply {
                if (action == "SHOW_MESSAGE") put("message", "Przykładowy komunikat")
            }
    private fun decode(root: JSONObject) =
        AssistantIncomingCommandCodec.decode(root.toString().toByteArray(Charsets.UTF_8))

    @Test fun acceptsOnlyTypedUiCommands() {
        val message = decode(payload())
        assertEquals(AssistantIncomingAction.SHOW_MESSAGE, message.action)
        assertEquals(id, message.requestId)
        assertEquals("Przykładowy komunikat", message.message)
        assertFalse(message.toString().contains("Przykładowy"))
        val open = decode(payload("OPEN_APP"))
        assertEquals(AssistantIncomingAction.OPEN_APP, open.action)
        assertNull(open.message)
    }

    @Test fun rejectsUnknownActionsAndExtraFields() {
        for (root in listOf(payload("EXECUTE"), payload("READ_DOCUMENTS"),
            payload().put("extra", "fixture"), payload("OPEN_APP").put("message", "fixture"),
            payload().put("schemaVersion", 2), payload().put("requestId", "bad"))) {
            assertThrows(Exception::class.java) { decode(root) }
        }
    }

    @Test fun rejectsInvalidTextAndDuplicateKeys() {
        for (message in listOf("", " ", "x".repeat(1001), "a\u0000b")) {
            assertThrows(Exception::class.java) { decode(payload().put("message", message)) }
        }
        val duplicate = payload().toString().dropLast(1) + ",\"action\":\"OPEN_APP\"}"
        assertThrows(Exception::class.java) {
            AssistantIncomingCommandCodec.decode(duplicate.toByteArray(Charsets.UTF_8))
        }
        assertThrows(Exception::class.java) {
            AssistantIncomingCommandCodec.decode(ByteArray(4097))
        }
    }

    @Test fun resultIsCorrelatedButNotAuthenticatedAndDoesNotEchoMessage() {
        val raw = AssistantIncomingCommandCodec.displayedResult(decode(payload()))
        val result = JSONObject(raw)
        assertEquals("assistant.android.result", result.getString("kind"))
        assertEquals(id, result.getString("requestId"))
        assertEquals("MESSAGE_DISPLAYED_LOCAL_UNVERIFIED", result.getString("status"))
        assertFalse(raw.contains("Przykładowy"))
        assertThrows(IllegalArgumentException::class.java) {
            AssistantIncomingCommandCodec.displayedResult(decode(payload("OPEN_APP")))
        }
    }
}
