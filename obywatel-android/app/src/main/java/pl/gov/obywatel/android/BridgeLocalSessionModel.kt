// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/**
 * Serialized local-model authority and endpoint. The caller must be supplied by a trusted
 * local test harness; this class does not authenticate users or open a remote channel.
 * No grant snapshot escapes. A revocation completed before handle() denies the request.
 */
internal class BridgeLocalSessionModel(maxSessions: Int = 64, maxOperations: Int = 64) {
    private val consent = BridgeConsentRegistry(maxSessions)
    private var endpoint: BridgeLocalEndpoint? = BridgeLocalEndpoint(maxOperations, consent::lookup)

    @Synchronized
    fun confirmLocally(caller: BridgeCaller, commands: Set<String>, nowMs: Long,
        expiresAtMs: Long): Boolean =
        endpoint != null && consent.recordLocalConfirmation(caller, commands, nowMs, expiresAtMs)

    @Synchronized
    fun handle(bytes: ByteArray, caller: BridgeCaller, nowMs: Long): BridgeReceipt? =
        endpoint?.handle(bytes, caller, nowMs)

    @Synchronized
    fun revoke(caller: BridgeCaller): Boolean = consent.revoke(caller)

    @Synchronized
    fun close() {
        consent.close()
        endpoint = null
    }
}
