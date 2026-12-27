// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test

class SharedPdfDeviceTest {
    @Test fun onlyCurrentGrantCanReadAndOnlyInReadMode() {
        val c = ApplicationProvider.getApplicationContext<Context>()
        val provider = SharedPdfProvider()
        val data = "ABCDE".toByteArray()
        try {
            PdfWindow.publish(c,"test",data)
            val key = requireNotNull(PdfWindow.active())
            val buf = ByteArray(3)
            assertEquals(3,PdfWindow.read(key,1,3,buf))
            assertEquals("BCD",String(buf))
            assertTrue(runCatching { provider.openDocument(key,"rw",null) }.isFailure)
            PdfWindow.publish(c,"test","other".toByteArray())
            assertTrue(data.all { it.toInt() == 0 })
            assertTrue(runCatching { PdfWindow.read(key,0,3,buf) }.isFailure)
        } finally { PdfWindow.revoke(c) }
        assertNull(PdfWindow.active())
    }
}
