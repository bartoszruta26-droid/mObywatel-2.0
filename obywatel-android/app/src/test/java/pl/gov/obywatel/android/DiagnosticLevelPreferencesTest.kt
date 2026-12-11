// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class DiagnosticLevelPreferencesTest {
    @Test fun allPersistedLevelsRoundTripByName() {
        DiagnosticLevel.entries.forEach { assertEquals(it, diagnosticLevelFromStored(it.name)) }
    }

    @Test fun absentOrInvalidValueUsesErrorOnly() {
        listOf(null, "", "UNKNOWN", "verbose", " ERROR ").forEach {
            assertEquals(DiagnosticLevel.ERROR, diagnosticLevelFromStored(it))
        }
    }
}
