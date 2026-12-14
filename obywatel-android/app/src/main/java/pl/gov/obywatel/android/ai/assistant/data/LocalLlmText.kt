// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

/** Strict UTF-16 validation before encoding text for the local native runtime. */
internal fun isValidLocalLlmText(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val ch = text[i++]
        if (ch == '\u0000') return false
        if (ch.isHighSurrogate()) {
            if (i >= text.length || !text[i++].isLowSurrogate()) return false
        } else if (ch.isLowSurrogate()) return false
    }
    return true
}
