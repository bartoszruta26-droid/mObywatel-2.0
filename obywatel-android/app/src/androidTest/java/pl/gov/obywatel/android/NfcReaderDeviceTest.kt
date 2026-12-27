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

    @Test fun onlyTypedHttpsLinksBecomeClickable() {
        val link = "https://example.org/test"
        assertEquals(TagPreview(link,true),previewRecord(NdefRecord.createUri(link)))
        assertEquals(TagPreview(link,false),previewRecord(NdefRecord.createTextRecord("pl",link)))
        assertNull(previewRecord(NdefRecord.createUri("tel:123")))
    }
}
