// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Test

class MailOutboxActionCommitTest {
    private val binding = "a".repeat(64)
    private val record = MailOutboxRecord("40e93b71-a213-4b9d-9f4b-8b9011c9a9e3", binding, "b".repeat(64), MailOutboxState.RETRYABLE, 2)
    private class Store(var current: MailOutboxRecord?) {
        var reads = 0
        var writes = 0
        var validations = 0
        var failPayload = false
        var failAfterWrite = false
        fun read(): MailOutboxRecord? { reads++; return current }
        fun validate() { validations++; check(!failPayload) }
        fun advance(event: MailOutboxEvent): MailOutboxRecord? {
            val next = current?.let { it.advance(it.revision, it.binding, event) } ?: return null
            current = next
            writes++
            check(!failAfterWrite)
            return next
        }
    }
    private fun apply(store: Store, observed: MailOutboxRecord, action: MailOutboxUserAction, config: String = binding) =
        mailApplyOutboxUserAction(observed, config, action, store::read, store::validate, store::advance)

    @Test fun staleOrUncertainRecordsCannotBeModified() {
        val store = Store(record.copy(revision = 4))
        check(apply(store, record, MailOutboxUserAction.REQUEUE) == null)
        check(store.writes == 0 && store.validations == 0)
        val uncertain = record.copy(state = MailOutboxState.UNCERTAIN)
        store.current = uncertain
        check(apply(store, uncertain, MailOutboxUserAction.CANCEL) == null)
        check(apply(store, uncertain, MailOutboxUserAction.REQUEUE) == null)
        check(store.writes == 0 && store.validations == 0)
    }
    @Test fun requeueChecksImmutableCopyBeforeMutation() {
        val store = Store(record)
        check(apply(store, record, MailOutboxUserAction.REQUEUE, "c".repeat(64)) == null)
        check(store.validations == 0 && store.writes == 0)
        store.failPayload = true
        check(runCatching { apply(store, record, MailOutboxUserAction.REQUEUE) }.isFailure)
        check(store.current == record && store.writes == 0)
        store.failPayload = false
        check(apply(store, record, MailOutboxUserAction.REQUEUE) == record.copy(state = MailOutboxState.QUEUED, revision = 3))
        check(store.validations == 2 && store.writes == 1)
    }
    @Test fun cancellationNeedsNoPayloadAndLostResponseDoesNotRepeatMutation() {
        val store = Store(record)
        store.failPayload = true
        store.failAfterWrite = true
        check(runCatching { apply(store, record, MailOutboxUserAction.CANCEL) }.isFailure)
        store.failAfterWrite = false
        val next = record.copy(state = MailOutboxState.CANCELLED, revision = 3)
        check(apply(store, record, MailOutboxUserAction.CANCEL) == next)
        check(store.writes == 1 && store.validations == 0)
        check(apply(store, record, MailOutboxUserAction.REQUEUE) == null)
    }
}
