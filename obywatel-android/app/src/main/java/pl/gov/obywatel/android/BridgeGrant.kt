// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Must be supplied by a trusted local authority, never decoded from request JSON. */
internal data class BridgeCaller(val principalId: String, val sessionId: String)

/** Immutable snapshot of an explicit local grant. Production revocation needs a fresh lookup. */
internal class BridgeGrant(
    private val principalId: String,
    private val sessionId: String,
    private val target: String,
    commands: Set<String>,
    private val notBeforeMs: Long,
    private val expiresAtMs: Long,
    private val revoked: Boolean
) {
    private val allowedCommands = commands.toSet()
    private val validPrincipal = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,63}").matches(principalId)

    /** Time-bounded grant observation for aggregate local diagnostics, not a permission check. */
    fun isActiveAt(nowMs: Long): Boolean = !revoked && validPrincipal &&
        target == "mobywatel" && allowedCommands.isNotEmpty() &&
        setOf("health", "capabilities").containsAll(allowedCommands) &&
        nowMs in 0..9_007_199_254_740_991L && notBeforeMs >= 0 &&
        notBeforeMs <= nowMs && nowMs < expiresAtMs

    fun permits(caller: BridgeCaller, request: BridgeRequest, nowMs: Long): Boolean {
        if (revoked || !validPrincipal || !request.isValidAt(nowMs)) return false
        if (caller.principalId != principalId || caller.sessionId != sessionId || request.sessionId != sessionId) return false
        if (target != "mobywatel" || request.target != target) return false
        if (allowedCommands.isEmpty() || !setOf("health", "capabilities").containsAll(allowedCommands)) return false
        if (notBeforeMs < 0 || notBeforeMs > nowMs || expiresAtMs <= nowMs) return false
        if (request.issuedAtMs < notBeforeMs || request.expiresAtMs > expiresAtMs) return false
        return request.command in allowedCommands
    }
}
