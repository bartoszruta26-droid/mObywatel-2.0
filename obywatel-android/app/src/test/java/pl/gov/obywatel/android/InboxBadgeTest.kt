// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class InboxBadgeTest {
    @Test fun onlyUnreadDeliveredNotificationsCount() {
        val item = InboxEntry("id", InboxCategory.REMINDER, "Test", "", 0L, 20L, false)
        assertFalse(hasUnreadInbox(emptyList(), 21L))
        assertFalse(hasUnreadInbox(listOf(item), 19L))
        assertTrue(hasUnreadInbox(listOf(item), 20L))
        assertFalse(hasUnreadInbox(listOf(item.copy(read = true)), 21L))
        assertTrue(hasUnreadInbox(listOf(item.copy(dueAt = null)), 1L))
        assertFalse(hasUnreadInbox(listOf(item.copy(dueAt = null, read = true)), 1L))
    }
}
