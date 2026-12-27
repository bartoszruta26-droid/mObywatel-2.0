// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.nfc.NdefRecord
import org.junit.Assert.*
import org.junit.Test

class NfcReaderDeviceTest {
    @Test fun shareOnlySelectedTextFromMultipleRecords() {
        val records = (1..12).map { NdefRecord.createTextRecord("pl","Łódź $it") }
        val entries = tagEntries(android.nfc.NdefMessage((listOf(records.first()) + records).toTypedArray()))
        assertEquals(10, entries.size)
        val intent = nfcShareIntent(entries[1])
        assertEquals("Łódź 2",intent.getStringExtra(android.content.Intent.EXTRA_TEXT))
        assertEquals(1,intent.extras!!.size())
        assertNull(intent.data)
        assertEquals("text/plain",intent.type)
    }

    @Test fun exportOnlySelectedEntryAsUtf8() {
        val entries = listOf(TagPreview("prywatny", false), TagPreview("Łódź\nŻółć", false))
        val output = java.io.ByteArrayOutputStream()
        writeNfcEntry(entries[1], output)
        assertArrayEquals("Łódź\nŻółć".toByteArray(Charsets.UTF_8), output.toByteArray())
    }

    @Test(expected = IllegalStateException::class)
    fun missingOutputIsAnExportFailure() {
        writeNfcEntry(TagPreview("tekst", false), null)
    }

    @Test fun clipboardUsesSensitivePlainTextEvenForAnHttpsEntry() {
        val link = "https://example.org/Łódź"
        val clip = nfcClipboardEntry(TagPreview(link, true))
        assertEquals(1, clip.itemCount)
        assertEquals(link, clip.getItemAt(0).text.toString())
        assertNull(clip.getItemAt(0).uri)
        assertNull(clip.getItemAt(0).intent)
        assertTrue(clip.description.hasMimeType("text/plain"))
        assertTrue(clip.description.extras!!.getBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE))
    }

    @Test fun onlyTypedHttpsLinksBecomeClickable() {
        val link = "https://example.org/test"
        assertEquals(TagPreview(link,true),previewRecord(NdefRecord.createUri(link)))
        assertEquals(TagPreview(link,false),previewRecord(NdefRecord.createTextRecord("pl",link)))
        assertNull(previewRecord(NdefRecord.createUri("tel:123")))
    }
}
