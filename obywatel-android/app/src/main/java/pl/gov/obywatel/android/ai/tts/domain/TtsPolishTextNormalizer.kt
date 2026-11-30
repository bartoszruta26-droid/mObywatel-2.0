// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import java.math.BigInteger
import java.util.Locale

data class TtsTextSourceMapping(
    val outputStartUtf16: Int, val outputEndUtf16: Int,
    val sourceStartUtf16: Int, val sourceEndUtf16: Int
) {
    init {
        require(outputStartUtf16 >= 0 && outputEndUtf16 > outputStartUtf16)
        require(sourceStartUtf16 >= 0 && sourceEndUtf16 > sourceStartUtf16)
    }
}

data class TtsTextNormalizationResult(
    val text: String, val sourceLengthUtf16: Int, val mappings: List<TtsTextSourceMapping>
) {
    init {
        require(sourceLengthUtf16 >= 0)
        require(text.isEmpty() == mappings.isEmpty())
        require(text.isEmpty() == (sourceLengthUtf16 == 0))
        var previousOutputEnd = 0
        var previousSourceEnd = 0
        for (mapping in mappings) {
            require(mapping.outputStartUtf16 == previousOutputEnd)
            require(mapping.outputEndUtf16 <= text.length)
            require(mapping.sourceStartUtf16 == previousSourceEnd)
            require(mapping.sourceEndUtf16 <= sourceLengthUtf16)
            previousOutputEnd = mapping.outputEndUtf16
            previousSourceEnd = mapping.sourceEndUtf16
        }
        require(previousOutputEnd == text.length)
        require(previousSourceEnd == sourceLengthUtf16)
    }

    fun sourceRangeForOutput(startUtf16: Int, endUtf16: Int): IntRange {
        require(startUtf16 >= 0 && endUtf16 > startUtf16 && endUtf16 <= text.length)
        val touched = mappings.filter {
            it.outputStartUtf16 < endUtf16 && it.outputEndUtf16 > startUtf16
        }
        require(touched.isNotEmpty())
        return touched.minOf { it.sourceStartUtf16 } until touched.maxOf { it.sourceEndUtf16 }
    }
}

object TtsPolishTextNormalizer {
    private data class Rule(val token: String, val spoken: String)
    private data class Replacement(
        val start: Int, val end: Int, val tokenStart: Int,
        val spoken: String, val unchangedPrefixEnd: Int = start
    )
    private data class UnitForms(
        val singular: String, val plural: String,
        val genitivePlural: String, val genitiveSingular: String = singular
    )

    private val rules = listOf(
        Rule("m.in.", "między innymi"), Rule("tzn.", "to znaczy"),
        Rule("itd.", "i tak dalej"), Rule("itp.", "i tym podobne"),
        Rule("np.", "na przykład"), Rule("tj.", "to jest")
    )
    private val abbreviationPattern = Regex(
        "(?iu)(?<![\\p{L}\\p{N}])(?:m\\.in\\.|tzn\\.|itd\\.|itp\\.|np\\.|tj\\.)(?![\\p{L}\\p{N}])"
    )
    private val numericUnitPattern = Regex(
        "(?iu)(?<![\\p{L}\\p{N}])(\\d+(?:[,.]\\d+)?)(\\s*)(mmhg|µg|μg|mcg|mg|kg|ml|cm|mm|g|l|°c)(?![\\p{L}\\p{N}_])"
    )
    private val unitForms = mapOf(
        "mg" to UnitForms("miligram", "miligramy", "miligramów", "miligramu"),
        "mcg" to UnitForms("mikrogram", "mikrogramy", "mikrogramów", "mikrogramu"),
        "µg" to UnitForms("mikrogram", "mikrogramy", "mikrogramów", "mikrogramu"),
        "μg" to UnitForms("mikrogram", "mikrogramy", "mikrogramów", "mikrogramu"),
        "g" to UnitForms("gram", "gramy", "gramów", "grama"),
        "kg" to UnitForms("kilogram", "kilogramy", "kilogramów", "kilograma"),
        "ml" to UnitForms("mililitr", "mililitry", "mililitrów", "mililitra"),
        "l" to UnitForms("litr", "litry", "litrów", "litra"),
        "cm" to UnitForms("centymetr", "centymetry", "centymetrów", "centymetra"),
        "mm" to UnitForms("milimetr", "milimetry", "milimetrów", "milimetra"),
        "mmhg" to UnitForms("milimetr słupa rtęci", "milimetry słupa rtęci",
            "milimetrów słupa rtęci", "milimetra słupa rtęci"),
        "°c" to UnitForms("stopień Celsjusza", "stopnie Celsjusza",
            "stopni Celsjusza", "stopnia Celsjusza")
    )

