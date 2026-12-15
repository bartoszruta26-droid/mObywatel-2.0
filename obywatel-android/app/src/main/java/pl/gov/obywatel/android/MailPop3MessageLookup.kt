// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Searches bounded pages in mailbox order; never retains a whole-mailbox array. */
internal fun <T : Any> pop3FindInPages(
    messageCount: Int,
    pageSize: Int,
    loadPage: (IntRange) -> Array<out T>,
    matches: (T) -> Boolean
): T? {
    require(messageCount >= 0 && pageSize > 0)
    var start = 1
    while (start <= messageCount) {
        val end = start + minOf(pageSize - 1, messageCount - start)
        val page = loadPage(start..end)
        require(page.size <= end - start + 1)
        page.firstOrNull(matches)?.let { return it }
        if (end == messageCount) break
        start = end + 1
    }
    return null
}
