// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.concurrent.CancellationException
import org.junit.Assert.*
import org.junit.Test

class MailSmtpAttemptTest {
    @Test fun connectionFailureIsBeforeSubmissionAndSendFailureIsUncertain() {
        assertEquals(MailSmtpAttempt.Failed(MailSmtpFailurePhase.BEFORE_SUBMISSION),
            mailSmtpAttempt<Unit> { throw java.io.IOException("connection failed") })
        assertEquals(MailSmtpAttempt.Failed(MailSmtpFailurePhase.OUTCOME_UNKNOWN),
            mailSmtpAttempt<Unit> { started -> started(); throw java.io.IOException("send interrupted") })
    }

    @Test fun acceptanceRequiresExactlyOneSubmissionMarker() {
        assertEquals(MailSmtpAttempt.Accepted("accepted"),
            mailSmtpAttempt { started -> started(); "accepted" })
        assertEquals(MailSmtpAttempt.Failed(MailSmtpFailurePhase.OUTCOME_UNKNOWN),
            mailSmtpAttempt { "no marker" })
        var transmissions = 0
        assertEquals(MailSmtpAttempt.Failed(MailSmtpFailurePhase.OUTCOME_UNKNOWN),
            mailSmtpAttempt { started -> started(); transmissions++; started(); transmissions++ })
        assertEquals(1, transmissions)
    }

    @Test fun cancellationPropagatesWithoutBeingConvertedToRetryableFailure() {
        val cancellation = CancellationException("cancelled")
        assertSame(cancellation, runCatching { mailSmtpAttempt<Unit> { throw cancellation } }.exceptionOrNull())
        assertSame(cancellation, runCatching {
            mailSmtpAttempt<Unit> { started -> started(); throw cancellation }
        }.exceptionOrNull())
    }
}
