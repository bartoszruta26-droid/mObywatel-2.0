// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test

class UnLocalPdfReviewTest {
    private fun read(bytes: ByteArray) = UnLocalPdfReview.read { ByteArrayInputStream(bytes) }
    @Test fun matchingHeaderAndHash() {
        val bytes = "%PDF-1.7\nSynthetic fixture".toByteArray()
        val r = read(bytes)
        assertEquals(UnPdfStatus.HEADER_MATCH,r.status)
        assertEquals(bytes.size.toLong(),r.bytes)
        assertEquals(MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) },r.sha256)
    }
    @Test fun versionTwo() { assertEquals(UnPdfStatus.HEADER_MATCH,read("%PDF-2.0".toByteArray()).status) }
    @Test fun notPdf() { assertEquals(UnPdfStatus.INVALID_HEADER,read("<html>".toByteArray()).status) }
    @Test fun truncatedHeader() { assertEquals(UnPdfStatus.INVALID_HEADER,read("%PDF-1.".toByteArray()).status) }
    @Test fun emptyFile() { assertEquals(UnPdfStatus.INVALID_HEADER,read(byteArrayOf()).status) }
    @Test fun nullStream() { assertEquals(UnPdfStatus.READ_ERROR,UnLocalPdfReview.read { null }.status) }
    @Test fun deniedRead() { assertEquals(UnPdfStatus.READ_ERROR,UnLocalPdfReview.read { throw SecurityException() }.status) }
    @Test fun ioError() { assertEquals(UnPdfStatus.READ_ERROR,UnLocalPdfReview.read { throw IOException() }.status) }
    @Test fun oversized() {
        val bytes = ByteArray(UnLocalPdfReview.MAX_BYTES+1)
        "%PDF-1.7".toByteArray().copyInto(bytes)
        assertEquals(UnPdfStatus.TOO_LARGE,read(bytes).status)
    }
    @Test fun closesStream() {
        var closed=false
        val stream=object: ByteArrayInputStream("%PDF-1.7".toByteArray()) {
            override fun close() { closed=true; super.close() }
        }
        UnLocalPdfReview.read { stream }
        assertTrue(closed)
    }
    @Test fun checksumMatchesIgnoringCase() {
        val result = read("%PDF-1.7".toByteArray())
        assertEquals(UnPdfComparison.MATCH,UnPdfChecksum.compare(result,"  "+result.sha256!!.uppercase()+"  "))
    }
    @Test fun differentChecksum() {
        val result = read("%PDF-1.7".toByteArray())
        assertEquals(UnPdfComparison.DIFFERENT,UnPdfChecksum.compare(result,"0".repeat(64)))
    }
    @Test fun noReference() { assertEquals(UnPdfComparison.NO_REFERENCE,UnPdfChecksum.compare(null,"  ")) }
    @Test fun malformedReference() {
        for (value in listOf("a".repeat(63),"g".repeat(64),"a".repeat(65),"a".repeat(129)))
            assertEquals(UnPdfComparison.INVALID_REFERENCE,UnPdfChecksum.compare(null,value))
    }
    @Test fun missingResult() { assertEquals(UnPdfComparison.NO_RESULT,UnPdfChecksum.compare(null,"a".repeat(64))) }
    @Test fun failedResultCannotMatch() {
        assertEquals(UnPdfComparison.NO_RESULT,UnPdfChecksum.compare(UnPdfResult(UnPdfStatus.READ_ERROR,sha256="a".repeat(64)),"a".repeat(64)))
    }

    @Test fun viewerAllowsReviewedContentOnly() {
        val result = read("%PDF-1.7".toByteArray())
        assertTrue(UnPdfViewerPolicy.canOpen(result,"content"))
        for (scheme in listOf(null,"file","https","http")) assertFalse(UnPdfViewerPolicy.canOpen(result,scheme))
    }
    @Test fun viewerRejectsUnreviewedAndFailedResults() {
        assertFalse(UnPdfViewerPolicy.canOpen(null,"content"))
        for (status in UnPdfStatus.values().filter { it != UnPdfStatus.HEADER_MATCH }) {
            assertFalse(UnPdfViewerPolicy.canOpen(UnPdfResult(status,8,"a".repeat(64)),"content"))
        }
    }
    @Test fun viewerRejectsIncompleteMetadata() {
        assertFalse(UnPdfViewerPolicy.canOpen(UnPdfResult(UnPdfStatus.HEADER_MATCH,7,"a".repeat(64)),"content"))
        assertFalse(UnPdfViewerPolicy.canOpen(UnPdfResult(UnPdfStatus.HEADER_MATCH,8),"content"))
        assertFalse(UnPdfViewerPolicy.canOpen(UnPdfResult(UnPdfStatus.HEADER_MATCH,UnLocalPdfReview.MAX_BYTES.toLong()+1,"a".repeat(64)),"content"))
    }

}
