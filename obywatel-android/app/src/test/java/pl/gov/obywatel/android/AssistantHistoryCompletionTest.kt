// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AssistantHistoryCompletionTest {
    @Test fun legacyMessagesRemainReadableWithoutInventingACompletionReason() {
        val old = JSONObject().put("user", false).put("text", "Earlier reply")
        val message = AssistantHistoryMessage.fromJson(old)
        assertFalse(message.endedByLimit)
        assertFalse(message.toJson().has("endedByLimit"))
        assertEquals("Earlier reply", message.text)
    }

    @Test fun lengthMarkerSurvivesJsonRoundTrip() {
        val message = AssistantHistoryMessage(false, "Partial reply", true)
        val restored = AssistantHistoryMessage.fromJson(JSONObject(message.toJson().toString()))
        assertEquals(message, restored)
        assertTrue(restored.endedByLimit)
    }

    @Test fun onlyExplicitBooleanTrueForAssistantMessageEnablesMarker() {
        for (value in listOf<Any>("true", 1, false, JSONObject.NULL)) {
            val item = JSONObject().put("user", false).put("text", "Reply").put("endedByLimit", value)
            assertFalse(AssistantHistoryMessage.fromJson(item).endedByLimit)
        }
        val user = JSONObject().put("user", true).put("text", "Question").put("endedByLimit", true)
        assertFalse(AssistantHistoryMessage.fromJson(user).endedByLimit)
    }

    @Test fun appendTurnAssociatesLimitWithOnlyTheCorrespondingReply() {
        val first = AssistantHistory().addChat("a", null, 1)
            .appendTurn("a", "Question", "Partial", 2, endedByLimit = true)
            .appendTurn("a", "Next question", "Normal reply", 3)
        val next = first.addChat("b", null, 4)
            .appendTurn("b", "Other question", "Other reply", 5)
        assertEquals(listOf(false, true, false, false), next.chats.single { it.id == "a" }.messages.map { it.endedByLimit })
        assertTrue(next.chats.single { it.id == "b" }.messages.none { it.endedByLimit })
        assertEquals("Partial", next.chats.single { it.id == "a" }.messages[1].text)
    }
}
