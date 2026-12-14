// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MobywatelMcpSelfCheckTest {
    private fun check(raw: String) = MobywatelMcpSelfCheck.verifyPing(raw.toByteArray(Charsets.UTF_8))

    @Test fun acceptsOnlyCorrelatedEmptyPingResult() {
        assertTrue(check("""{"jsonrpc":"2.0","id":1,"result":{}}"""))
        assertFalse(check("""{"jsonrpc":"2.0","id":2,"result":{}}"""))
        assertFalse(check("""{"jsonrpc":"2.0","id":"1","result":{}}"""))
        assertFalse(check("""{"jsonrpc":"2.0","id":1,"result":{"extra":true}}"""))
        assertFalse(check("""{"jsonrpc":"2.0","id":1,"error":{"code":-32600,"message":"fixture"}}"""))
    }

    @Test fun rejectsMalformedOrOversizedResponses() {
        assertFalse(check("""{"jsonrpc":"2.0","id":1,"id":1,"result":{}}"""))
        assertFalse(check("""{"jsonrpc":"2.0","id":1,"result":{},"extra":true}"""))
        assertFalse(check("not JSON"))
        assertFalse(MobywatelMcpSelfCheck.verifyPing(ByteArray(8193)))
    }
}
