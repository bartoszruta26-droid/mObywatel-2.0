// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2

package pl.gov.obywatel.android.integration.international.publicresources

/** Session-only references. No personal notes, sync or persistent history. */
internal class OdsSessionBookmarks private constructor(val entries: List<OdsDocumentReference>) {
    fun add(symbol: String, language: UnDocumentLanguage): OdsSessionBookmarks {
        val reference = OdsDocumentReference.parse(symbol, language) ?: return this
        if (entries.any { it.symbol == reference.symbol && it.language == reference.language } || entries.size >= MAX_BOOKMARKS) return this
        return OdsSessionBookmarks(entries + reference)
    }
    fun remove(reference: OdsDocumentReference): OdsSessionBookmarks =
        OdsSessionBookmarks(entries.filterNot { it == reference })
    fun clear(): OdsSessionBookmarks = empty()

    companion object {
        const val MAX_BOOKMARKS = 50
        fun empty(): OdsSessionBookmarks = OdsSessionBookmarks(emptyList())
    }
}
