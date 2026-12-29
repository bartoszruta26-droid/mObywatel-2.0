// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.text.Normalizer

// The pinned multilingual ONNX graph has 2352 text rows. Its tokenizer
// also lists composed letters (e.g. ń = 2365). Speech and control IDs
// are injected separately by the template and do not use this table.
internal fun chatterTextIds(text: String, language: String, rank: Map<String, Int>,
                            lookup: (String) -> Long?): MutableList<Long> {
    require(language in listOf("pl", "en", "ru"))
    val ids = mutableListOf<Long>()
    val unknown = requireNotNull(lookup("[UNK]")?.takeIf { it in 0L..2351L })
    fun emit(token: String) {
        ids.add(lookup(token)?.takeIf { it in 0L..2351L } ?: unknown)
    }
    emit("[$language]")
    val normalized = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFKD)
        .replace("€", if (language == "ru") " евро " else " euro ")
    normalized.trim().split(Regex("\\s+")).forEachIndexed { i, word ->
        if (i > 0) emit("[SPACE]")
        val chars = word.map { it.toString() }.toMutableList()
        while (chars.size > 1) {
            val index = (0 until chars.lastIndex).minByOrNull {
                rank[chars[it]+" "+chars[it+1]] ?: Int.MAX_VALUE
            } ?: break
            if (chars[index]+" "+chars[index+1] !in rank) break
            chars[index] = chars[index] + chars.removeAt(index+1)
        }
        chars.forEach { emit(it) }
    }
    return ids
}
