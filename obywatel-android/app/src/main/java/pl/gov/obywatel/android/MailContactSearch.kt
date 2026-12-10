// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.text.Normalizer

private fun foldContactSearch(text: String): String {
    val normalized = if (text.all { it.code < 128 }) text else Normalizer.normalize(text, Normalizer.Form.NFC)
    if (normalized.none { it in "ąćęłńóśźżĄĆĘŁŃÓŚŹŻ" }) return normalized
    return buildString(normalized.length) {
        normalized.forEach { ch -> append(when (ch) {
            'ą', 'Ą' -> 'a'; 'ć', 'Ć' -> 'c'; 'ę', 'Ę' -> 'e'; 'ł', 'Ł' -> 'l'
            'ń', 'Ń' -> 'n'; 'ó', 'Ó' -> 'o'; 'ś', 'Ś' -> 's'; 'ź', 'Ź', 'ż', 'Ż' -> 'z'
            else -> ch
        }) }
    }
}

internal fun matchesContactSearch(text: String, query: String): Boolean =
    foldContactSearch(text).contains(foldContactSearch(query.trim()), ignoreCase = true)
