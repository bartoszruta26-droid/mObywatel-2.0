// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.time.LocalDate
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class AndroidCalendarDraftTest {
    @Test fun allDayUsesUtcEvenOnClockChange() {
        val window = calendarWindow(LocalDate.parse("2026-04-05"),null,7)
        assertEquals(Instant.parse("2026-03-29T00:00:00Z").toEpochMilli(),window.first)
        assertEquals(86400000L,window.second-window.first)
    }
    @Test fun scheduledTimeIsPreserved() {
        assertEquals(123L to 1800123L,calendarWindow(null,123L,0))
        assertTrue(runCatching { calendarWindow(null,null,0) }.isFailure)
        assertTrue(runCatching { calendarWindow(null,Long.MAX_VALUE,0) }.isFailure)
    }
}
