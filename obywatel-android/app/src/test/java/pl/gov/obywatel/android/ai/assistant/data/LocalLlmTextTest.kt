// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import org.junit.Assert.*
import org.junit.Test

class LocalLlmTextTest {
    @Test fun acceptsValidUnicodeAndEmptyTextAtEncodingBoundary() {
        for (text in listOf("", "Zażółć gęślą jaźń", "\uD83D\uDE00", "\uD800\uDC00", "\uDBFF\uDFFF", "a\nb")) {
            assertTrue(isValidLocalLlmText(text))
        }
    }

    @Test fun rejectsNullAndUnpairedSurrogatesAtEveryPosition() {
        for (text in listOf("\u0000", "a\u0000b", "\uD800", "\uDC00", "\uD800x",
            "x\uDC00", "\uDC00\uD800", "\uD800\uD800\uDC00", "\uD800\uDC00\uDC00")) {
            assertFalse(isValidLocalLlmText(text))
        }
    }
}
