// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class AssistantAttachmentDeviceTest {
    @Test fun encryptedSourceIsRestrictedToItsOwnerAndRemovedWithIt() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val doc = "test-" + UUID.randomUUID()
        val data = "Nazwa: Łódź\nUwagi: 15:00".toByteArray()
        try {
            OriginalAttachmentStore.add(context, doc, "test.txt", "text/plain", data.copyOf())
            val item = OriginalAttachmentStore.list(context, doc).single()
            assertArrayEquals(data, OriginalAttachmentStore.readForForm(context, doc, item))
            assertTrue(runCatching { OriginalAttachmentStore.readForForm(context, doc+"-other", item) }.isFailure)
            OriginalAttachmentStore.remove(context, doc, item.id)
            assertTrue(runCatching { OriginalAttachmentStore.readForForm(context, doc, item) }.isFailure)
        } finally {
            OriginalAttachmentStore.removeDocument(context, doc)
        }
    }
}
