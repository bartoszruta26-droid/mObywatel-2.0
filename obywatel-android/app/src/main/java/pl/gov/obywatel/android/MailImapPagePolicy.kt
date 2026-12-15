// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

private const val MAX_IMAP_ID = 0xffff_ffffL

internal fun checkedImapValidity(value: Long): Long {
    require(value in 1L..MAX_IMAP_ID) { "Nieprawidłowy UIDVALIDITY. Odśwież folder." }
    return value
}

internal fun checkedImapCount(value: Int): Int {
    require(value >= 0) { "Nie można ustalić liczby wiadomości." }
    return value
}

/** Find the last sequence number strictly below the cached UID, even if it was deleted. */
internal fun imapEndBeforeUid(count: Int, boundary: Long, checkCancelled: () -> Unit, uidAt: (Int) -> Long): Int {
    checkedImapCount(count)
    require(boundary in 1L..MAX_IMAP_ID) { "Nieprawidłowa granica UID." }
    var low = 0
    var high = count
    while (low < high) {
        checkCancelled()
        val mid = low + (high - low - 1) / 2 + 1
        val uid = uidAt(mid)
        checkCancelled()
        require(uid in 1L..MAX_IMAP_ID) { "Nie można ustalić granicy UID. Odśwież folder." }
        if (uid < boundary) low = mid else high = mid - 1
    }
    return low
}

/** IMAP sequence numbers increase with UID. Never persist an incomplete or shifted page. */
internal fun checkedImapPage(expected: Int, uids: LongArray, exclusiveUpper: Long?): LongArray {
    require(expected > 0 && uids.size == expected) { "Niepełna strona wiadomości. Odśwież folder." }
    var previous = 0L
    for (uid in uids) {
        require(uid > previous && uid <= MAX_IMAP_ID && (exclusiveUpper == null || uid < exclusiveUpper)) {
            "Zmieniła się kolejność wiadomości. Odśwież folder."
        }
        previous = uid
    }
    return uids
}
