// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Test

class SourceProposalsTest {
    @Test fun keepOnlySourceQuotesForAllowedFields() {
        assertEquals(mapOf(0 to "Anna"), sourceProposals("Anna Nowak", setOf(0, 2),
            "1=Anna\n2=Nowak\n3=Maria\n0=Anna"))
    }
    @Test fun ignoreAmbiguityAndReasoning() {
        assertEquals(emptyMap<Int, String>(), sourceProposals("Anna Ewa", setOf(0, 1),
            "<think>\n2=Ewa\n</think>\n1=Anna\n1=Ewa"))
    }
}
