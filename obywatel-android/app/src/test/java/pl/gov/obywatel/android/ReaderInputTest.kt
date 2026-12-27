// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import pl.gov.obywatel.android.ai.tts.domain.*

class ReaderInputTest {
    @Test fun onlyPlainTextAndEmptyShortcutAreAccepted() {
        assertEquals("",readerInput(OPEN_READER,null,"ignored"))
        assertNull(readerInput(Intent.ACTION_SEND,"image/png","plik"))
        assertNull(readerInput(Intent.ACTION_VIEW,"text/plain","tekst"))
        assertNull(readerInput(Intent.ACTION_SEND,"text/plain","  "))
        assertEquals("Łódź",readerInput(Intent.ACTION_PROCESS_TEXT,"text/plain","Łódź"))
    }
    @Test fun longShareRetainsTruncationNotice() {
        val value = "a".repeat(READING_INPUT_LIMIT_UTF16 - 1) + "🙂 koniec"
        val draft = limitReadingInput(requireNotNull(readerInput(Intent.ACTION_SEND,"text/plain",value)))
        assertTrue(draft.truncated)
        assertEquals(READING_INPUT_LIMIT_UTF16-1,draft.text.length)
    }
}
