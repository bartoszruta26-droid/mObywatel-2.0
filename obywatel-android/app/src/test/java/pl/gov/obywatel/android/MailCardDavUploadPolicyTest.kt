// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class MailCardDavUploadPolicyTest {
    @Test fun onlyConditionalWriteConflictHasDedicatedStatus() {
        for (code in 200..299) mailCheckCardDavUploadStatus(code)
        assertTrue(runCatching { mailCheckCardDavUploadStatus(412) }.exceptionOrNull() is MailCardDavConflict)
        for (code in listOf(401, 403, 404, 409, 500, 503)) {
            val failure = runCatching { mailCheckCardDavUploadStatus(code) }.exceptionOrNull()
            assertTrue(failure is IllegalStateException)
            assertFalse(failure is MailCardDavConflict)
        }
    }

    @Test fun localConflictCopyRetainsEditsButNeverRemoteIdentity() {
        val edited = MailContactCodec.create("Anna Nowak", "anna@example.org", listOf("Praca"))
            .copy(source = "carddav:test", href = "https://example.org/book/a.vcf", etag = "\"v1\"")
        val local = mailCardDavConflictCopy(edited)
        assertNotEquals(edited.id, local.id)
        assertEquals(edited.vcard, local.vcard)
        assertEquals("local", local.source)
        assertEquals("", local.href)
        assertEquals("", local.etag)
        assertEquals("Anna Nowak", local.name)
        assertEquals(listOf("anna@example.org"), local.emails)
        assertEquals(listOf("Praca"), local.groups)
    }
}
