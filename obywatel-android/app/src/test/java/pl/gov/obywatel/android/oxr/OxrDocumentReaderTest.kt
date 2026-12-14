// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.oxr

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class OxrDocumentReaderTest {
    @Test fun endpointRequiresHttpsAndCorrectPath() {
        assertEquals("https://ocr.example.org/v1/parse/sync",
            OxrDocumentReader.endpoint("https://ocr.example.org/v1/parse/sync").toString())
        listOf("http://ocr.example.org/v1/parse/sync",
            "https://user:secret@ocr.example.org/v1/parse/sync",
            "https://ocr.example.org/v1/parse/sync?token=secret",
            "https://ocr.example.org/other").forEach {
            assertThrows(IllegalArgumentException::class.java) { OxrDocumentReader.endpoint(it) }
        }
    }

    @Test fun readsBothOutputFormats() {
        val result = OxrDocumentReader.decodeResponse(
            """{"code":0,"data":{"error":null,"result":{"outputs":{"markdown":"Zażółć gęślą jaźń","json":{"pages":[{"page_num":0,"blocks":[]}]}}}}}""")
        assertEquals("Zażółć gęślą jaźń", result.markdown)
        assertEquals(1, org.json.JSONObject(result.pagesJson).getJSONArray("pages").length())
    }

    @Test fun rejectsApiErrorEvenWhenHttpWasSuccessful() {
        assertThrows(IOException::class.java) {
            OxrDocumentReader.decodeResponse("""{"code":1137,"data":null}""")
        }
    }

    @Test fun rejectsUploadWithoutApproval() {
        assertThrows(IllegalArgumentException::class.java) {
            OxrDocumentReader.parse("https://ocr.example.org/v1/parse/sync", "dummy",
                byteArrayOf(1), "image/png")
        }
    }

    @Test fun rejectsUnsupportedMimeBeforeNetwork() {
        assertThrows(IllegalArgumentException::class.java) {
            OxrDocumentReader.parse("https://ocr.example.org/v1/parse/sync", "dummy",
                byteArrayOf(1), "application/zip", true)
        }
    }
}
