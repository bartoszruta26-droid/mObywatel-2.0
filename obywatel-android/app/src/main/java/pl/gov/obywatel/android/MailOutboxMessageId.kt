// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.UUID

/** Stable opaque Message-ID for the immutable queued draft; contains no account or body data. */
internal fun mailOutboxMessageId(draftId: String): String {
    require(UUID.fromString(draftId).toString() == draftId)
    return "<$draftId@outbox.invalid>"
}

/** A local Sent match is a hint, not proof of delivery or permission to retry.
 * Absence is inconclusive (cache may be incomplete, or a provider may rewrite the ID).
 */
internal fun mailOutboxSentMatch(expected: String, actual: String, folderRole: String): Boolean =
    expected.isNotEmpty() && folderRole == "sent" && actual == expected
