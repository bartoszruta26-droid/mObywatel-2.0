// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/**
 * Serialized local-model authority and endpoint. The caller must be supplied by a trusted
 * local test harness; this class does not authenticate users or open a remote channel.
 * No grant snapshot escapes. A revocation completed before handle() denies the request.
 */
internal class BridgeLocalSessionModel(
    maxSessions: Int = 64,
    maxOperations: Int = 64,
    // Optional non-reentrant, caller-owned local fixture reservation function.
    reserveLocal: ((String) -> BridgeReplayReservation)? = null
) {
    private val consent = BridgeConsentRegistry(maxSessions)
    private var endpoint: BridgeLocalEndpoint? = BridgeLocalEndpoint(maxOperations, reserveLocal, consent::lookup)

    private var lastObservedMs: Long? = null

    // Observed time is supplied by the trusted local harness, not by the request.
    // A clock regression invalidates this entire in-memory model, including its grants.
    private fun observe(nowMs: Long): Boolean {
        if (endpoint == null) return false
        if (nowMs !in 0..9_007_199_254_740_991L ||
            lastObservedMs?.let { nowMs < it } == true) {
            close()
            return false
        }
        lastObservedMs = nowMs
        return true
    }

    @Synchronized
    fun confirmLocally(caller: BridgeCaller, commands: Set<String>, nowMs: Long,
        expiresAtMs: Long): Boolean =
        observe(nowMs) && consent.recordLocalConfirmation(caller, commands, nowMs, expiresAtMs)

    @Synchronized
    fun handle(bytes: ByteArray, caller: BridgeCaller, nowMs: Long): BridgeReceipt? =
        if (observe(nowMs)) endpoint?.handle(bytes, caller, nowMs) else null

    /** Local wire round trip under the same serialized clock and consent boundary. */
    @Synchronized
    fun handleEncoded(bytes: ByteArray, caller: BridgeCaller, nowMs: Long): ByteArray? =
        if (observe(nowMs)) endpoint?.handleEncoded(bytes, caller, nowMs) else null

    /** A status observation shares the same clock guard as every other local action. */
    @Synchronized
    fun status(nowMs: Long): BridgeLocalStatus =
        if (observe(nowMs)) consent.status(nowMs) else BridgeLocalStatus.closed()

    @Synchronized
    fun revoke(caller: BridgeCaller): Boolean = consent.revoke(caller)

    @Synchronized
    fun close() {
        consent.close()
        endpoint = null
    }
}
