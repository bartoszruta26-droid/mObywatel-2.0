// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

internal enum class MailOutboxSentEvidence { FOUND, NOT_FOUND, NO_SYNCED_SENT }

/** An index of local, previously synchronized Sent headers. Never establishes delivery,
 * never authorizes a retry, and never modifies a queue record.
 */
internal class MailOutboxSentIndex private constructor(
    private val hasSyncedSent: Boolean, private val ids: Set<String>
) {
    fun evidence(draftId: String): MailOutboxSentEvidence = when {
        !hasSyncedSent -> MailOutboxSentEvidence.NO_SYNCED_SENT
        mailOutboxMessageId(draftId) in ids -> MailOutboxSentEvidence.FOUND
        else -> MailOutboxSentEvidence.NOT_FOUND
    }

    companion object {
        fun from(snapshot: MailSnapshot): MailOutboxSentIndex {
            val paths = snapshot.folders.asSequence()
                .filter { it.role == "sent" && it.syncedAt > 0L }.map { it.path }.toSet()
            val ids = snapshot.headers.asSequence().filter { it.folder in paths && it.messageId.isNotEmpty() }
                .map { it.messageId }.toSet()
            return MailOutboxSentIndex(paths.isNotEmpty(), ids)
        }
    }
}
