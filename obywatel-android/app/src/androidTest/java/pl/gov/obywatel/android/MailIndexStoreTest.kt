// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class MailIndexStoreTest {
    @Test fun recordsAreIsolatedAndUpdatesDoNotRemoveOtherAccounts() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = UUID.randomUUID().toString()
        val second = UUID.randomUUID().toString()
        val rows = mapOf("meta" to mapOf("account" to first), "h:1" to mapOf("subject" to "test subject"))
        MailIndexStore.save(context, first, rows)
        assertEquals(rows, MailIndexStore.load(context, first))
        assertNull(MailIndexStore.readRecord(context, second, "h:1"))
        MailIndexStore.putRecord(context, second, "h:1", mapOf("text" to "different account"))
        assertEquals("different account", MailIndexStore.readRecord(context, second, "h:1")?.get("text"))
        MailIndexStore.save(context, first, mapOf("meta" to mapOf("account" to first)))
        assertNull(MailIndexStore.readRecord(context, first, "h:1"))
        assertEquals("different account", MailIndexStore.readRecord(context, second, "h:1")?.get("text"))
    }
}
