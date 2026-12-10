// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

internal enum class MailInboxOrder(val label: String) {
    NEWEST("Najnowsze"), OLDEST("Najstarsze"), UNREAD_FIRST("Nieprzeczytane najpierw")
}

/** The repository already returns newest-first; other orders are local views only. */
internal fun orderMailHeaders(headers: List<MailHeader>, order: MailInboxOrder): List<MailHeader> = when (order) {
    MailInboxOrder.NEWEST -> headers
    MailInboxOrder.OLDEST -> headers.sortedWith(compareBy<MailHeader> { it.date <= 0 }.thenBy { it.date.coerceAtLeast(0L) })
    MailInboxOrder.UNREAD_FIRST -> headers.sortedWith(compareBy<MailHeader> { it.seen }.thenBy { it.date <= 0 }.thenByDescending { it.date.coerceAtLeast(0L) })
}
