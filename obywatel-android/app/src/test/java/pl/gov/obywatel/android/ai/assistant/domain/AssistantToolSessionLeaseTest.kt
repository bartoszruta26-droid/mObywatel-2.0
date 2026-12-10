// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantToolSessionLeaseTest {
    @Test fun revocationBlocksWorkWaitingForUserConsent() {
        val oldSession = AssistantToolSessionLease()
        assertTrue(oldSession.isOpen())
        oldSession.revoke()
        assertFalse(oldSession.isOpen())
        assertFalse(oldSession.beginExecution())
    }

    @Test fun aNewLeaseCanStartAfterTheOldOneIsRevoked() {
        val oldSession = AssistantToolSessionLease()
        oldSession.revoke()
        val newSession = AssistantToolSessionLease()
        assertFalse(oldSession.beginExecution())
        assertTrue(newSession.isOpen())
        assertTrue(newSession.beginExecution())
    }

    @Test fun revocationIsPermanentForAnExistingLease() {
        val oldSession = AssistantToolSessionLease()
        oldSession.revoke()
        oldSession.revoke()
        assertFalse(oldSession.beginExecution())
    }

    @Test fun beginningAnActionBeforeRevocationCannotReopenTheLease() {
        val session = AssistantToolSessionLease()
        assertTrue(session.beginExecution())
        session.revoke()
        assertFalse(session.isOpen())
        assertFalse(session.beginExecution())
    }
}
