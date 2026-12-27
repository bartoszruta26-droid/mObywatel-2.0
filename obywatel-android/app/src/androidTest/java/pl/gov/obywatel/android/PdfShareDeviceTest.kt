// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Intent
import android.net.Uri
import org.junit.Assert.*
import org.junit.Test

class PdfShareDeviceTest {
    @Test fun onlyUniqueReadOnlyContentStreams() {
        val files = (1..11).map { Uri.parse("content://external/$it") }
        val intent = pdfShareIntent(listOf(files[0],files[1],files[0]))
        assertEquals(Intent.ACTION_SEND_MULTIPLE,intent.action)
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION,intent.flags)
        assertEquals(2,intent.clipData!!.itemCount)
        assertEquals(files.take(2),pdfSources(intent,"app"))
        assertEquals(Intent.ACTION_SEND,pdfShareIntent(files.take(1)).action)
        assertTrue(runCatching { pdfShareIntent(files) }.isFailure)
        assertTrue(runCatching { pdfShareIntent(listOf(Uri.parse("file:///private"))) }.isFailure)
    }
}
