// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailNotificationMatcherTest {
    @Test fun preparedMatcherPreservesExactAddressAndDomainRules() {
        val matches = mailNotificationMatcher(" @Example.ORG ; x@else.test, @example.org\n")
        assertTrue(matches("Anna <a@example.org>"))
        assertTrue(matches("X@ELSE.TEST"))
        assertFalse(matches("x@notexample.org"))
        assertFalse(matches("x@example.org.other"))
        assertFalse(matches("invalid"))
        assertTrue(matches("x@else.test,a@else.test"))
    }

    @Test fun blankRulesMatchNothingAndNewRulesDoNotRetainOldAddresses() {
        assertFalse(mailNotificationMatcher(" ; , \n")("a@example.org"))
        val previous = mailNotificationMatcher("@example.org")
        val current = mailNotificationMatcher("@else.test")
        assertTrue(previous("a@example.org"))
        assertFalse(current("a@example.org"))
        assertTrue(current("a@else.test"))
    }
}
