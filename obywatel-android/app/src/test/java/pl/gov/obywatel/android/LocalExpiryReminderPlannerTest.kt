// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class LocalExpiryReminderPlannerTest {
    private val today = LocalDate.of(2028, 2, 29)

    @Test
    fun thresholdsIncludeBoundaryAndDelayedWork() {
        val expected = mapOf(-1L to null, 0L to 1, 1L to 1, 2L to 7, 7L to 7,
            8L to 30, 30L to 30, 31L to 90, 90L to 90, 91L to null)
        expected.forEach { (days, threshold) ->
            val entry = LocalExpiryReminderPlanner.entries(
                mapOf("idExpiryDate" to today.plusDays(days).toString()), today).single()
            assertEquals(threshold, entry.reminderThreshold)
        }
    }

    @Test
    fun genericFieldsAndMalformedDatesNeverProduceReminders() {
        assertTrue(LocalExpiryReminderPlanner.entries(mapOf(
            "expiryDate" to today.plusDays(1).toString(), "idExpiryDate" to "31.02.2028",
            "passportExpiryDate" to "bezterminowo"
        ), today).isEmpty())
    }

    @Test
    fun sameWindowIsDeduplicatedAndNewWindowCanNotify() {
        val date = today.plusDays(90)
        val fields = mapOf("idExpiryDate" to date.toString())
        val first = LocalExpiryReminderPlanner.entries(fields, today)
        val delivered = LocalExpiryReminderPlanner.due(first, emptySet())
        assertEquals(1, delivered.size)
        val later = LocalExpiryReminderPlanner.entries(fields, today.plusDays(10))
        assertTrue(LocalExpiryReminderPlanner.due(later, delivered).isEmpty())
        val closer = LocalExpiryReminderPlanner.entries(fields, date.minusDays(30))
        assertEquals(1, LocalExpiryReminderPlanner.due(closer, delivered).size)
        assertEquals(delivered, LocalExpiryReminderPlanner.retainedTokens(closer, delivered + "obsolete"))
    }

    @Test
    fun entriesSortedWithoutDuplicatingSharedCredentialTypes() {
        val fields = mapOf("professionalValidity" to today.plusDays(5).toString(),
            "passportExpiryDate" to today.plusDays(2).toString())
        assertEquals(listOf("passportExpiryDate", "professionalValidity"),
            LocalExpiryReminderPlanner.entries(fields, today).map { it.field })
    }
}
