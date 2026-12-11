// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

internal interface MailOutboxPersistence {
    fun readRecord(id: String): MailOutboxRecord?
    fun readPayload(id: String): MailOutboxPayload?
    fun savePayload(payload: MailOutboxPayload)
    fun register(id: String, fingerprint: String): MailOutboxRecord
    fun advance(id: String, revision: Long, event: MailOutboxEvent): MailOutboxRecord?
}

internal enum class MailOutboxCompletion(val event: MailOutboxEvent) {
    ACCEPTED(MailOutboxEvent.ACCEPTED),
    FAILED_BEFORE_SUBMISSION(MailOutboxEvent.FAILED_BEFORE_SUBMISSION),
    OUTCOME_UNKNOWN(MailOutboxEvent.OUTCOME_UNKNOWN)
}

internal data class MailOutboxClaim(val record: MailOutboxRecord, val payload: MailOutboxPayload)

/** Caller serializes operations for one application process. Nothing here submits SMTP. */
internal class MailOutboxCoordinator(private val storage: MailOutboxPersistence, private val binding: String) {
    init { require(binding.matches(Regex("[0-9a-f]{64}"))) }

    private fun checkedPayload(record: MailOutboxRecord): MailOutboxPayload {
        val payload = checkNotNull(storage.readPayload(record.draftId)) { "Brak zapisanej kopii wiadomości." }
        check(payload.draftId == record.draftId && payload.fingerprint == record.payloadFingerprint) {
            "Kopia wiadomości nie odpowiada rejestrowi kolejki."
        }
        return payload
    }

    fun enqueue(payload: MailOutboxPayload): MailOutboxRecord {
        val id = payload.draftId
        storage.readRecord(id)?.let { existing ->
            check(existing.draftId == id && existing.binding == binding && existing.payloadFingerprint == payload.fingerprint)
            checkedPayload(existing)
            return existing
        }
        // A crash between writes may leave a payload without a record, never a claimable record without a payload.
        storage.savePayload(payload)
        val persisted = checkNotNull(storage.readPayload(id))
        check(persisted.draftId == id && persisted.fingerprint == payload.fingerprint)
        val record = storage.register(id, payload.fingerprint)
        check(record.draftId == id && record.binding == binding && record.payloadFingerprint == payload.fingerprint)
        return record
    }

    fun claim(id: String, revision: Long): MailOutboxClaim? {
        val before = storage.readRecord(id) ?: return null
        if (before.draftId != id || before.binding != binding || before.revision != revision ||
            before.state != MailOutboxState.QUEUED) return null
        val payload = checkedPayload(before)
        val claimed = storage.advance(id, revision, MailOutboxEvent.START) ?: return null
        check(claimed == before.advance(revision, binding, MailOutboxEvent.START))
        return MailOutboxClaim(claimed, payload)
    }
    /** Records the result of an already claimed operation, without initiating another transmission.
     * Use the same account binding as at claim time. Repeating an identical result after a
     * lost write response is safe; a different or stale result must not replace it.
     */
    fun finish(claim: MailOutboxClaim, completion: MailOutboxCompletion): MailOutboxRecord? {
        val before = claim.record
        if (before.binding != binding || before.state != MailOutboxState.IN_FLIGHT ||
            claim.payload.draftId != before.draftId || claim.payload.fingerprint != before.payloadFingerprint) return null
        val expected = before.advance(before.revision, binding, completion.event) ?: return null
        val current = storage.readRecord(before.draftId) ?: return null
        if (current == expected) return current
        if (current != before) return null
        val next = storage.advance(before.draftId, before.revision, completion.event) ?: return null
        check(next == expected && storage.readRecord(before.draftId) == expected)
        return next
    }

    /** Startup reconciliation only: caller must guarantee no live sender owns this record.
     * A changed SMTP configuration must not prevent marking an interrupted attempt uncertain.
     * This operation never reads the body, starts SMTP, or requeues the message.
     */
    fun recoverInterrupted(observed: MailOutboxRecord): MailOutboxRecord? {
        if (observed.state != MailOutboxState.IN_FLIGHT) return null
        val expected = observed.advance(observed.revision, binding, MailOutboxEvent.RECOVER_INTERRUPTED) ?: return null
        val current = storage.readRecord(observed.draftId) ?: return null
        if (current == expected) return current
        if (current != observed) return null
        val next = storage.advance(observed.draftId, observed.revision, MailOutboxEvent.RECOVER_INTERRUPTED) ?: return null
        check(next == expected && storage.readRecord(observed.draftId) == expected)
        return next
    }

    /** Apply an explicitly confirmed local action to the exact observed revision. */
    fun applyUserAction(observed: MailOutboxRecord, action: MailOutboxUserAction): MailOutboxRecord? =
        mailApplyOutboxUserAction(observed, binding, action,
            read = { storage.readRecord(observed.draftId) },
            validatePayload = { checkedPayload(observed) },
            advance = { event -> storage.advance(observed.draftId, observed.revision, event) })
}
