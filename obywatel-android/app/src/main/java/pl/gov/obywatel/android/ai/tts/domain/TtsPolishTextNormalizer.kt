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
    private val standaloneIntegerPattern = Regex(
        "(?<![\\p{L}\\p{N}_.\\/:+-])(\\d{1,4})(?![\\p{L}\\p{N}_.\\/:+-]|,(?=\\d))"
    )
    private val numberFollowedByTokenPattern = Regex(
        """^\s+([\p{L}\p{M}µμ°][\p{L}\p{M}\p{N}_./-]{0,15})"""
    )
    private val addressContextPattern = Regex(
        """(?iu)\b(?:ul\.?|aleja|al\.?|pl\.?|os\.?|osiedle|rondo|rynek|szosa|droga)\s+(?:[\p{L}\p{M}][\p{L}\p{M}'’-]*\s+){0,4}$"""
    )
    private val shortCountNouns = setOf("dni", "lat", "rok", "lata", "raz", "razy")
    // Explicit feminine nouns only; unknown grammatical contexts keep the existing conservative rules.
    private val feminineCountNouns = setOf(
        "osoba", "osoby", "kobieta", "kobiety", "godzina", "godziny",
        "minuta", "minuty", "sekunda", "sekundy", "tabletka", "tabletki",
        "kapsułka", "kapsułki", "dawka", "dawki", "kropla", "krople",
        "łyżka", "łyżki", "szklanka", "szklanki", "strona", "strony",
        "grupa", "grupy", "jednostka", "jednostki"
    )
    // Explicit neuter count nouns whose singular/dual forms are unambiguous in nominative.
    private val neuterCountNouns = setOf(
        "badanie", "badania", "miejsce", "miejsca", "okno", "okna",
        "zalecenie", "zalecenia", "ćwiczenie", "ćwiczenia", "zdarzenie", "zdarzenia",
        "rozpoznanie", "rozpoznania", "świadczenie", "świadczenia",
        "pytanie", "pytania", "zadanie", "zadania", "urządzenie", "urządzenia"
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
        val unitNumberStarts = numericUnitPattern.findAll(source).map { it.range.first }.toSet()
        standaloneIntegerPattern.findAll(source).forEach { match ->
            if (shouldKeepIntegerAsNumeric(source, match, unitNumberStarts)) return@forEach
            val value = match.groupValues[1].toInt()
            replacements += Replacement(
                start = match.range.first,
                end = match.range.last + 1,
                tokenStart = match.range.first,
                spoken = spellCardinal(value, followingNoun(source, match))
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

    /**
     * Keep ambiguous numeric tokens intact when they are part of an address or
     * are followed by an unsupported short unit/identifier. A small explicit
     * count-noun allowlist preserves common natural-language cases such as
     * "5 dni" and "5 lat"; broader grammatical inflection is a separate stage.
     */
    private fun shouldKeepIntegerAsNumeric(
        source: String,
        match: MatchResult,
        unitNumberStarts: Set<Int>
    ): Boolean {
        val start = match.range.first
        if (start in unitNumberStarts) return true
        // The regex cannot start inside dotted decimals, but a comma is also a
        // Polish decimal separator and must protect its fractional digits.
        if (start >= 2 && source[start - 1] == ',' && source[start - 2].isDigit()) return true
        if (addressContextPattern.containsMatchIn(source.substring(0, start))) return true

        val suffix = source.substring(match.range.last + 1)
        val token = numberFollowedByTokenPattern.find(suffix)?.groupValues?.getOrNull(1)
            ?: return false
        val normalized = token.lowercase(Locale.ROOT)
        val multiCharacterUnitPrefixes = unitForms.keys.filter { it.length > 1 }
        if (multiCharacterUnitPrefixes.any(normalized::startsWith)) return true

        return normalized.length <= 3 &&
            normalized.all(Char::isLetter) &&
            normalized !in shortCountNouns
    }

    private fun followingNoun(source: String, match: MatchResult): String? {
        val suffix = source.substring(match.range.last + 1)
        return numberFollowedByTokenPattern.find(suffix)?.groupValues?.getOrNull(1)
            ?.lowercase(Locale.ROOT)
    }

    private fun spellCardinal(value: Int, followingNoun: String?): String {
        require(value in 0..9_999)
        if (value == 0) return "zero"
        if (followingNoun in neuterCountNouns) {
            if (value == 1) return "jedno"
            if (value == 2) return "dwa"
        }
        if (followingNoun in feminineCountNouns) {
            if (value == 1) return "jedna"
            if (value == 2) return "dwie"
        }

        val ones = listOf("", "jeden", "dwa", "trzy", "cztery", "pięć", "sześć", "siedem", "osiem", "dziewięć")
        val teens = listOf(
            "dziesięć", "jedenaście", "dwanaście", "trzynaście", "czternaście",
            "piętnaście", "szesnaście", "siedemnaście", "osiemnaście", "dziewiętnaście"
        )
        val tens = listOf("", "", "dwadzieścia", "trzydzieści", "czterdzieści",
            "pięćdziesiąt", "sześćdziesiąt", "siedemdziesiąt", "osiemdziesiąt", "dziewięćdziesiąt")
        val hundreds = listOf("", "sto", "dwieście", "trzysta", "czterysta",
            "pięćset", "sześćset", "siedemset", "osiemset", "dziewięćset")

        fun belowThousand(number: Int): String {
            val parts = ArrayList<String>()
            val hundred = number / 100
            val rest = number % 100
            if (hundred > 0) parts += hundreds[hundred]
            when {
                rest in 10..19 -> parts += teens[rest - 10]
                else -> {
                    val ten = rest / 10
                    val one = rest % 10
                    if (ten > 0) parts += tens[ten]
                    if (one > 0) parts += ones[one]
                }
            }
            return parts.joinToString(" ")
        }

        val thousands = value / 1_000
        val remainder = value % 1_000
        val parts = ArrayList<String>()
        if (thousands > 0) {
            when (thousands) {
                1 -> parts += "tysiąc"
                2 -> parts += "dwa tysiące"
                3 -> parts += "trzy tysiące"
                4 -> parts += "cztery tysiące"
                else -> parts += "${belowThousand(thousands)} tysięcy"
            }
        }
        if (remainder > 0) parts += belowThousand(remainder)
        return parts.joinToString(" ")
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
