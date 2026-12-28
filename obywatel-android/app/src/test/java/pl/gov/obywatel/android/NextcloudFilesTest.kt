// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test

class NextcloudFilesTest {
    private val folder = "https://cloud.example/nc/remote.php/dav/files/me/".toHttpUrl()

    @Test fun guestLinkUsesNativeReadOnlyShareAndCalendarDate() {
        val tomorrow = java.time.LocalDate.of(2026, 12, 31).plusDays(1)
        val request = guestRequest(listOf("Zdjęcia", "a #1.jpg"), tomorrow, "")
        assertEquals("/Zdjęcia/a #1.jpg", request.getString("path"))
        assertEquals(3, request.getInt("shareType"))
        assertEquals(1, request.getInt("permissions"))
        assertEquals("2027-01-01", request.getString("expireDate"))
        assertFalse(request.has("password"))
        assertEquals("test", guestRequest(listOf("folder"), tomorrow, "test").getString("password"))
    }

    @Test fun onlyDirectChildren() {
        assertEquals("Łódź 1", childName(folder, "%C5%81%C3%B3d%C5%BA%201/"))
        assertEquals("a#b", childName(folder, "a%23b"))
        for (href in listOf("../x", "https://evil.example/x", "a%2fb", "a%5Cb", "a/b", "./", "x%00", "x?y")) {
            assertNull(href, childName(folder, href))
        }
    }

    @Test fun webDavExcludesSelfAndSortsFoldersFirst() {
        val xml = """<d:multistatus xmlns:d="DAV:">
            <d:response><d:href>$folder</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
            <d:response><d:href>a.pdf</d:href></d:response>
            <d:response><d:href>z/</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop></d:propstat></d:response>
        </d:multistatus>"""
        assertEquals(listOf(CloudEntry("z", true), CloudEntry("a.pdf", false)), cloudEntries(folder, xml))
    }
}
