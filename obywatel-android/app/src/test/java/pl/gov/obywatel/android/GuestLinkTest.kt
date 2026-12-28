// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class GuestLinkTest {
    private val base = NextcloudUrls.base("https://cloud.example.org/nc")
    private val day = LocalDate.of(2027, 1, 1)
    private fun response() = JSONObject().put("id", "18").put("share_type", 3)
        .put("permissions", 1).put("expiration", "2027-01-01 00:00:00")
        .put("url", "/nc/s/tokenExample").put("password", JSONObject.NULL)

    @Test fun formHasExactPathAndNoGuestPassword() {
        val form = guestForm(guestRequest(listOf("Łódź", "A+B #1.txt"), day, ""))
        val fields = (0 until form.size).associate { form.name(it) to form.value(it) }
        assertEquals("/Łódź/A+B #1.txt", fields["path"])
        assertEquals("2027-01-01", fields["expireDate"])
        assertFalse("password" in fields)
    }

    @Test fun fileAndFolderLinks() {
        val link = guestResponse(base, response(), day, false, false)
        assertTrue(link.direct)
        assertEquals("https://cloud.example.org/nc/s/tokenExample", link.url.toString())
        assertFalse(guestResponse(base, response(), day, false, true).direct)
        val missing = response().apply { remove("url"); put("token", "abc123") }
        assertEquals("https://cloud.example.org/nc/index.php/s/abc123",
            guestResponse(base, missing, day, false, false).url.toString())
    }

    @Test fun rejectsUnexpectedAccess() {
        for (invalid in listOf(response().put("url", "https://other.example.org/s/test"),
            response().put("permissions", 31), response().put("expiration", "2027-01-02"),
            response().put("password", "required"))) {
            assertTrue(runCatching { guestResponse(base, invalid, day, false, false) }.isFailure)
        }
    }
}
