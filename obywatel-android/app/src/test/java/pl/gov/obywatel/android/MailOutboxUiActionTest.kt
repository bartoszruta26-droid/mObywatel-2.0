// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Test

class MailOutboxUiActionTest {
    private val binding = "a".repeat(64)
    private val record = MailOutboxRecord("40e93b71-a213-4b9d-9f4b-8b9011c9a9e3", binding, "b".repeat(64))

    @Test fun onlySafeActionsAreOfferedForEveryState() {
        val expected = mapOf(
            MailOutboxState.QUEUED to listOf(MailOutboxUiAction.SEND, MailOutboxUiAction.CANCEL),
            MailOutboxState.RETRYABLE to listOf(MailOutboxUiAction.REQUEUE, MailOutboxUiAction.CANCEL))
        for (state in MailOutboxState.values()) {
            check(mailOutboxUiActions(record.copy(state = state), binding, true) == expected[state].orEmpty())
        }
    }

    @Test fun changedEndpointAndMissingPreviewNeverOfferSubmission() {
        for (state in listOf(MailOutboxState.QUEUED, MailOutboxState.RETRYABLE)) {
            val observed = record.copy(state = state)
            check(mailOutboxUiActions(observed, "c".repeat(64), true) == listOf(MailOutboxUiAction.CANCEL))
            check(mailOutboxUiActions(observed, null, true) == listOf(MailOutboxUiAction.CANCEL))
            check(mailOutboxUiActions(observed, binding, false) == listOf(MailOutboxUiAction.CANCEL))
            check(mailOutboxUiActions(observed.copy(revision = Long.MAX_VALUE), binding, true).isEmpty())
        }
        check(mailOutboxUiActions(record.copy(revision = Long.MAX_VALUE - 1), binding, true) == listOf(MailOutboxUiAction.CANCEL))
        check(mailOutboxUiActions(record.copy(state = MailOutboxState.RETRYABLE, revision = Long.MAX_VALUE - 2), binding, true) == listOf(MailOutboxUiAction.CANCEL))
    }
}
