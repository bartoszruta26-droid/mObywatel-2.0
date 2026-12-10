// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Counts refer only to the headers already in the encrypted local index. */
internal data class MailFolderCounts(val total: Int, val unread: Int)

internal fun mailFolderCounts(headers: List<MailHeader>): Map<String, MailFolderCounts> {
    class Counter(var total: Int = 0, var unread: Int = 0)
    val counters = mutableMapOf<String, Counter>()
    headers.forEach { header ->
        val counter = counters.getOrPut(header.folder) { Counter() }
        counter.total++
        if (!header.seen) counter.unread++
    }
    return counters.mapValues { (_, counter) -> MailFolderCounts(counter.total, counter.unread) }
}

internal fun filterMailHeaders(
    headers: List<MailHeader>, folder: String?, query: String, allFolders: Boolean,
    contactAddress: String?, unreadOnly: Boolean
): List<MailHeader> {
    val terms = mailSearchTerms(query)
    if (allFolders && terms.isEmpty() && contactAddress == null && !unreadOnly) return headers
    return headers.filter { header ->
        (allFolders || header.folder == folder) &&
            (!unreadOnly || !header.seen) &&
            header.matchesSearchTerms(terms) &&
            (contactAddress?.let { mailHeaderHasAddress(header, it) } ?: true)
    }
}
