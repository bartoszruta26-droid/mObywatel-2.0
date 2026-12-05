// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalExpirySummaryTest {
    private val today = LocalDate.of(2028, 2, 29)

    @Test
    fun summarizesOnlySpecificFieldsWithinNinetyDaysAndExpired() {
        val summary = LocalExpiryCatalog.summarize(mapOf(
            "idExpiryDate" to today.plusDays(90).toString(),
            "passportExpiryDate" to today.plusDays(91).toString(),
            "studentValidity" to "29.02.2028",
            "vehicleInspectionDue" to today.minusDays(1).toString(),
            "expiryDate" to today.toString()
        ), today)
        assertEquals(listOf("studentValidity", "idExpiryDate"), summary.upcoming.map { it.key })
        assertEquals(listOf(0L, 90L), summary.upcoming.map { it.daysRemaining })
        assertEquals(listOf("vehicleInspectionDue"), summary.expired.map { it.key })
    }

    @Test
    fun ignoresEmptyAndOpenEndedValuesButCountsMalformedDates() {
        val summary = LocalExpiryCatalog.summarize(mapOf(
            "idExpiryDate" to "",
            "passportExpiryDate" to "bezterminowo",
            "studentValidity" to "29.02.2027",
            "insuranceEnd" to "—",
            "disabilityValidity" to "do odwołania"
        ), today)
        assertEquals(1, summary.unknownCount)
        assertTrue(summary.upcoming.isEmpty())
        assertTrue(summary.expired.isEmpty())
    }

    @Test
    fun reminderThresholdsAreExactAndNotRepeatedBetweenMilestones() {
        for (day in listOf(90L, 30L, 7L, 1L)) {
            assertEquals(day.toInt(), LocalExpiryCatalog.reminderMilestone(day))
        }
        for (day in listOf(91L, 89L, 31L, 29L, 8L, 6L, 2L, 0L, -1L)) {
            assertNull(LocalExpiryCatalog.reminderMilestone(day))
        }
    }
}
