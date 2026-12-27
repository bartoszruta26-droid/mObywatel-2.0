// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class PdfInboxTest {
    @Test fun onlyExternalContentUris() {
        assertTrue(validPdfSource("content","com.android.documents","app"))
        for (scheme in listOf("file","http","https",null)) assertFalse(validPdfSource(scheme,"external","app"))
        for (host in listOf(null,"","app","app.ocrfiles","0@app.ocrfiles"))
            assertFalse(validPdfSource("content",host,"app"))
    }
}
