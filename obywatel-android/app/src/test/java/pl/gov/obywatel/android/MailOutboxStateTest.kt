// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailOutboxStateTest {
    @Test fun onlyExplicitlyAllowedTransitionsSucceed() {
        val expected = mapOf(
            (MailOutboxState.QUEUED to MailOutboxEvent.START) to MailOutboxState.IN_FLIGHT,
            (MailOutboxState.QUEUED to MailOutboxEvent.CANCEL) to MailOutboxState.CANCELLED,
            (MailOutboxState.IN_FLIGHT to MailOutboxEvent.ACCEPTED) to MailOutboxState.ACCEPTED,
            (MailOutboxState.IN_FLIGHT to MailOutboxEvent.FAILED_BEFORE_SUBMISSION) to MailOutboxState.RETRYABLE,
            (MailOutboxState.IN_FLIGHT to MailOutboxEvent.OUTCOME_UNKNOWN) to MailOutboxState.UNCERTAIN,
            (MailOutboxState.IN_FLIGHT to MailOutboxEvent.RECOVER_INTERRUPTED) to MailOutboxState.UNCERTAIN,
            (MailOutboxState.RETRYABLE to MailOutboxEvent.RETRY_CONFIRMED) to MailOutboxState.QUEUED,
            (MailOutboxState.RETRYABLE to MailOutboxEvent.CANCEL) to MailOutboxState.CANCELLED,
            (MailOutboxState.UNCERTAIN to MailOutboxEvent.ACCEPTANCE_VERIFIED) to MailOutboxState.ACCEPTED
        )
        for (state in MailOutboxState.values()) for (event in MailOutboxEvent.values()) {
            assertEquals("$state / $event", expected[state to event], mailOutboxTransition(state, event))
        }
    }

    @Test fun interruptedSendCannotBeAutomaticallyReplayed() {
        val interrupted = mailOutboxTransition(MailOutboxState.IN_FLIGHT, MailOutboxEvent.RECOVER_INTERRUPTED)
        assertEquals(MailOutboxState.UNCERTAIN, interrupted)
        assertNull(mailOutboxTransition(requireNotNull(interrupted), MailOutboxEvent.START))
        assertNull(mailOutboxTransition(interrupted, MailOutboxEvent.RETRY_CONFIRMED))
    }
}
