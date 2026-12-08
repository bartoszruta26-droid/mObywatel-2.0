// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class NextcloudIntegrationPolicyTest {
    @Test fun urlsRetainServerSubdirectoryAndEncodeUserSegment() {
        val base = NextcloudUrls.base("https://cloud.example.org:8443/nextcloud")
        assertEquals("https://cloud.example.org:8443/nextcloud/", base.toString())
        assertEquals("https://cloud.example.org:8443/nextcloud/remote.php/dav/files/a%20b",
            NextcloudUrls.endpoint(base, "remote.php", "dav", "files", "a b").toString())
        assertEquals("https://cloud.example.org:8443/nextcloud/index.php/apps/passwords",
            NextcloudUrls.web(base, NextcloudModule.PASSWORDS).toString())
        listOf("http://cloud.example.org", "https://user:pass@cloud.example.org",
            "https://cloud.example.org?token=abc", "https://cloud.example.org/#secret").forEach {
            assertTrue(runCatching { NextcloudUrls.base(it) }.isFailure)
        }
        listOf("..", ".", "a/b", "a\\b").forEach {
            assertTrue(runCatching { NextcloudUrls.endpoint(base, it) }.isFailure)
        }
        assertFalse(NextcloudAccount(base.toString(), "alice", "secret123").toString().contains("secret123"))
    }

    @Test fun officialDeadlineUsesCalendarDaysAndExplicitTimezone() {
        val zone = ZoneId.of("Europe/Warsaw")
        val now = Instant.parse("2026-12-01T00:00:00Z").toEpochMilli()
        assertEquals(Instant.parse("2026-12-13T11:00:00Z").toEpochMilli(),
            OfficialDeadlinePlan.reminderAt("20.12.2026 12:00", 7, zone, now))
        assertTrue(runCatching { OfficialDeadlinePlan.reminderAt("31.02.2027 12:00", 0, zone, now) }.isFailure)
        assertTrue(runCatching { OfficialDeadlinePlan.reminderAt("01.12.2026 00:00", 0, zone, now) }.isFailure)
        assertTrue(runCatching { OfficialDeadlinePlan.reminderAt("28.03.2027 02:30", 0, zone, now) }.isFailure)
        assertTrue(runCatching { OfficialDeadlinePlan.reminderAt("31.10.2027 02:30", 0, zone, now) }.isFailure)
    }
}
