// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

import java.net.URI
import java.util.Locale

internal enum class UnDocumentLanguage(val path: String) {
    ARABIC("ar"), CHINESE("zh"), ENGLISH("en"), FRENCH("fr"), RUSSIAN("ru"), SPANISH("es")
}

/** A conservative subset of document symbols, not an official existence check.
 * Input is never treated as an arbitrary URL. */
internal data class OdsDocumentReference private constructor(val symbol: String, val language: UnDocumentLanguage) {
    val officialLink: URI get() = URI("https", "docs.un.org", "/" + language.path + "/" + symbol, null)

    companion object {
        private val pattern = Regex("[A-Z0-9][A-Z0-9.-]*(/[A-Z0-9][A-Z0-9.-]*){1,15}")
        fun parse(input: String, language: UnDocumentLanguage = UnDocumentLanguage.ENGLISH): OdsDocumentReference? {
            val symbol = input.trim().uppercase(Locale.ROOT)
            if (symbol.length !in 3..120 || !pattern.matches(symbol)) return null
            return OdsDocumentReference(symbol, language)
        }
    }
}
