// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** In-memory, local-only endpoint. No exported service, network or device actions. */
internal class BridgeLocalEndpoint(
    private val maxEntries: Int = 64,
    private val reserveLocal: ((String) -> BridgeReplayReservation)? = null,
    private val grantLookup: (BridgeCaller) -> BridgeGrant?
) {
    init { require(maxEntries in 1..256) }
    private data class Key(val caller: BridgeCaller, val operationKey: String)
    private data class Record(val request: BridgeRequest, val receipt: BridgeReceipt)
    private val records = mutableMapOf<Key, Record>()

    /** Caller identity and clock must come from the trusted local caller, not wire data. */
    @Synchronized
    fun handle(bytes: ByteArray, caller: BridgeCaller, nowMs: Long): BridgeReceipt? {
        val request = BridgeWireCodec.decodeRequest(bytes, nowMs) ?: return null
        return handleRequest(request, caller, nowMs)
    }

    /** Serialize only the current response of this local model; no transport is opened. */
    @Synchronized
    fun handleEncoded(bytes: ByteArray, caller: BridgeCaller, nowMs: Long): ByteArray? {
        val request = BridgeWireCodec.decodeRequest(bytes, nowMs) ?: return null
        val response = handleRequest(request, caller, nowMs) ?: return null
        return BridgeWireEncoder.liveReceipt(response, request, nowMs)
    }

    private fun handleRequest(request: BridgeRequest, caller: BridgeCaller, nowMs: Long): BridgeReceipt? {
        if (caller.sessionId != request.sessionId) return null
        fun receipt(result: BridgeResult) = BridgeReceipt(request.protocolVersion, request.requestId,
            request.sessionId, request.operationKey, request.target, request.command, nowMs, result)
        val grant = try { grantLookup(caller) } catch (_: Exception) { null }
        if (grant?.permits(caller, request, nowMs) != true) return receipt(BridgeResult.Failure(BridgeError.DENIED))
        val key = Key(caller, request.operationKey)
        records[key]?.let { previous ->
            // Never disclose a cached receipt after revocation or for changed input.
            if (previous.request == request && previous.receipt.matches(request, nowMs)) return previous.receipt
            return receipt(BridgeResult.Failure(BridgeError.DENIED))
        }
        // Do not evict prior keys silently; a full session fails closed.
        if (records.size >= maxEntries) return receipt(BridgeResult.Failure(BridgeError.UNAVAILABLE))
        // Optional caller-owned synthetic ledger. It receives only the scoped digest,
        // never a grant or request body. It is not production authority or transport.
        reserveLocal?.let { reserve ->
            val digest = BridgeReplayKey.from(caller.principalId, caller.sessionId, request.operationKey)
                ?: return receipt(BridgeResult.Failure(BridgeError.DENIED))
            val reservation = try { reserve(digest) } catch (_: Exception) {
                BridgeReplayReservation.UNAVAILABLE
            }
            when (reservation) {
                BridgeReplayReservation.RESERVED -> Unit
                BridgeReplayReservation.ALREADY_SEEN -> return receipt(BridgeResult.Failure(BridgeError.DENIED))
                else -> return receipt(BridgeResult.Failure(BridgeError.UNAVAILABLE))
            }
        }
        val result = when (request.command) {
            "health" -> BridgeResult.Health
            "capabilities" -> BridgeResult.Capabilities
            else -> return receipt(BridgeResult.Failure(BridgeError.INVALID_REQUEST))
        }
        return receipt(result).also { records[key] = Record(request, it) }
    }
}
