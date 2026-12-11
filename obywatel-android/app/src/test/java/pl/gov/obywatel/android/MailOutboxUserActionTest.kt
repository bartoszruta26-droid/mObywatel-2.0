// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Test

class MailOutboxUserActionTest {
    private val binding = "a".repeat(64)
    private val record = MailOutboxRecord("40e93b71-a213-4b9d-9f4b-8b9011c9a9e3", binding, "b".repeat(64))

    @Test fun actionsAreRestrictedToSafeStates() {
        for (state in MailOutboxState.values()) {
            val observed = record.copy(state = state)
            val cancel = mailOutboxUserActionTarget(observed, binding, MailOutboxUserAction.CANCEL)
            val retry = mailOutboxUserActionTarget(observed, binding, MailOutboxUserAction.REQUEUE)
            check(cancel?.state == if (state in setOf(MailOutboxState.QUEUED, MailOutboxState.RETRYABLE)) MailOutboxState.CANCELLED else null)
            check(retry?.state == if (state == MailOutboxState.RETRYABLE) MailOutboxState.QUEUED else null)
        }
    }

    @Test fun requeueRequiresOriginalBindingAndAvailableRevision() {
        val observed = record.copy(state = MailOutboxState.RETRYABLE, revision = 2)
        val other = "c".repeat(64)
        check(mailOutboxUserActionTarget(observed, other, MailOutboxUserAction.REQUEUE) == null)
        check(mailOutboxUserActionTarget(observed, other, MailOutboxUserAction.CANCEL)?.state == MailOutboxState.CANCELLED)
        check(mailOutboxUserActionTarget(observed, binding, MailOutboxUserAction.REQUEUE) == observed.copy(state = MailOutboxState.QUEUED, revision = 3))
        check(mailOutboxUserActionTarget(observed.copy(revision = Long.MAX_VALUE), binding, MailOutboxUserAction.REQUEUE) == null)
        check(mailOutboxUserActionTarget(observed.copy(revision = Long.MAX_VALUE), binding, MailOutboxUserAction.CANCEL) == null)
    }
}
