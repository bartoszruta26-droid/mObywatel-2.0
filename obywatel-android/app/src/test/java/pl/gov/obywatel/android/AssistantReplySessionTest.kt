// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AssistantReplySessionTest {
    private val first = "12345678-abcd-1234-abcd-123456789abc"
    private val second = "12345678-abcd-1234-abcd-123456789abd"

    private fun reply(id: String) = JSONObject().put("schemaVersion", 1)
        .put("kind", "assistant.reply").put("requestId", id)
        .put("answer", "Syntetyczna odpowiedź").toString().toByteArray(Charsets.UTF_8)

    @Test fun noImportWithoutActiveRequest() {
        val session = AssistantReplySession()
        assertNull(session.preview(reply(first)))
        assertFalse(session.accept(reply(first), first))
    }

    @Test fun previewIsNotAcceptanceAndImportIsOneShot() {
        val session = AssistantReplySession()
        assertTrue(session.begin(first))
        assertFalse(session.begin(second))
        assertEquals("Syntetyczna odpowiedź", session.preview(reply(first))?.answer)
        assertNull(session.state.value?.answer)
        assertTrue(session.accept(reply(first), first))
        assertEquals("Syntetyczna odpowiedź", session.state.value?.answer)
        assertFalse(session.accept(reply(first), first))
        assertNull(session.preview(reply(first)))
        assertFalse(session.state.value.toString().contains("Syntetyczna odpowiedź"))
    }

    @Test fun stalePreviewCannotBeAcceptedInNewSession() {
        val session = AssistantReplySession()
        assertTrue(session.begin(first))
        val preview = requireNotNull(session.preview(reply(first)))
        session.end(first)
        assertTrue(session.begin(second))
        assertFalse(session.accept(reply(first), preview.requestId))
        assertFalse(session.accept(reply(second), first))
        session.end(first)
        assertEquals(second, session.state.value?.requestId)
        assertTrue(session.accept(reply(second), second))
    }

    @Test fun malformedAndOversizedRepliesLeavePendingStateUnchanged() {
        val session = AssistantReplySession()
        assertTrue(session.begin(first))
        for (raw in listOf(reply(second), "not json".toByteArray(), ByteArray(16385))) {
            assertFalse(session.accept(raw, first))
            assertNull(session.state.value?.answer)
        }
        session.end(first)
        assertNull(session.state.value)
    }
}
