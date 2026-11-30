// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import java.util.Locale

/** Maps a half-open range in normalized output back to its exact source range. */
data class TtsTextSourceMapping(
    val outputStartUtf16: Int,
    val outputEndUtf16: Int,
    val sourceStartUtf16: Int,
    val sourceEndUtf16: Int
) {
    init {
        require(outputStartUtf16 >= 0 && outputEndUtf16 > outputStartUtf16)
        require(sourceStartUtf16 >= 0 && sourceEndUtf16 > sourceStartUtf16)
    }
}

/**
 * Text prepared for speech together with provenance mappings.
 *
 * A replacement maps its complete output phrase to the abbreviation's complete
 * source range. Unchanged runs retain one-to-one UTF-16 offsets. This is a
 * pronunciation aid, not a grammar engine or a legal/medical terminology engine.
 */
data class TtsTextNormalizationResult(
    val text: String,
    val sourceLengthUtf16: Int,
    val mappings: List<TtsTextSourceMapping>
) {
    init {
        require(sourceLengthUtf16 >= 0)
        require(text.isEmpty() == mappings.isEmpty())
        require(text.isEmpty() == (sourceLengthUtf16 == 0))
        var previousOutputEnd = 0
        var previousSourceEnd = 0
        for (mapping in mappings) {
            require(mapping.outputStartUtf16 == previousOutputEnd) {
                "Mapowania muszą pokrywać wynik bez luk i nakładania."
            }
            require(mapping.outputEndUtf16 <= text.length)
            require(mapping.sourceStartUtf16 == previousSourceEnd) {
                "Mapowania źródłowe muszą zachowywać kolejność i pełne pokrycie tekstu."
            }
            require(mapping.sourceEndUtf16 <= sourceLengthUtf16)
            previousOutputEnd = mapping.outputEndUtf16
            previousSourceEnd = mapping.sourceEndUtf16
        }
        require(previousOutputEnd == text.length) {
            "Mapowania muszą obejmować cały tekst wynikowy."
        }
        require(previousSourceEnd == sourceLengthUtf16) {
            "Mapowania muszą obejmować cały tekst źródłowy."
        }
    }

    /** Returns the source range covering an output range, including expanded phrases. */
    fun sourceRangeForOutput(startUtf16: Int, endUtf16: Int): IntRange {
        require(startUtf16 >= 0 && endUtf16 > startUtf16 && endUtf16 <= text.length)
        val touched = mappings.filter {
            it.outputStartUtf16 < endUtf16 && it.outputEndUtf16 > startUtf16
        }
        require(touched.isNotEmpty())
        return touched.minOf { it.sourceStartUtf16 } until touched.maxOf { it.sourceEndUtf16 }
    }
}

/**
 * Conservative, deterministic Polish abbreviation expansion.
 *
 * Only a small allow-list of context-independent abbreviations is expanded.
 * Unknown abbreviations, names, numbers, dates, units and domain-specific
 * notation are preserved verbatim. No network, locale-dependent model or
 * grammatical guessing is used.
 */
object TtsPolishTextNormalizer {
    private data class Rule(val token: String, val spoken: String)

    private val rules = listOf(
        Rule("m.in.", "między innymi"),
        Rule("tzn.", "to znaczy"),
        Rule("itd.", "i tak dalej"),
        Rule("itp.", "i tym podobne"),
        Rule("np.", "na przykład"),
        Rule("tj.", "to jest")
    )

    private val abbreviationPattern = Regex(
        "(?iu)(?<![\\p{L}\\p{N}])(?:m\\.in\\.|tzn\\.|itd\\.|itp\\.|np\\.|tj\\.)(?![\\p{L}\\p{N}])"
    )

    fun normalize(source: String): TtsTextNormalizationResult {
        validateUtf16(source)
        if (source.isEmpty()) return TtsTextNormalizationResult("", 0, emptyList())

        val output = StringBuilder(source.length)
        val mappings = ArrayList<TtsTextSourceMapping>()
        var sourceCursor = 0

        fun appendMapped(value: String, sourceStart: Int, sourceEnd: Int) {
            if (value.isEmpty()) return
            val outputStart = output.length
            output.append(value)
            mappings += TtsTextSourceMapping(
                outputStartUtf16 = outputStart,
                outputEndUtf16 = output.length,
                sourceStartUtf16 = sourceStart,
                sourceEndUtf16 = sourceEnd
            )
        }

        abbreviationPattern.findAll(source).forEach { match ->
            if (match.range.first < sourceCursor) return@forEach
            if (match.range.first > sourceCursor) {
                appendMapped(source.substring(sourceCursor, match.range.first), sourceCursor, match.range.first)
            }
            val original = match.value
            val rule = rules.first { it.token.equals(original, ignoreCase = true) }
            appendMapped(applySourceCasing(original, rule.spoken), match.range.first, match.range.last + 1)
            sourceCursor = match.range.last + 1
        }

        if (sourceCursor < source.length) {
            appendMapped(source.substring(sourceCursor), sourceCursor, source.length)
        }
        return TtsTextNormalizationResult(output.toString(), source.length, mappings)
    }

    private fun applySourceCasing(original: String, replacement: String): String {
        val letters = original.filter { it.isLetter() }
        if (letters.isNotEmpty() && letters == letters.uppercase(Locale.ROOT)) {
            return replacement.uppercase(Locale.ROOT)
        }
        if (original.firstOrNull()?.isUpperCase() == true) {
            val first = replacement.substring(0, 1).uppercase(Locale.ROOT)
            return first + replacement.substring(1)
        }
        return replacement
    }

    private fun validateUtf16(value: String) {
        var index = 0
        while (index < value.length) {
            val character = value[index]
            when {
                Character.isHighSurrogate(character) -> {
                    require(index + 1 < value.length && Character.isLowSurrogate(value[index + 1])) {
                        "Tekst zawiera nieprawidłową parę surogatów UTF-16."
                    }
                    index += 2
                }
                Character.isLowSurrogate(character) ->
                    throw IllegalArgumentException("Tekst zawiera osamotniony surogat UTF-16.")
                else -> index++
            }
        }
    }
}
