// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Local model only. A trusted UI must establish consent before calling this registry.
 * No persistence, authentication, Android permission or production authority is implied.
 */
internal class BridgeConsentRegistry(private val maxSessions: Int = 64) {
    init { require(maxSessions in 1..256) }
    private data class Entry(val caller: BridgeCaller, val grant: BridgeGrant?)
    private val sessions = mutableMapOf<String, Entry>()
    private val id = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,63}")
    private var closed = false

    @Synchronized
    fun recordLocalConfirmation(caller: BridgeCaller, commands: Set<String>, nowMs: Long,
        expiresAtMs: Long): Boolean {
        if (closed || sessions.size >= maxSessions || caller.sessionId in sessions) return false
        if (!id.matches(caller.principalId) || !id.matches(caller.sessionId)) return false
        val scope = commands.toSet()
        if (scope.isEmpty() || !setOf("health", "capabilities").containsAll(scope)) return false
        if (nowMs < 0 || expiresAtMs <= nowMs || expiresAtMs > 9_007_199_254_740_991L) return false
        if (expiresAtMs - nowMs > 900_000L) return false
        sessions[caller.sessionId] = Entry(caller, BridgeGrant(caller.principalId, caller.sessionId,
            "mobywatel", scope, nowMs, expiresAtMs, false))
        return true
    }

    @Synchronized
    fun lookup(caller: BridgeCaller): BridgeGrant? = if (closed) null else
        sessions[caller.sessionId]?.takeIf { it.caller == caller }?.grant

    @Synchronized
    fun revoke(caller: BridgeCaller): Boolean {
        if (closed) return false
        val entry = sessions[caller.sessionId] ?: return false
        if (entry.caller != caller || entry.grant == null) return false
        sessions[caller.sessionId] = entry.copy(grant = null)
        return true
    }

    /** Aggregate only; callers cannot reconstruct an individual grant from this view. */
    @Synchronized
    fun status(nowMs: Long): BridgeLocalStatus {
        if (closed || nowMs !in 0..9_007_199_254_740_991L) return BridgeLocalStatus.closed()
        val active = sessions.values.count { it.grant?.isActiveAt(nowMs) == true }
        return BridgeLocalStatus.open(active, sessions.size)
    }

    @Synchronized
    fun close() {
        closed = true
        sessions.clear()
    }
}
