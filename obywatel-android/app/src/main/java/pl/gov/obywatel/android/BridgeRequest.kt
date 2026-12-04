// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Local, read-only protocol prototype. Validation is not authorization. */
internal data class BridgeRequest(
    val protocolVersion: String,
    val requestId: String,
    val sessionId: String,
    val operationKey: String,
    val target: String,
    val command: String,
    val issuedAtMs: Long,
    val expiresAtMs: Long,
    val arguments: Map<String, String>
) {
    fun isValidAt(nowMs: Long): Boolean {
        if (protocolVersion != "1.0" || target != "mobywatel") return false
        if (!bridgeId.matches(requestId) || !bridgeId.matches(sessionId) || !bridgeId.matches(operationKey)) return false
        if (command !in setOf("health", "capabilities") || arguments.isNotEmpty()) return false
        if (issuedAtMs < 0 || issuedAtMs > nowMs || expiresAtMs <= nowMs) return false
        if (expiresAtMs > 9_007_199_254_740_991L) return false
        return expiresAtMs - issuedAtMs in 1..60_000L
    }
}

private val bridgeId = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,63}")
