// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.nfc.NdefRecord
import org.junit.Assert.*
import org.junit.Test

class NfcReaderDeviceTest {
    @Test fun onlyTypedHttpsLinksBecomeClickable() {
        val link = "https://example.org/test"
        assertEquals(TagPreview(link,true),previewRecord(NdefRecord.createUri(link)))
        assertEquals(TagPreview(link,false),previewRecord(NdefRecord.createTextRecord("pl",link)))
        assertNull(previewRecord(NdefRecord.createUri("tel:123")))
    }
}
