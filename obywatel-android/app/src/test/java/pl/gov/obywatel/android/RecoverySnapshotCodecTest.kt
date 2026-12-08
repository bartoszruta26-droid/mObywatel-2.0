// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class RecoverySnapshotCodecTest {
    @Test fun encryptedJsonRoundTripAndWrongPassword() {
        val fields = mapOf("firstNames" to "Przykład", "blank" to "", "dp_example" to "hidden")
        val key = "test-only-recovery-secret".toCharArray()
        val payload = RecoverySnapshotCodec.payload(fields)
        val bytes = EncryptedArchiveCodec.encrypt(payload, key)
        assertFalse(String(bytes, Charsets.UTF_8).contains("Przykład"))
        assertEquals(fields, RecoverySnapshotCodec.decode(bytes, key))
        assertTrue(runCatching { RecoverySnapshotCodec.decode(bytes, "wrong-recovery-secret".toCharArray()) }.isFailure)
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        assertTrue(runCatching { RecoverySnapshotCodec.decode(bytes, key) }.isFailure)
        key.fill(0.toChar()); payload.fill(0)
    }
}
