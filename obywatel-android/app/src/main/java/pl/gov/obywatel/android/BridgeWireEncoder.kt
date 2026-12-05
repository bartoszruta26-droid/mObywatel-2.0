// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Serialization of a validated v1 receipt only, not a transport or signature. */
internal object BridgeWireEncoder {
    /** Current local-model receipt; expiry is checked separately from historical correlation. */
    fun liveReceipt(receipt: BridgeReceipt, request: BridgeRequest, nowMs: Long): ByteArray? =
        if (receipt.matchesLive(request, nowMs)) this.receipt(receipt, request, nowMs) else null

    /** Historical correlation for audit only. */
    fun receipt(receipt: BridgeReceipt, request: BridgeRequest, nowMs: Long): ByteArray? {
        if (!receipt.matches(request, nowMs)) return null
        // The correlated identifiers and enumerations are ASCII and cannot contain JSON delimiters.
        val result = when (val value = receipt.result) {
            BridgeResult.Health -> """{"kind":"health"}"""
            BridgeResult.Capabilities -> """{"kind":"capabilities"}"""
            is BridgeResult.Failure -> """{"kind":"error","code":"${value.code.name}"}"""
        }
        val json = """{"protocolVersion":"${receipt.protocolVersion}","requestId":"${receipt.requestId}","sessionId":"${receipt.sessionId}","operationKey":"${receipt.operationKey}","target":"${receipt.target}","command":"${receipt.command}","completedAtMs":${receipt.completedAtMs},"result":$result}"""
        return json.toByteArray(Charsets.UTF_8)
    }
}
