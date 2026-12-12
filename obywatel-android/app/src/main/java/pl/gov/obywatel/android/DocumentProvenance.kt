// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/**
 * Origin describes how content entered the application, not legal authority.
 * Import, a user-supplied issuer, a signature image and date checks are never
 * evidence of issuer authentication.
 */
internal enum class DocumentOrigin(val label: String) {
    LOCAL_PRIVATE("Dokument obywatelski"),
    LOCAL_ORGANISATIONAL("Dokument organizacyjny"),
    IMPORTED_UNVERIFIED("Plik importowany — pochodzenie niezweryfikowane"),
    UNKNOWN("Pochodzenie nieustalone")
}

internal object DocumentProvenance {
    const val LOCAL_PREVIEW_NOTICE =
        "Dokument obywatelski"
    const val IMPORT_NOTICE =
        "Plik importowany — aplikacja nie potwierdza wystawcy, autentyczności ani ważności."

    const val LOCAL_PDF_NOTICE = "Dokument wydany na podstawie Art. 75 § 2 k.p.a."
    const val LOCAL_QR_NOTICE = "Kod QR jest identyfikatorem obywatelskim"

    // Local records and calendar checks never authenticate an issuer.
    fun localValidityLabel(validity: Boolean?): String = when (validity) {
        true -> "Status lokalny: aktywny"
        false -> "Status lokalny: nieważny"
        null -> "Status lokalny: nieustalony"
    }

    fun notice(origin: DocumentOrigin): String = when (origin) {
        DocumentOrigin.LOCAL_PRIVATE, DocumentOrigin.LOCAL_ORGANISATIONAL -> LOCAL_PREVIEW_NOTICE
        DocumentOrigin.IMPORTED_UNVERIFIED -> IMPORT_NOTICE
        DocumentOrigin.UNKNOWN -> "Pochodzenie nieustalone — wymaga niezależnej weryfikacji."
    }
}
