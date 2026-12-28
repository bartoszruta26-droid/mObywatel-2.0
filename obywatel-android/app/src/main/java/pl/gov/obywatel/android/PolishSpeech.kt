// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.text.Normalizer
import java.time.LocalDate

// Polish grammatical patterns cross-checked against unicode-org/icu (rbnf/pl.txt)
// and savoirfairelinux/num2words (lang_PL.py). No changes to the source document.
internal object PolishSpeech {
    private val small = "zero jeden dwa trzy cztery pięć sześć siedem osiem dziewięć dziesięć jedenaście dwanaście trzynaście czternaście piętnaście szesnaście siedemnaście osiemnaście dziewiętnaście".split(" ")
    private val tens = "_ _ dwadzieścia trzydzieści czterdzieści pięćdziesiąt sześćdziesiąt siedemdziesiąt osiemdziesiąt dziewięćdziesiąt".split(" ")
    private val hundreds = "_ sto dwieście trzysta czterysta pięćset sześćset siedemset osiemset dziewięćset".split(" ")
    private val ord = "zerow pierwsz drug trzec czwart piąt szóst siódm ósm dziewiąt dziesiąt jedenast dwunast trzynast czternast piętnast szesnast siedemnast osiemnast dziewiętnast dwudziest".split(" ")
    private val months = "_ stycznia lutego marca kwietnia maja czerwca lipca sierpnia września października listopada grudnia".split(" ")
    private fun form(n: Int) = when {
        n == 1 -> 0
        n % 10 in 2..4 && n % 100 !in 12..14 -> 1
        else -> 2
    }
    internal fun number(n: Int, female: Boolean = false): String {
        if (female && n == 1) return "jedna"
        if (female && n == 2) return "dwie"
        if (n < 20) return small[n]
        val base = when {
            n >= 1000000 -> 1000000
            n >= 1000 -> 1000
            n >= 100 -> 100
            else -> 10
        }
        val count = n / base
        val head = when (base) {
            10 -> tens[count]
            100 -> hundreds[count]
            else -> {
                val forms = if (base == 1000) listOf("tysiąc","tysiące","tysięcy") else listOf("milion","miliony","milionów")
                (if (count == 1) "" else number(count) + " ") + forms[form(count)]
            }
        }
        val tail = n % base
        return if (tail == 0) head else head + " " + number(tail, female && tail != 1)
    }
    private fun ordinal(n: Int, ending: String): String {
        if (n > 20 && n % 10 != 0) return ordinal(n / 10 * 10, ending) + " " + ordinal(n % 10, ending)
        val root = when (n) {
            30 -> "trzydziest"
            40 -> "czterdziest"
            else -> if (n <= 20) ord[n] else tens[n / 10]
        }
        return root + (if ((n == 2 && ending != "a") || n == 3) "i" else "") + ending
    }
    private val units = mapOf(
        "µg" to "mikrogram mikrogramy mikrogramów mikrograma",
        "μg" to "mikrogram mikrogramy mikrogramów mikrograma",
        "mmol" to "milimol milimole milimoli milimola",
        "µmol" to "mikromol mikromole mikromoli mikromola",
        "μmol" to "mikromol mikromole mikromoli mikromola",
        "kPa" to "kilopaskal kilopaskale kilopaskali kilopaskala",
        "h" to "godzina godziny godzin godziny",
        "ms" to "milisekunda milisekundy milisekund milisekundy",
        "°" to "stopień stopnie stopni stopnia",
        "kg" to "kilogram kilogramy kilogramów kilograma",
        "g" to "gram gramy gramów grama", "mg" to "miligram miligramy miligramów miligrama",
        "ml" to "mililitr mililitry mililitrów mililitra", "l" to "litr litry litrów litra",
        "km" to "kilometr kilometry kilometrów kilometra", "m" to "metr metry metrów metra",
        "cm" to "centymetr centymetry centymetrów centymetra", "mm" to "milimetr milimetry milimetrów milimetra",
        "min" to "minuta minuty minut minuty", "s" to "sekunda sekundy sekund sekundy",
        "zł" to "złoty złote złotych złotego", "gr" to "grosz grosze groszy grosza",
        "Hz" to "herc herce herców herca", "kHz" to "kiloherc kiloherce kiloherców kiloherca",
        "°C" to "stopień stopnie stopni stopnia"
    ).mapValues { it.value.split(" ") }
    private val abbreviations = mapOf("np." to "na przykład", "m.in." to "między innymi",
        "tj." to "to jest", "tzn." to "to znaczy", "itd." to "i tak dalej", "itp." to "i tym podobne",
        "nr" to "numer", "dr" to "doktor", "prof." to "profesor",
        "NFZ" to "en ef zet", "EKG" to "e ka gie", "USG" to "u es gie", "RTG" to "er te gie")
    private val date = Regex("""(\d{1,2})\.(\d{1,2})\.(19\d\d|20\d\d)(?:[ \t]+r\.)?""")
    private val time = Regex("""(o[ \t]+)?(?:godz\.[ \t]*)?([01]?\d|2[0-3]):([0-5]\d)""")
    private val amount = Regex("""(-?)(\d{1,9})(?:,(\d+))?(?:[ \t]*(%|${units.keys.sortedByDescending { it.length }.joinToString("|")}))?""")
    private val pattern = Regex("""(?<![\p{L}\d_])(?:https?://\S+|\S{1,160}@\S+|${date.pattern}|${time.pattern}|\d+(?:\.\d+)+|${amount.pattern}|${abbreviations.keys.joinToString("|") { Regex.escape(it) }})(?![\p{L}\d_])""")

