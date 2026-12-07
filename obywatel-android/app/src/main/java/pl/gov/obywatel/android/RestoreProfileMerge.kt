// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

private val profileFieldKeyPattern = Regex("[A-Za-z0-9_-]{1,64}")

internal fun isValidProfileFieldKey(key: String): Boolean = profileFieldKeyPattern.matches(key)

/** Pure preflight: neither input map is mutated, and explicit conflicts fail before disk writes. */
internal fun mergeProfileForRestore(current: Map<String, String>, incoming: Map<String, String>): Map<String, String> {
    val merged = current.toMutableMap().apply { putAll(incoming) }
    require(merged.keys.all(::isValidProfileFieldKey)) { "Nieprawidłowa nazwa pola profilu." }
    PersonalDataPropagation.apply(merged)
    require(incoming.all { (key, value) -> merged[key] == value }) {
        "Archiwum zawiera niespójne pola profilu. Nie rozpoczęto zapisu."
    }
    return merged.toMap()
}
