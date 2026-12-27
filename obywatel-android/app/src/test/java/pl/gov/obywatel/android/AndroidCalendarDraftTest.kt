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
    @Test fun selectableDurationsCrossMidnight() {
        val start = Instant.parse("2026-12-31T23:55:00Z").toEpochMilli()
        for (minutes in listOf(15,30,45,60,90,120)) {
            assertEquals(start to (start + minutes * 60000L), calendarWindow(null,start,0,minutes))
        }
    }

    @Test fun invalidDurationAndOverflowAreRejected() {
        for (minutes in listOf(-1,0,17,121)) {
            assertTrue(runCatching { calendarWindow(null,0L,0,minutes) }.isFailure)
        }
        assertTrue(runCatching { calendarWindow(null,Long.MAX_VALUE,0,120) }.isFailure)
    }

    @Test fun scheduledTimeIsPreserved() {
        assertEquals(123L to 1800123L,calendarWindow(null,123L,0))
        assertTrue(runCatching { calendarWindow(null,null,0) }.isFailure)
        assertTrue(runCatching { calendarWindow(null,Long.MAX_VALUE,0) }.isFailure)
    }
}
