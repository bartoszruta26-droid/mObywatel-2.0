// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

/** A changed folder identity or protocol is a new baseline, not a notification backlog. */
internal fun mailNewNotificationCount(before: MailSnapshot, after: MailSnapshot, matches: (String) -> Boolean): Int {
    val inbox = before.folders.firstOrNull { it.role == "inbox" } ?: return 0
    val currentInbox = after.folders.firstOrNull { it.role == "inbox" } ?: return 0
    if (inbox.syncedAt <= 0L || inbox.path != currentInbox.path) return 0
    val previous = before.headers.filter { it.folder == inbox.path }
    val current = after.headers.filter { it.folder == currentInbox.path }
    if (current.isEmpty()) return 0
    val previousPop = previous.any { it.popUid.isNotBlank() }
    val currentPop = current.any { it.popUid.isNotBlank() }
    if (previous.isNotEmpty() && previousPop != currentPop) return 0
    val previousValidity = previous.asSequence().filter { it.popUid.isBlank() }.map { it.validity }.toSet()
    if (previousValidity.isNotEmpty() && current.any { it.popUid.isBlank() && it.validity !in previousValidity }) return 0
    val known = previous.mapTo(HashSet()) { it.key }
    val maxUid = previous.asSequence().filter { it.popUid.isBlank() }.map { it.uid }.maxOrNull()
    return current.count { !it.seen && it.key !in known &&
        (it.popUid.isNotBlank() || maxUid == null || it.uid > maxUid) && matches(it.sender) }
}
