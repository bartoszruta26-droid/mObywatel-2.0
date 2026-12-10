// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailOutboxRecordTest {
    private val id = "40e93b71-a213-4b9d-9f4b-8b9011c9a9e3"
    private val binding = mailOutboxBinding("a@example.org", "user", "smtp.example.org", "465", false)
    private val original = MailOutboxRecord(id, binding, "a".repeat(64))

    @Test fun roundTripAndRevisionProtectAgainstStaleEvents() {
        assertEquals(original, MailOutboxRecord.decode(id, original.encode()))
        val sending = requireNotNull(original.advance(0, binding, MailOutboxEvent.START))
        assertEquals(1L, sending.revision)
        assertEquals(MailOutboxState.IN_FLIGHT, sending.state)
        assertNull(sending.advance(0, binding, MailOutboxEvent.ACCEPTED))
        val interrupted = requireNotNull(sending.advance(1, binding, MailOutboxEvent.RECOVER_INTERRUPTED))
        assertEquals(interrupted, MailOutboxRecord.decode(id, interrupted.encode()))
        assertEquals(MailOutboxState.UNCERTAIN, interrupted.state)
        assertNull(interrupted.advance(2, binding, MailOutboxEvent.START))
        assertNull(interrupted.advance(2, binding, MailOutboxEvent.RETRY_CONFIRMED))
    }

    @Test fun changedEndpointCannotStartOrRequeueAnOldRecord() {
        val changed = mailOutboxBinding("a@example.org", "user", "smtp.example.org", "587", true)
        assertNotEquals(binding, changed)
        assertNull(original.advance(0, changed, MailOutboxEvent.START))
        val retryable = original.copy(state = MailOutboxState.RETRYABLE)
        assertNull(retryable.advance(0, changed, MailOutboxEvent.RETRY_CONFIRMED))
        assertEquals(MailOutboxState.CANCELLED, original.advance(0, changed, MailOutboxEvent.CANCEL)?.state)
    }

    @Test fun corruptStoredRecordsFailClosed() {
        for (fields in listOf(
            original.encode() - "state",
            original.encode() - "fingerprint",
            original.encode() + ("fingerprint" to "bad"),
            original.encode() + ("type" to "outbox-state-v1"),
            original.encode() + ("state" to "MISSING"),
            original.encode() + ("revision" to "-1"),
            original.encode() + ("binding" to "not-a-fingerprint"),
            original.encode() + ("draftId" to "another-id")
        )) assertTrue(runCatching { MailOutboxRecord.decode(id, fields) }.isFailure)
    }
}
