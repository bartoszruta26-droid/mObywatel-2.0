// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import java.security.MessageDigest

/** Local model key only: a digest is not authentication or anonymization. */
internal object BridgeReplayKey {
    private val id = Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,63}")
    fun from(principalId: String, sessionId: String, operationKey: String): String? {
        if (!id.matches(principalId) || !id.matches(sessionId) || !id.matches(operationKey)) return null
        val input = "bridge-local-replay-v1:$principalId:$sessionId:$operationKey"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.US_ASCII))
        return buildString(64) {
            for (byte in digest) {
                val value = byte.toInt() and 0xff
                append("0123456789abcdef"[value ushr 4])
                append("0123456789abcdef"[value and 15])
            }
        }
    }
}
