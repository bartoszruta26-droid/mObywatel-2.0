// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalEntryCredentialTest {
    @Test
    fun onlyPendingSuccessfulResultOnLoginScreenCanUnlock() {
        for (pending in listOf(false, true)) {
            for (atLogin in listOf(false, true)) {
                for (success in listOf(false, true)) {
                    assertEquals(
                        "pending=$pending login=$atLogin success=$success",
                        pending && atLogin && success,
                        acceptLocalCredentialResult(pending, atLogin, success)
                    )
                }
            }
        }
    }
}
