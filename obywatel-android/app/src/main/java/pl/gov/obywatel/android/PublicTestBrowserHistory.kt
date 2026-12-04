// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Session-only navigation for the allowlisted public test pages. */
internal class PublicTestBrowserHistory(private val maxEntries: Int = 16) {
    init { require(maxEntries in 1..64) }
    private val entries = mutableListOf<String>()
    private var index = -1
    val current: String? get() = entries.getOrNull(index)
    val canBack: Boolean get() = index > 0
    val canForward: Boolean get() = index >= 0 && index < entries.lastIndex
    val size: Int get() = entries.size

    fun open(url: String): String? {
        val canonical = PublicTestBrowserPolicy.normalize(url) ?: return null
        if (canonical == current) return canonical
        while (entries.lastIndex > index) entries.removeAt(entries.lastIndex)
        entries.add(canonical)
        if (entries.size > maxEntries) entries.removeAt(0)
        index = entries.lastIndex
        return canonical
    }

    fun back(): String? {
        if (!canBack) return null
        index--
        return current
    }

    fun forward(): String? {
        if (!canForward) return null
        index++
        return current
    }
}
