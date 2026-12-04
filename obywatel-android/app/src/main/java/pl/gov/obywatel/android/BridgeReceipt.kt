// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

internal enum class BridgeError { DENIED, UNAVAILABLE, INVALID_REQUEST, CANCELLED }

internal sealed class BridgeResult {
    object Health : BridgeResult()
    object Capabilities : BridgeResult()
    data class Failure(val code: BridgeError) : BridgeResult()
}

/** Correlation check, not a signature, authorization or evidence of remote execution. */
internal data class BridgeReceipt(
    val protocolVersion: String,
    val requestId: String,
    val sessionId: String,
    val operationKey: String,
    val target: String,
    val command: String,
    val completedAtMs: Long,
    val result: BridgeResult
) {
    fun matches(request: BridgeRequest, nowMs: Long): Boolean {
        if (protocolVersion != request.protocolVersion || requestId != request.requestId ||
            sessionId != request.sessionId || operationKey != request.operationKey ||
            target != request.target || command != request.command) return false
        if (completedAtMs > nowMs || !request.isValidAt(completedAtMs)) return false
        return when (result) {
            BridgeResult.Health -> command == "health"
            BridgeResult.Capabilities -> command == "capabilities"
            is BridgeResult.Failure -> true
        }
    }
    /** Fresh correlation only; no proof of authenticity or success. */
    fun matchesLive(request: BridgeRequest, nowMs: Long): Boolean =
        request.isValidAt(nowMs) && matches(request, nowMs)
}
