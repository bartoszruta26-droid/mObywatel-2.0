// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.services

import org.junit.Assert.*
import org.junit.Test

class GenieSseContractTest {
    private fun frame(json: String) = "data: $json\n\n"
    private val done = frame("""{"type":"done","queryId":"synthetic","translationFailed":false}""")
    private val chunk = frame("""{"type":"chunk","content":"Test "}""")
    @Test fun chunksConcatenate() { val r = GenieSseContract.inspect(chunk + chunk + done); assertEquals(GenieStreamStatus.COMPLETE, r.status); assertEquals("Test Test ", r.text) }
    @Test fun translationReplaces() { assertEquals("Przykład", GenieSseContract.inspect(chunk + frame("""{"type":"translation","content":"Przykład"}""") + done).text) }
    @Test fun missingDone() { assertEquals(GenieStreamStatus.INCOMPLETE, GenieSseContract.inspect(chunk).status) }
    @Test fun remoteErrorNotEchoed() { val r = GenieSseContract.inspect(frame("""{"type":"error","message":"synthetic-secret","code":"X"}""")); assertEquals(GenieStreamStatus.REMOTE_ERROR, r.status); assertFalse(r.toString().contains("synthetic-secret")) }
    @Test fun ignoresKeepalive() { assertEquals(GenieStreamStatus.COMPLETE, GenieSseContract.inspect(": keepalive\n\n" + done).status) }
    @Test fun sourcesCountNotContents() { val r = GenieSseContract.inspect(frame("""{"type":"metadata","source_documents":[{"text":"private-fixture"}]}""") + done); assertEquals(1, r.sourceCount); assertFalse(r.toString().contains("private-fixture")) }
    @Test fun unknownFrameRejected() { assertEquals(GenieStreamStatus.INVALID, GenieSseContract.inspect(frame("""{"type":"tool","content":"ignored"}""") + done).status) }
    @Test fun extraFrameAfterDoneRejected() { assertEquals(GenieStreamStatus.INVALID, GenieSseContract.inspect(done + chunk).status) }
    @Test fun sizeBound() { assertEquals(GenieStreamStatus.TOO_LARGE, GenieSseContract.inspect(" ".repeat(200001)).status) }
    @Test fun crlf() { assertEquals(GenieStreamStatus.COMPLETE, GenieSseContract.inspect((chunk + done).replace("\n", "\r\n")).status) }
}
