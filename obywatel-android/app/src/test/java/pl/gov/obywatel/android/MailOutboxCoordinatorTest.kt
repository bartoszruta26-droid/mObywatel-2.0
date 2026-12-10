// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailOutboxCoordinatorTest {
    private val binding = "a".repeat(64)
    private val draft = MailDraft(to = "a@example.org", text = "approved")
    private val payload = MailOutboxPayload.capture(draft)
    private val changed = MailOutboxPayload.capture(draft.copy(text = "changed"))

    private class MemoryStore(private val binding: String) : MailOutboxPersistence {
        var record: MailOutboxRecord? = null
        var payload: MailOutboxPayload? = null
        var failRegister = false
        var failSave = false
        var claims = 0
        override fun readRecord(id: String) = record
        override fun readPayload(id: String) = payload
        override fun savePayload(payload: MailOutboxPayload) {
            check(!failSave)
            check(this.payload == null || this.payload?.fingerprint == payload.fingerprint)
            this.payload = payload
        }
        override fun register(id: String, fingerprint: String): MailOutboxRecord {
            check(!failRegister)
            checkNotNull(payload)
            return MailOutboxRecord(id, binding, fingerprint).also { record = it }
        }
        override fun advance(id: String, revision: Long, event: MailOutboxEvent): MailOutboxRecord? {
            val next = record?.advance(revision, binding, event) ?: return null
            record = next
            claims++
            return next
        }
    }

    @Test fun failedWritesNeverProduceAClaimableRecordAndSameSnapshotCanRecover() {
        val store = MemoryStore(binding)
        val queue = MailOutboxCoordinator(store, binding)
        store.failSave = true
        assertTrue(runCatching { queue.enqueue(payload) }.isFailure)
        assertNull(store.record)
        store.failSave = false
        store.failRegister = true
        assertTrue(runCatching { queue.enqueue(payload) }.isFailure)
        assertNull(store.record)
        assertEquals(payload.fingerprint, store.payload?.fingerprint)
        assertNull(queue.claim(draft.id, 0))
        store.failRegister = false
        assertTrue(runCatching { queue.enqueue(changed) }.isFailure)
        val record = queue.enqueue(payload)
        assertEquals(payload.fingerprint, record.payloadFingerprint)
        assertEquals(record, queue.enqueue(payload))
    }

    @Test fun missingOrChangedPayloadCannotBeClaimedOrReplaced() {
        val store = MemoryStore(binding)
        val queue = MailOutboxCoordinator(store, binding)
        val record = queue.enqueue(payload)
        assertTrue(runCatching { queue.enqueue(changed) }.isFailure)
        store.payload = null
        assertTrue(runCatching { queue.enqueue(payload) }.isFailure)
        assertTrue(runCatching { queue.claim(draft.id, 0) }.isFailure)
        store.payload = changed
        assertTrue(runCatching { queue.claim(draft.id, 0) }.isFailure)
        assertEquals(record, store.record)
        assertEquals(0, store.claims)
    }

    @Test fun claimChecksEndpointAndRevisionAndReturnsOnlyOneApprovedSnapshot() {
        val store = MemoryStore(binding)
        val queue = MailOutboxCoordinator(store, binding)
        queue.enqueue(payload)
        val differentEndpoint = MailOutboxCoordinator(store, "b".repeat(64))
        assertTrue(runCatching { differentEndpoint.enqueue(payload) }.isFailure)
        assertNull(differentEndpoint.claim(draft.id, 0))
        assertNull(queue.claim(draft.id, 1))
        val claimed = requireNotNull(queue.claim(draft.id, 0))
        assertEquals(MailOutboxState.IN_FLIGHT, claimed.record.state)
        assertEquals(1L, claimed.record.revision)
        assertEquals(payload.fingerprint, claimed.payload.fingerprint)
        assertNull(queue.claim(draft.id, 0))
        assertNull(queue.claim(draft.id, 1))
        assertEquals(1, store.claims)
        assertEquals(claimed.record, queue.enqueue(payload))
    }
}
