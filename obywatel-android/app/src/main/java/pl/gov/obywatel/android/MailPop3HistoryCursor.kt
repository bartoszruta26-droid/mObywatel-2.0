// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** Finds the end of older history without constructing a whole-mailbox array.
 * Page reads may still cause the mail provider to load UIDL metadata internally.
 */
internal fun pop3OlderHistoryEnd(
    messageCount: Int,
    pageSize: Int,
    checkCancelled: () -> Unit,
    firstKnownInPage: (IntRange) -> Int?
): Int {
    require(messageCount >= 0 && pageSize > 0)
    var start = 1
    while (start <= messageCount) {
        checkCancelled()
        val end = start + minOf(pageSize - 1, messageCount - start)
        val range = start..end
        val known = firstKnownInPage(range)
        checkCancelled()
        if (known != null) {
            require(known in range)
            return known - 1
        }
        if (end == messageCount) break
        start = end + 1
    }
    return messageCount
}
