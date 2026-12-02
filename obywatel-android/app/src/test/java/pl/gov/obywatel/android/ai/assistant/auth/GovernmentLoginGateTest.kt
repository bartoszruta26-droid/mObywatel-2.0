// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GovernmentLoginGateTest {
    private var now = 100L
    private val gate = GovernmentLoginGate { now }

    @Test fun onlyTheLatestConfirmedAttemptActivatesItsOwnServiceOnce() {
        val old = gate.begin(GovernmentService.IKP)
        val current = gate.begin(GovernmentService.EZUS)
        assertFalse(gate.confirmFromUi(old))
        assertFalse(gate.isActive(GovernmentService.EZUS))
        assertTrue(gate.confirmFromUi(current))
        assertFalse(gate.confirmFromUi(current))
        assertTrue(gate.isActive(GovernmentService.EZUS))
        assertFalse(gate.isActive(GovernmentService.IKP))
        gate.begin(GovernmentService.EZUS)
        assertFalse(gate.isActive(GovernmentService.EZUS))
    }

    @Test fun onlyUserActivityExtendsTheWindowAndCheckingAtExpiryLocksTheSession() {
        val service = GovernmentService.EPUAP
        assertTrue(gate.confirmFromUi(gate.begin(service)))
        now += GovernmentLoginGate.IDLE_TIMEOUT_MS - 1
        assertTrue(gate.recordUserActivity(service))
        now += GovernmentLoginGate.IDLE_TIMEOUT_MS - 1
        assertTrue(gate.isActive(service))
        assertFalse(gate.recordUserActivity(GovernmentService.IKP))
        now++
        assertFalse(gate.isActive(service))
        assertFalse(gate.recordUserActivity(service))
    }

    @Test fun expiredCancelledAndPreRestartCallbacksCannotAuthorizeLogin() {
        for (service in GovernmentService.values()) {
            val expired = gate.begin(service)
            now += GovernmentLoginGate.IDLE_TIMEOUT_MS
            assertFalse(gate.confirmFromUi(expired))
            val cancelled = gate.begin(service)
            gate.lock()
            assertFalse(gate.confirmFromUi(cancelled))
            val pending = gate.begin(service)
            assertFalse(GovernmentLoginGate { now }.confirmFromUi(pending))
            now--
            assertFalse(gate.confirmFromUi(pending))
            now++
            assertFalse(gate.confirmFromUi(pending))
        }
    }
}
