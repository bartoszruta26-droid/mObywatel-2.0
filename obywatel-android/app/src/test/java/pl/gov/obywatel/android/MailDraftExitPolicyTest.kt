// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Test

class MailDraftExitPolicyTest {
    @Test fun allEightExitStates() {
        for (busy in listOf(false, true)) for (loading in listOf(false, true)) for (dirty in listOf(false, true)) {
            val expected = if (busy || loading) MailDraftExitAction.BLOCK
                else if (dirty) MailDraftExitAction.CONFIRM else MailDraftExitAction.EXIT
            assertEquals(expected, mailDraftExitAction(busy, loading, dirty))
        }
    }
}
