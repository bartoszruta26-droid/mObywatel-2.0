// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AndroidHubTest {
    @Test fun selectionMustBeExplicitForNfc() {
        assertEquals("", hubSelection("sekret", 1, 1))
        assertEquals("dom", hubSelection("a dom!", 5, 2))
    }
    @Test fun splitSpeechWithoutBreakingEmoji() {
        val chunks = hubChunks("ab😀cd", 3)
        assertEquals(listOf("ab", "😀c", "d"), chunks)
    }
    @Test fun readTextTagsWithoutLanguagePrefix() {
        assertEquals("Łódź", ndefText(byteArrayOf(2) + "plŁódź".toByteArray()))
        assertThrows(IllegalArgumentException::class.java) { ndefText(byteArrayOf(3, 1)) }
    }
}
