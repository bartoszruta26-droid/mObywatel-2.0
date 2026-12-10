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
}