    fun normalize(source: String): TtsTextNormalizationResult {
        validateUtf16(source)
        if (source.isEmpty()) return TtsTextNormalizationResult("", 0, emptyList())

        val replacements = ArrayList<Replacement>()
        abbreviationPattern.findAll(source).forEach { match ->
            val original = match.value
            val rule = rules.first { it.token.equals(original, ignoreCase = true) }
            replacements += Replacement(match.range.first, match.range.last + 1,
                match.range.first, applySourceCasing(original, rule.spoken))
        }
        numericUnitPattern.findAll(source).forEach { match ->
            val number = match.groupValues[1]
            val unit = match.groupValues[3]
            val unitRange = match.groups[3]!!.range
            val forms = unitForms.getValue(unit.lowercase(Locale.ROOT))
            replacements += Replacement(
                start = match.range.first,
                end = match.range.last + 1,
                tokenStart = unitRange.first,
                spoken = inflectUnit(number, forms),
                unchangedPrefixEnd = unitRange.first
            )
        }

        val output = StringBuilder(source.length)
        val mappings = ArrayList<TtsTextSourceMapping>()
        fun appendMapped(value: String, sourceStart: Int, sourceEnd: Int) {
            if (value.isEmpty()) return
            val outputStart = output.length
            output.append(value)
            mappings += TtsTextSourceMapping(outputStart, output.length, sourceStart, sourceEnd)
        }

        var sourceCursor = 0
        replacements.sortedBy { it.start }.forEach { replacement ->
            if (replacement.start < sourceCursor) return@forEach
            if (replacement.start > sourceCursor) {
                appendMapped(source.substring(sourceCursor, replacement.start),
                    sourceCursor, replacement.start)
            }
            if (replacement.unchangedPrefixEnd > replacement.start) {
                appendMapped(source.substring(replacement.start, replacement.unchangedPrefixEnd),
                    replacement.start, replacement.unchangedPrefixEnd)
            }
            appendMapped(replacement.spoken, replacement.tokenStart, replacement.end)
            sourceCursor = replacement.end
        }
        if (sourceCursor < source.length) {
            appendMapped(source.substring(sourceCursor), sourceCursor, source.length)
        }
        return TtsTextNormalizationResult(output.toString(), source.length, mappings)
    }

    private fun inflectUnit(number: String, forms: UnitForms): String {
        if (number.contains(',') || number.contains('.')) return forms.genitiveSingular
        val value = number.toBigIntegerOrNull() ?: return forms.genitivePlural
        val lastTwo = value.mod(BigInteger.valueOf(100)).toInt()
        val last = value.mod(BigInteger.TEN).toInt()
        return when {
            value == BigInteger.ONE -> forms.singular
            lastTwo in 12..14 -> forms.genitivePlural
            last in 2..4 -> forms.plural
            else -> forms.genitivePlural
        }
    }

    private fun applySourceCasing(original: String, replacement: String): String {
        val letters = original.filter { it.isLetter() }
        if (letters.isNotEmpty() && letters == letters.uppercase(Locale.ROOT)) {
            return replacement.uppercase(Locale.ROOT)
        }
        if (original.firstOrNull()?.isUpperCase() == true) {
            return replacement.substring(0, 1).uppercase(Locale.ROOT) + replacement.substring(1)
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
