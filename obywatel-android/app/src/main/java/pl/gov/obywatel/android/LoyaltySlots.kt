// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

private fun String.belongsToCard(n: Int): Boolean {
    val prefix = "loyalty$n"
    return startsWith(prefix) && getOrNull(prefix.length)?.isLetter() == true
}

internal fun loyaltySize(fields: Map<String, String>): Int {
    val last = (25 downTo 1).firstOrNull { n -> fields.any { (key, value) ->
        key.belongsToCard(n) && value.isNotBlank()
    } } ?: 1
    return maxOf(last, fields["loyaltyCardCount"]?.toIntOrNull() ?: 1).coerceAtMost(25)
}

internal fun removeLoyaltyCard(fields: MutableMap<String, String>, slot: Int, count: Int): Int {
    require(count in 1..25 && slot in 1..count)
    for (n in slot..count) {
        fields.keys.filter { it.belongsToCard(n) }.forEach { fields.remove(it) }
        if (n < count) {
            val next = "loyalty${n + 1}"
            fields.filterKeys { it.belongsToCard(n + 1) }.forEach { (key, value) ->
                fields["loyalty$n" + key.removePrefix(next)] = value
            }
        }
    }
    val size = maxOf(1, count - 1)
    fields["loyaltyCardCount"] = size.toString()
    return size
}
