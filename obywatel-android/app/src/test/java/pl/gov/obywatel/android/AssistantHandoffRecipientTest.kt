// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AssistantHandoffRecipientTest {
    @Test fun dotIsDistinctAndDoesNotClaimDirectConnection() {
        val dot = AssistantHandoffRecipient.fromLabel("Julia (Dot)")
        assertEquals(AssistantHandoffRecipient.DOT, dot)
        assertFalse(dot.preferChatGptShare)
        assertTrue(dot.selectionHint.contains("nie wybiera Dot"))
    }

    @Test fun unknownDestinationRemainsUnspecified() {
        assertEquals(AssistantHandoffRecipient.UNSPECIFIED, AssistantHandoffRecipient.fromLabel(null))
        assertEquals(AssistantHandoffRecipient.UNSPECIFIED, AssistantHandoffRecipient.fromLabel("unknown"))
        assertTrue(AssistantHandoffRecipient.CHATGPT.preferChatGptShare)
        assertTrue(AssistantHandoffRecipient.AUTOPILOT.preferChatGptShare)
    }

    @Test fun allRecipientsKeepTheSameVersionOneWireContract() {
        val request = AssistantHandoffCodec.request("Syntetyczne polecenie")
        for (recipient in AssistantHandoffRecipient.entries) {
            val text = recipient.handoffText(request)
            assertTrue(text.startsWith("Wybrany odbiorca: " + recipient.label + "."))
            val body = JSONObject(text.substringAfter('\n'))
            assertEquals(1, body.getInt("schemaVersion"))
            assertEquals("assistant.request", body.getString("kind"))
            assertEquals(request.requestId, body.getString("requestId"))
            assertEquals(request.command, body.getString("command"))
            assertEquals(setOf("schemaVersion", "kind", "requestId", "command"),
                body.keys().asSequence().toSet())
        }
    }
}
