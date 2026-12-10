// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentProvenanceTest {
    @Test
    fun localOriginsNeverClaimOfficialAttestation() {
        for (origin in listOf(DocumentOrigin.LOCAL_PRIVATE, DocumentOrigin.LOCAL_ORGANISATIONAL)) {
            assertEquals(DocumentProvenance.LOCAL_PREVIEW_NOTICE, DocumentProvenance.notice(origin))
            assertTrue(DocumentProvenance.notice(origin).contains("Dokument nieurzędowy"))
            assertTrue(DocumentProvenance.notice(origin).contains("nie potwierdza tożsamości ani uprawnień"))
        }
    }

    @Test
    fun importedFileNeverImpliesVerifiedIssuer() {
        assertEquals(DocumentProvenance.IMPORT_NOTICE,
            DocumentProvenance.notice(DocumentOrigin.IMPORTED_UNVERIFIED))
        assertTrue(DocumentProvenance.IMPORT_NOTICE.contains("nie potwierdza wystawcy"))
    }

    @Test
    fun missingOriginRequiresVerification() {
        assertTrue(DocumentProvenance.notice(DocumentOrigin.UNKNOWN).contains("niezależnej weryfikacji"))
    }

    @Test
    fun localStatusLabelsDoNotClaimOfficialVerification() {
        assertEquals("Status lokalny: aktywny", DocumentProvenance.localValidityLabel(true))
        assertEquals("Status lokalny: nieważny", DocumentProvenance.localValidityLabel(false))
        assertEquals("Status lokalny: nieustalony", DocumentProvenance.localValidityLabel(null))
    }
}
