// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** A conditional write was rejected; the remote resource was not overwritten. */
internal class MailCardDavConflict : IllegalStateException("Kontakt zmienił się na serwerze. Odśwież przed zapisem.")

internal fun mailCheckCardDavUploadStatus(code: Int) {
    if (code == 412) throw MailCardDavConflict()
    check(code in 200..299) { "CardDAV: HTTP $code" }
}

/** Preserve the edited vCard without retaining an identity that can overwrite the remote entry. */
internal fun mailCardDavConflictCopy(contact: MailContact): MailContact =
    contact.copy(id = java.util.UUID.randomUUID().toString(), source = "local", href = "", etag = "")