    private fun digits(s: String) = s.map { small[it - '0'] }.joinToString(" ")
    private fun speak(raw: String): String {
        date.matchEntire(raw)?.let {
            val (day, month, year) = it.destructured
            val y = year.toInt()
            if (runCatching { LocalDate.of(y, month.toInt(), day.toInt()) }.isFailure) return raw
            val yr = when (y) {
                2000 -> "dwutysięcznego"
                1900 -> "tysiąc dziewięćsetnego"
                else -> (if (y < 2000) "tysiąc dziewięćset " else "dwa tysiące ") + ordinal(y % 100, "ego")
            }
            return ordinal(day.toInt(), "ego") + " " + months[month.toInt()] + " " + yr + " roku"
        }
        time.matchEntire(raw)?.let {
            val (prep, hour, minute) = it.destructured
            val h = ordinal(hour.toInt(), if (prep.isEmpty()) "a" else "ej")
            val m = if (minute == "00") "" else " " + if (minute.startsWith("0")) digits(minute) else number(minute.toInt())
            return prep + h + m
        }
        amount.matchEntire(raw)?.let {
            val (sign, whole, fraction, unit) = it.destructured
            val n = whole.toInt()
            val prefix = if (sign.isEmpty()) "" else "minus "
            if (unit == "zł" && fraction.length == 2) {
                val gr = fraction.toInt()
                return prefix + number(n) + " " + units.getValue(unit)[form(n)] +
                    if (gr == 0) "" else " i " + number(gr) + " " + units.getValue("gr")[form(gr)]
            }
            val integer = if (whole.length > 1 && whole.startsWith("0")) digits(whole)
                else number(n, fraction.isEmpty() && unit in listOf("min","s","ms","h"))
            val decimal = if (fraction.isEmpty()) "" else " przecinek " + digits(fraction)
            val suffix = when (unit) {
                "" -> ""
                "%" -> " procent"
                else -> " " + units.getValue(unit)[if (fraction.isEmpty()) form(n) else 3] +
                    if (unit == "°C") " Celsjusza" else ""
            }
            return prefix + integer + decimal + suffix
        }
        return abbreviations[raw] ?: raw
    }
    fun prepare(text: String): String = pattern.replace(
        Normalizer.normalize(text, Normalizer.Form.NFC).replace('\u00a0',' ')
    ) { speak(it.value) }
}

internal fun checkVoiceLevel(samples: FloatArray) {
    var clipped = 0
    var energy = 0.0
    for (sample in samples) {
        check(sample.isFinite()) { "Uszkodzone nagranie" }
        if (kotlin.math.abs(sample) >= 0.999f) clipped++
        energy += sample.toDouble() * sample
    }
    check(energy > samples.size * 0.00001) { "Próbka jest zbyt cicha. Nagraj głos bliżej mikrofonu." }
    check(clipped * 100 < samples.size) { "Próbka jest przesterowana. Odsuń mikrofon i nagraj ponownie." }
}

// 24 kHz mono. Equal contribution, bounded gain and short fades at every join.
internal fun joinReferences(clips: List<FloatArray>): FloatArray {
    require(clips.size in 1..3)
    val length = minOf(240000 / clips.size, clips.minOf { it.size })
    require(length >= 72000) { "Każde nagranie musi zawierać co najmniej 3 sekundy po obróbce" }
    val result = FloatArray(length * clips.size)
    clips.forEachIndexed { index, clip ->
        val part = clip.copyOf(length)
        checkVoiceLevel(part)
        val rms = kotlin.math.sqrt(part.sumOf { it.toDouble() * it } / length)
        val peak = part.maxOf { kotlin.math.abs(it) }
        val gain = minOf((0.08 / rms).toFloat(), 3f, .95f / peak)
        for (i in part.indices) {
            val fade = minOf(i, length - 1 - i, 240) / 240f
            result[index * length + i] = part[i] * gain * fade
        }
    }
    return result
}
