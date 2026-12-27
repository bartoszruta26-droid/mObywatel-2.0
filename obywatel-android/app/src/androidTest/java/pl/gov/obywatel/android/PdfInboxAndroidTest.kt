// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Intent
import android.net.Uri
import org.junit.Assert.*
import org.junit.Test

class PdfInboxAndroidTest {
    @Test fun viewShareAndMultiple() {
        val uri = Uri.parse("content://external/document/1")
        val second = Uri.parse("content://external/document/2")
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/pdf")
        assertEquals(listOf(uri),pdfSources(view,"app"))
        val share = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM,uri)
        assertEquals(listOf(uri),pdfSources(share,"app"))
        assertTrue(pdfSources(share.setType("text/plain"),"app").isEmpty())
        val many = Intent(Intent.ACTION_SEND_MULTIPLE).setType("application/pdf")
        many.putParcelableArrayListExtra(Intent.EXTRA_STREAM,arrayListOf(uri,second,uri))
        assertEquals(listOf(uri,second),pdfSources(many,"app"))
        many.putParcelableArrayListExtra(Intent.EXTRA_STREAM,ArrayList(List(11) { uri }))
        assertTrue(pdfSources(many,"app").isEmpty())
    }
}
