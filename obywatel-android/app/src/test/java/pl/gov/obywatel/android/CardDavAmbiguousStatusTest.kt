// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Test

class CardDavAmbiguousStatusTest {
    private fun report(status: String) = parseCardDavSyncReport("""
        <d:multistatus xmlns:d="DAV:"><d:sync-token>next</d:sync-token>
        <d:response><d:href>/contacts/a.vcf</d:href>$status
        <d:propstat><d:prop><d:getetag>"1"</d:getetag></d:prop>
        <d:status>HTTP/1.1 200 OK</d:status></d:propstat>
        </d:response></d:multistatus>
    """.trimIndent())

    @Test fun ordinaryReport() {
        check(report("").changes.single().etag == "\"1\"")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectConflictingStatuses() {
        report("<d:status>HTTP/1.1 404 Gone</d:status><d:status>HTTP/1.1 507 Error</d:status>")
    }
}
