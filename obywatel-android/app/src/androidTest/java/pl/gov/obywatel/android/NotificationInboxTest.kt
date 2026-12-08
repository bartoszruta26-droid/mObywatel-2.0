// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationInboxTest {
    @Test fun encryptedInboxSupportsReadAndDueTransitions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val now = System.currentTimeMillis()
        val message = AppNotificationInbox.add(context, InboxCategory.CHATBOT, "Test", "Odpowiedź", now = now)
        var reminder: String? = null
        try {
            val id = AppNotificationInbox.add(context, InboxCategory.REMINDER, "Test przypomnienia", "", now + 60000, now)
            reminder = id
            assertFalse(AppNotificationInbox.list(context).single { it.id == message }.read)
            AppNotificationInbox.markRead(context, message)
            assertTrue(AppNotificationInbox.list(context).single { it.id == message }.read)
            assertFalse(AppNotificationInbox.markDue(context, id, now))
            assertTrue(AppNotificationInbox.markDue(context, id, now + 60000))
            assertFalse(AppNotificationInbox.markDue(context, id, now + 60001))
            assertNull(AppNotificationInbox.list(context).single { it.id == id }.dueAt)
        } finally {
            AppNotificationInbox.remove(context, message)
            reminder?.let { AppNotificationInbox.remove(context, it) }
        }
    }
}
