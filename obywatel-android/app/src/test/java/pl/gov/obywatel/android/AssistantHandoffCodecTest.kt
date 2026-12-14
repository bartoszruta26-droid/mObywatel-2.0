// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AssistantHandoffCodecTest {
    @Test fun matchingReplyIsTextOnly() {
        val request = AssistantHandoffCodec.request("Sprawdź status kompilacji")
        val response = JSONObject().put("schemaVersion", 1).put("kind", "assistant.reply")
            .put("requestId", request.requestId).put("answer", "Testy w toku.")
        assertEquals("Testy w toku.", AssistantHandoffCodec.reply(response.toString().toByteArray(), request.requestId))
        assertTrue(runCatching { AssistantHandoffCodec.reply(response.toString().toByteArray(), AssistantHandoffCodec.request("inny").requestId) }.isFailure)
        response.put("execute", true)
        assertTrue(runCatching { AssistantHandoffCodec.reply(response.toString().toByteArray(), request.requestId) }.isFailure)
    }
    @Test fun boundsAndDuplicateKeys() {
        assertTrue(runCatching { AssistantHandoffCodec.request(" ") }.isFailure)
        assertTrue(runCatching { AssistantHandoffCodec.request("x".repeat(2001)) }.isFailure)
        val id = AssistantHandoffCodec.request("test").requestId
        val duplicate = """{"schemaVersion":1,"kind":"assistant.reply","requestId":"$id","answer":"a","answer":"b"}"""
        assertTrue(runCatching { AssistantHandoffCodec.reply(duplicate.toByteArray(), id) }.isFailure)
    }

    @Test fun rejectsUnpairedSurrogatesAndAcceptsValidPairs() {
        val request = AssistantHandoffCodec.request("😀")
        assertFalse(request.toString().contains("😀"))
        assertThrows(IllegalArgumentException::class.java) {
            AssistantHandoffCodec.request("\uD800")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AssistantHandoffCodec.request("\uDC00")
        }
        val invalid = """{"schemaVersion":1,"kind":"assistant.reply","requestId":"REQUEST_ID","answer":"\uD800"}""".replace("REQUEST_ID", request.requestId)
        assertThrows(IllegalArgumentException::class.java) {
            AssistantHandoffCodec.reply(invalid.toByteArray(Charsets.UTF_8), request.requestId)
        }
        val valid = JSONObject().put("schemaVersion", 1).put("kind", "assistant.reply")
            .put("requestId", request.requestId).put("answer", "😀")
        assertEquals("😀", AssistantHandoffCodec.reply(valid.toString().toByteArray(), request.requestId))
    }
}
