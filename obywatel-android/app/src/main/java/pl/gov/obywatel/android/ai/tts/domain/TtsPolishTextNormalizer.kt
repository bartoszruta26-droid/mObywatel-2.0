// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import java.util.Locale

data class TtsTextSourceMapping(
    val outputStartUtf16: Int, val outputEndUtf16: Int,
    val sourceStartUtf16: Int, val sourceEndUtf16: Int,
    /** True only when output and source offsets correspond one-to-one. */
    val preservesOffsets: Boolean = false
) {
    init {
        require(outputStartUtf16 >= 0 && outputEndUtf16 > outputStartUtf16)
        require(sourceStartUtf16 >= 0 && sourceEndUtf16 > sourceStartUtf16)
        require(!preservesOffsets || outputEndUtf16 - outputStartUtf16 == sourceEndUtf16 - sourceStartUtf16)
    }
}

data class TtsTextNormalizationResult(
    val text: String,
    val sourceLengthUtf16: Int,
    val mappings: List<TtsTextSourceMapping>,
    val prosodyPlan: TtsProsodyPlan = TtsProsodyPlan.EMPTY
) {
    init {
        require(sourceLengthUtf16 >= 0)
        require(prosodyPlan.normalizedTextLengthUtf16 == text.length)
        require(prosodyPlan.sourceLengthUtf16 == sourceLengthUtf16)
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
        require(isUtf16CodePointBoundary(startUtf16) && isUtf16CodePointBoundary(endUtf16)) {
            "Zakres wyjściowy nie może dzielić pary surogatów UTF-16."
        }
        val touched = mappings.filter {
            it.outputStartUtf16 < endUtf16 && it.outputEndUtf16 > startUtf16
        }
        require(touched.isNotEmpty())
        val sourceRanges = touched.map { mapping ->
            val overlapStart = maxOf(startUtf16, mapping.outputStartUtf16)
            val overlapEnd = minOf(endUtf16, mapping.outputEndUtf16)
            if (mapping.preservesOffsets) {
                (mapping.sourceStartUtf16 + overlapStart - mapping.outputStartUtf16) to
                    (mapping.sourceStartUtf16 + overlapEnd - mapping.outputStartUtf16)
            } else {
                mapping.sourceStartUtf16 to mapping.sourceEndUtf16
            }
        }
        return sourceRanges.minOf { it.first } until sourceRanges.maxOf { it.second }
    }

    private fun isUtf16CodePointBoundary(offset: Int): Boolean {
        if (offset == 0 || offset == text.length) return true
        return !(Character.isHighSurrogate(text[offset - 1]) &&
            Character.isLowSurrogate(text[offset]))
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
    private data class CompoundUnitForms(
        val numerator: UnitForms,
        val denominator: String
    )

    private val rules = listOf(
        Rule("m.in.", "między innymi"), Rule("tzn.", "to znaczy"),
        Rule("itd.", "i tak dalej"), Rule("itp.", "i tym podobne"),
        Rule("np.", "na przykład"), Rule("tj.", "to jest")
    )
    private val abbreviationPattern = Regex(
        "(?iu)(?<![\\p{L}\\p{N}_])(?:m\\.in\\.|tzn\\.|itd\\.|itp\\.|np\\.|tj\\.)(?![\\p{L}\\p{N}_])"
    )
    private val numericUnitPattern = Regex(
        "(?iu)(?<![\\p{L}\\p{N}_])(\\d+(?:[,.]\\d+)?)(\\s*)(mmhg|µg|μg|mcg|mg|kg|ml|cm|mm|g|l|°c)(?![\\p{L}\\p{N}_])"
    )
    // Exact whitelist only: unknown or longer slash-based units are left intact.
    private val numericCompoundUnitPattern = Regex(
        "(?iu)(?<![\\p{L}\\p{N}_])(\\d+(?:[,.]\\d+)?)(\\s*)(mg\\s*/\\s*kg\\s*/\\s*dobę|mg\\s*/\\s*kg|mg\\s*/\\s*dl|ml\\s*/\\s*h|mmol\\s*/\\s*l|(?:µmol|μmol|umol)\\s*/\\s*l|ng\\s*/\\s*ml|meq\\s*/\\s*l|iu\\s*/\\s*ml|u\\s*/\\s*l)(?![\\p{L}\\p{N}_/\\-])"
    )
    private val groupedNumberPattern = Regex("""(?<![\p{L}\p{N}_.,])\d{1,3}(?: \d{3})+(?:[,.]\d+)?(?!\d)""")
    private val digitGroupPattern = Regex("""\d+""")
    private val standaloneIntegerPattern = Regex(
        "(?<![\\p{L}\\p{N}_.\\/:+−-])(\\d{1,4})(?![\\p{L}\\p{N}_.\\/:+−-]|,(?=\\d))"
    )
    private val ratioUnitContextPattern = Regex("""(?iu)\d{1,5}\s*/\s*$""")
    private val rangeUnitContextPattern = Regex("""(?iu)\d{1,5}\s*[-–—]\s*$""")
    private val dashBeforeUpperBound = Regex("""\s*[-–—]\s*(?=\d)""")
    private val rangeAfterNumberPattern = Regex("""(?iu)^\s*[-–—]\s*\d""")
    private val textualRangeStartContextPattern = Regex("""(?iu)\b(?:od|między)\s*$""")
    private val textualRangeAfterStartPattern = Regex(
        """(?iu)^\s+(?:do|a)\s+\d{1,5}(?:[,.]\d+)?(?!\d)"""
    )
    private val textualRangeContinuationContextPattern = Regex(
        """(?iu)\b(?:od\s+\d{1,5}(?:[,.]\d+)?(?:\s*(?:(?:mg\s*/\s*kg\s*/\s*dobę|mg\s*/\s*kg|mg\s*/\s*dl|ml\s*/\s*h|mmol\s*/\s*l|(?:µmol|μmol|umol)\s*/\s*l|ng\s*/\s*ml|meq\s*/\s*l|iu\s*/\s*ml|u\s*/\s*l)|mmhg|µg|μg|mcg|mg|kg|ml|cm|mm|g|l|°c))?\s+do|między\s+\d{1,5}(?:[,.]\d+)?(?:\s*(?:(?:mg\s*/\s*kg\s*/\s*dobę|mg\s*/\s*kg|mg\s*/\s*dl|ml\s*/\s*h|mmol\s*/\s*l|(?:µmol|μmol|umol)\s*/\s*l|ng\s*/\s*ml|meq\s*/\s*l|iu\s*/\s*ml|u\s*/\s*l)|mmhg|µg|μg|mcg|mg|kg|ml|cm|mm|g|l|°c))?\s+a)\s*$"""
    )
    private val compoundUnitSuffixPattern = Regex("""(?iu)^\s*/\s*[\p{L}\p{N}µμ]+""")
    private val monthNameForms = setOf(
        "stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca",
        "lipca", "sierpnia", "września", "października", "listopada", "grudnia",
        "styczeń", "luty", "marzec", "kwiecień", "maj", "czerwiec",
        "lipiec", "sierpień", "wrzesień", "październik", "listopad", "grudzień"
    )
    private val monthBeforeYearPattern = Regex(
        """(?iu)\b(?:stycznia|lutego|marca|kwietnia|maja|czerwca|lipca|sierpnia|września|października|listopada|grudnia|styczeń|luty|marzec|kwiecień|maj|czerwiec|lipiec|sierpień|wrzesień|październik|listopad|grudzień)[,\s]+$"""
    )
    private val datePrefixContextPattern = Regex(
        """(?iu)\b(?:data(?:\s+(?:urodzenia|wizyty))?|dnia|dn\.?|z\s+dnia|w\s+dniu|dzień|dzien|rok|roku|miesiąc|miesiac|termin(?:\s+wizyty)?)\s*[:.]?\s*$"""
    )
    private val labelledDateOrdinalPrefixContextPattern = Regex(
        """(?iu)\b(?:data(?:\s+(?:urodzenia|wizyty))?|dnia|dn\.?|z\s+dnia|w\s+dniu|dzień|dzien|termin(?:\s+wizyty)?)\s*[:.]?\s*$"""
    )
    // Only labelled dates with an explicit Polish genitive month are expanded.
    // The year remains numeric; invalid calendar dates remain untouched.
    private val dateMonthAfterDayPattern = Regex(
        """(?iu)^\s+(stycznia|lutego|marca|kwietnia|maja|czerwca|lipca|sierpnia|września|października|listopada|grudnia)(?![\p{L}])(?:[,\s]+([0-9]+)(?![\p{L}\p{N}]))?"""
    )
    // Polish dotted dates are expanded only after an explicit date label.
    private val numericLabeledDatePattern = Regex(
        """(?iu)(?<![\p{L}\p{N}])([0-9]{1,2})\.([0-9]{1,2})\.([0-9]{4})(?![\p{L}\p{M}\p{N}_/]|[.,:+−-][0-9])"""
    )
    private val dateMonthGenitiveByNumber = listOf(
        "", "stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca",
        "lipca", "sierpnia", "września", "października", "listopada", "grudnia"
    )
    private val dateMonthMaximumDays = mapOf(
        "stycznia" to 31, "lutego" to 29, "marca" to 31, "kwietnia" to 30,
        "maja" to 31, "czerwca" to 30, "lipca" to 31, "sierpnia" to 31,
        "września" to 30, "października" to 31, "listopada" to 30, "grudnia" to 31
    )
    private val dateOrdinalUnderTwenty = listOf(
        "", "pierwszego", "drugiego", "trzeciego", "czwartego", "piątego",
        "szóstego", "siódmego", "ósmego", "dziewiątego", "dziesiątego",
        "jedenastego", "dwunastego", "trzynastego", "czternastego",
        "piętnastego", "szesnastego", "siedemnastego", "osiemnastego",
        "dziewiętnastego"
    )
    private val timeHourNominative = listOf(
        "", "pierwsza", "druga", "trzecia", "czwarta", "piąta", "szósta",
        "siódma", "ósma", "dziewiąta", "dziesiąta", "jedenasta", "dwunasta",
        "trzynasta", "czternasta", "piętnasta", "szesnasta", "siedemnasta",
        "osiemnasta", "dziewiętnasta", "dwudziesta", "dwudziesta pierwsza",
        "dwudziesta druga", "dwudziesta trzecia"
    )
    private val timeHourLocative = listOf(
        "", "pierwszej", "drugiej", "trzeciej", "czwartej", "piątej", "szóstej",
        "siódmej", "ósmej", "dziewiątej", "dziesiątej", "jedenastej", "dwunastej",
        "trzynastej", "czternastej", "piętnastej", "szesnastej", "siedemnastej",
        "osiemnastej", "dziewiętnastej", "dwudziestej", "dwudziestej pierwszej",
        "dwudziestej drugiej", "dwudziestej trzeciej"
    )
    private val dateSuffixContextPattern = Regex(
        """(?iu)^\s*(?:dzień|dzien|dnia|dn\.?)(?=\s|[.,;:]|$)"""
    )
    private val timePrefixContextPattern = Regex(
        """(?iu)\b(?:godz\.?|godzina|godzinie)\s*[:.]?\s*$"""
    )
    // Expand only canonical 24-hour times after an explicit Polish hour label.
    private val numericLabeledTimePattern = Regex(
        """(?iu)(?<![\p{L}\p{N}])((?:[01]?[0-9]|2[0-3])):([0-5][0-9])(?![\p{L}\p{M}\p{N}_:/]|[.,+−-][0-9])"""
    )
    private val labelledTimeNominativePrefixContextPattern = Regex(
        """(?iu)\b(?:godzina|godz\.?)\s*[:.]?\s*$"""
    )
    private val labelledTimeLocativePrefixContextPattern = Regex(
        """(?iu)(?:\bo\s+(?:godzinie|godz\.?)|\bgodzinie)\s*[:.]?\s*$"""
    )
    private val abbreviatedTimeLabelPattern = Regex(
        """(?iu)^(?:o\s+)?godz\.?$"""
    )
    private val timeSuffixContextPattern = Regex(
        """(?iu)^\s*(?:godz\.?(?=\s|[.,;:]|$)|rano\b|wieczorem\b|w\s+nocy\b|nad\s+ranem\b|przed\s+południem\b|po\s+południu\b|w\s+południe\b)"""
    )
    // Stop at sentence punctuation so a final noun like "tabletkę." still
    // matches the explicit count-noun dictionary; compound units remain guarded
    // by the recognized unit-prefix checks.
    private val numberFollowedByTokenPattern = Regex(
        // Long clinical compounds are still exact-matched against closed lexicons.
        """^\s+([\p{L}\p{M}µμ°][\p{L}\p{M}\p{N}_-]{0,23})"""
    )
    private val addressContextPattern = Regex(
        """(?iu)\b(?:ul\.?|aleja|al\.?|pl\.?|os\.?|osiedle|rondo|rynek|szosa|droga)\s+(?:[\p{L}\p{M}][\p{L}\p{M}'’-]*\s+){0,4}$"""
    )
    private val shortCountNouns = setOf("dni", "lat", "rok", "lata", "raz", "razy")
    private val yearSuffixForms = setOf("roku", "rokiem", "r", "r.")
    // Explicit count-noun forms. Only nominative/accusative count phrases and
    // matching genitive-plural constructions are expanded; oblique cases stay numeric.
    private val feminineSingularCountNouns = setOf(
        "osoba", "kobieta", "godzina", "minuta", "sekunda", "tabletka",
        "kapsułka", "dawka", "kropla", "łyżka", "szklanka", "strona",
        "grupa", "jednostka", "pacjentka", "lekarka", "pielęgniarka",
        "położna", "diagnostka", "terapeutka", "fizjoterapeutka",
        "nerka", "wątroba", "śledziona", "tętnica", "żyła", "komórka",
        "tkanka", "kość", "kończyna", "rana", "blizna", "próbka",
        "komora", "jama", "chrząstka", "płytka", "błona", "siatkówka",
        "macica", "trzustka"
    )
    private val femininePluralCountNouns = setOf(
        "osoby", "kobiety", "godziny", "minuty", "sekundy", "tabletki",
        "kapsułki", "dawki", "krople", "łyżki", "szklanki", "strony",
        "grupy", "jednostki", "pacjentki", "lekarki", "pielęgniarki",
        "położne", "diagnostki", "terapeutki", "fizjoterapeutki",
        "nerki", "wątroby", "śledziony", "tętnice", "żyły", "komórki",
        "tkanki", "kości", "kończyny", "rany", "blizny", "próbki",
        "komory", "jamy", "chrząstki", "płytki", "błony", "siatkówki",
        "macice", "trzustki"
    )
    private val feminineGenitivePluralCountNouns = setOf(
        "osób", "kobiet", "godzin", "minut", "sekund", "kropli", "tabletek",
        "kapsułek", "dawek", "kropel", "łyżek", "szklanek", "stron",
        "grup", "jednostek", "pacjentek", "lekarek", "pielęgniarek",
        "położnych", "diagnostek", "terapeutek", "fizjoterapeutek",
        "nerek", "wątrób", "śledzion", "tętnic", "żył", "komórek",
        "tkanek", "kości", "kończyn", "ran", "blizn", "próbek",
        "komór", "jam", "chrząstek", "płytek", "błon", "siatkówek",
        "macic", "trzustek"
    )
    private val neuterSingularCountNouns = setOf(
        "badanie", "miejsce", "okno", "zalecenie", "ćwiczenie", "zdarzenie",
        "rozpoznanie", "świadczenie", "pytanie", "zadanie", "urządzenie", "dziecko",
        "stężenie", "ciśnienie", "złamanie", "zakażenie", "zapalenie",
        "uszkodzenie", "krwawienie", "znieczulenie", "podanie", "wkłucie",
        "stłuczenie", "przemieszczenie", "powikłanie", "zwężenie",
        "wstrzyknięcie", "przetoczenie", "przeszczepienie"
    )
    private val neuterPluralCountNouns = setOf(
        "badania", "miejsca", "okna", "zalecenia", "ćwiczenia", "zdarzenia",
        "rozpoznania", "świadczenia", "pytania", "zadania", "urządzenia",
        "stężenia", "ciśnienia", "złamania", "zakażenia", "zapalenia",
        "uszkodzenia", "krwawienia", "znieczulenia", "podania", "wkłucia",
        "stłuczenia", "przemieszczenia", "powikłania", "zwężenia",
        "wstrzyknięcia", "przetoczenia", "przeszczepienia"
    )
    private val neuterGenitivePluralCountNouns = setOf(
        "badań", "miejsc", "okien", "zaleceń", "ćwiczeń", "zdarzeń",
        "rozpoznań", "świadczeń", "pytań", "zadań", "urządzeń",
        "stężeń", "ciśnień", "złamań", "zakażeń", "zapaleń",
        "uszkodzeń", "krwawień", "znieczuleń", "podań", "wkłuć",
        "stłuczeń", "przemieszczeń", "powikłań", "zwężeń",
        "wstrzyknięć", "przetoczeń", "przeszczepień"
    )
    private val masculinePersonalSingularCountNouns = setOf(
        "pacjent", "lekarz", "terapeuta", "fizjoterapeuta", "ratownik",
        "pielęgniarz", "uczestnik", "pracownik", "opiekun", "chirurg",
        "diagnosta", "farmaceuta", "specjalista", "konsultant", "student",
        "wolontariusz", "asystent", "rehabilitant"
    )
    private val masculinePersonalGenitivePluralCountNouns = setOf(
        "pacjentów", "lekarzy", "terapeutów", "fizjoterapeutów", "ratowników",
        "pielęgniarzy", "uczestników", "pracowników", "opiekunów", "chirurgów",
        "diagnostów", "farmaceutów", "specjalistów", "konsultantów", "studentów",
        "wolontariuszy", "asystentów", "rehabilitantów"
    )
    private val masculinePersonalNominativePluralForms = setOf(
        "pacjenci", "lekarze", "terapeuci", "fizjoterapeuci", "ratownicy",
        "uczestnicy", "pracownicy", "chirurdzy", "diagności", "farmaceuci",
        "specjaliści", "konsultanci", "studenci", "asystenci", "rehabilitanci"
    )
    private val masculinePersonalIrregularUnsupportedForms = setOf(
        "terapeucie", "fizjoterapeucie", "farmaceucie", "diagnoście", "specjaliście"
    )
    private val masculinePersonalStemPrefixes = setOf(
        "pacjent", "lekarz", "terapeut", "fizjoterapeut", "ratownik",
        "pielęgniarz", "uczestnik", "pracownik", "opiekun", "chirurg",
        "diagnost", "farmaceut", "specjalist", "konsultant", "student",
        "wolontariusz", "asystent", "rehabilitant"
    )
    // Only unambiguous feminine accusative singular forms are supported for the value 1.
    // Forms that can also be instrumental (for example "położną") remain numeric.
    private val feminineAccusativeSingularCountNouns = setOf(
        "osobę", "kobietę", "pacjentkę", "lekarkę", "pielęgniarkę",
        "diagnostkę", "terapeutkę", "fizjoterapeutkę", "godzinę", "minutę",
        "sekundę", "tabletkę", "kapsułkę", "dawkę", "kroplę", "łyżkę",
        "szklankę", "stronę", "grupę", "jednostkę"
    )
    // Explicit genitive-singular surface forms. Only the numeral 1 is expanded;
    // ambiguous or other oblique-case forms remain numeric.
    private val feminineGenitiveSingularCountNouns = setOf(
        "osoby", "kobiety", "godziny", "minuty", "sekundy", "tabletki",
        "kapsułki", "dawki", "kropli", "łyżki", "szklanki", "strony",
        "grupy", "jednostki", "pacjentki", "lekarki", "pielęgniarki",
        "położnej", "diagnostki", "terapeutki", "fizjoterapeutki",
        "nerki", "wątroby", "śledziony", "tętnicy", "żyły", "komórki",
        "tkanki", "kości", "kończyny", "rany", "blizny", "próbki",
        "komory", "jamy", "chrząstki", "płytki", "błony", "siatkówki",
        "macicy", "trzustki"
    )
    private val neuterGenitiveSingularCountNouns = setOf(
        "badania", "miejsca", "okna", "zalecenia", "ćwiczenia", "zdarzenia",
        "rozpoznania", "świadczenia", "pytania", "zadania", "urządzenia", "dziecka",
        "stężenia", "ciśnienia", "złamania", "zakażenia", "zapalenia",
        "uszkodzenia", "krwawienia", "znieczulenia", "podania", "wkłucia",
        "stłuczenia", "przemieszczenia", "powikłania", "zwężenia",
        "wstrzyknięcia", "przetoczenia", "przeszczepienia"
    )
    private val masculinePersonalGenitiveSingularCountNouns = setOf(
        "pacjenta", "lekarza", "terapeuty", "fizjoterapeuty", "ratownika",
        "pielęgniarza", "uczestnika", "pracownika", "opiekuna", "chirurga",
        "diagnosty", "farmaceuty", "specjalisty", "konsultanta", "studenta",
        "wolontariusza", "asystenta", "rehabilitanta"
    )
    // Exact dative-plural surface forms. Collective numerals and uncertain forms
    // (notably values ending in 1 outside 11–19) remain numeric.
    private val dativePluralCountNouns = setOf(
        "probówkom", "pipetom", "kuwetom",
        "wynikom", "pomiarom", "narządom", "stawom", "mięśniom",
        "wnioskodawcom", "pełnomocnikom", "świadkom", "wnioskodawczyniom", "pełnomocniczkom",
        "osobom", "kobietom", "godzinom", "minutom", "sekundom",
        "tabletkom", "kapsułkom", "dawkom", "kroplom", "łyżkom", "szklankom",
        "stronom", "grupom", "jednostkom", "pacjentkom", "lekarkom",
        "pielęgniarkom", "położnym", "diagnostkom", "terapeutkom",
        "fizjoterapeutkom", "nerkom", "wątrobom", "śledzionom", "tętnicom",
        "żyłom", "komórkom", "tkankom", "kościom", "kończynom", "ranom",
        "bliznom", "próbkom", "komorom", "jamom", "chrząstkom", "płytkom",
        "błonom", "siatkówkom", "macicom", "trzustkom",
        "badaniom", "miejscom", "oknom", "zaleceniom", "ćwiczeniom",
        "zdarzeniom", "rozpoznaniom", "świadczeniom", "pytaniom", "zadaniom",
        "urządzeniom", "stężeniom", "ciśnieniom", "złamaniom", "zakażeniom",
        "zapaleniom", "uszkodzeniom", "krwawieniom", "znieczuleniom",
        "podaniom", "wkłuciom", "stłuczeniom", "przemieszczeniom",
        "powikłaniom", "zwężeniom", "wstrzyknięciom", "przetoczeniom",
        "przeszczepieniom",
        "pacjentom", "lekarzom", "terapeutom", "fizjoterapeutom",
        "ratownikom", "pielęgniarzom", "uczestnikom", "pracownikom",
        "opiekunom", "chirurgom", "diagnostom", "farmaceutom",
        "specjalistom", "konsultantom", "studentom", "wolontariuszom",
        "asystentom", "rehabilitantom"
    )
    // Exact feminine instrumental-plural forms. "Dwiema" is selected for feminine nouns;
    // ambiguous forms such as "położnymi" and irregular "dziećmi" remain numeric.
    private val feminineInstrumentalPluralCountNouns = setOf(
        "probówkami", "pipetami", "kuwetami",
        "wnioskodawczyniami", "pełnomocniczkami",
        "osobami", "kobietami", "godzinami", "minutami", "sekundami",
        "tabletkami", "kapsułkami", "dawkami", "kroplami", "łyżkami", "szklankami",
        "stronami", "grupami", "jednostkami", "pacjentkami", "lekarkami",
        "pielęgniarkami", "diagnostkami", "terapeutkami", "fizjoterapeutkami",
        "nerkami", "wątrobami", "śledzionami", "tętnicami", "żyłami",
        "komórkami", "tkankami", "kośćmi", "kończynami", "ranami", "bliznami",
        "próbkami", "komorami", "jamami", "chrząstkami", "płytkami",
        "błonami", "siatkówkami", "macicami", "trzustkami",
        "rękami", "nogami", "stopami"
    )
    // Exact instrumental-plural forms for neuter and masculine-personal nouns.
    // No suffix-based guessing is used.
    private val instrumentalPluralCountNouns = feminineInstrumentalPluralCountNouns + setOf(
        "wynikami", "pomiarami", "narządami", "stawami", "mięśniami",
        "wnioskodawcami", "pełnomocnikami", "świadkami",
        "badaniami", "miejscami", "oknami", "zaleceniami", "ćwiczeniami",
        "zdarzeniami", "rozpoznaniami", "świadczeniami", "pytaniami", "zadaniami",
        "urządzeniami", "stężeniami", "ciśnieniami", "złamaniami", "zakażeniami",
        "zapaleniami", "uszkodzeniami", "krwawieniami", "znieczuleniami",
        "podaniami", "wkłuciami", "stłuczeniami", "przemieszczeniami",
        "powikłaniami", "zwężeniami", "wstrzyknięciami", "przetoczeniami",
        "przeszczepieniami",
        "pacjentami", "lekarzami", "terapeutami", "fizjoterapeutami",
        "ratownikami", "pielęgniarzami", "uczestnikami", "pracownikami",
        "opiekunami", "chirurgami", "diagnostami", "farmaceutami",
        "specjalistami", "konsultantami", "studentami", "wolontariuszami",
        "asystentami", "rehabilitantami"
    )
    // Exact locative-plural forms grouped by grammatical gender/personhood.
    // The surface form alone is not used to infer a noun class.
    private val feminineLocativePluralCountNouns = setOf(
        "probówkach", "pipetach", "kuwetach",
        "wnioskodawczyniach", "pełnomocniczkach",
        "osobach", "kobietach", "godzinach", "minutach", "sekundach",
        "tabletkach", "kapsułkach", "dawkach", "kroplach", "łyżkach",
        "szklankach", "stronach", "grupach", "jednostkach", "pacjentkach",
        "lekarkach", "pielęgniarkach", "diagnostkach", "terapeutkach",
        "fizjoterapeutkach", "nerkach", "wątrobach", "śledzionach",
        "tętnicach", "żyłach", "komórkach", "tkankach", "kościach",
        "kończynach", "ranach", "bliznach", "próbkach", "komorach",
        "jamach", "chrząstkach", "płytkach", "błonach", "siatkówkach",
        "macicach", "trzustkach", "rękach", "nogach", "stopach"
    )
    private val neuterLocativePluralCountNouns = setOf(
        "więzadłach", "ścięgnach",
        "badaniach", "miejscach", "oknach", "zaleceniach", "ćwiczeniach",
        "zdarzeniach", "rozpoznaniach", "świadczeniach", "pytaniach",
        "zadaniach", "urządzeniach", "stężeniach", "ciśnieniach",
        "złamaniach", "zakażeniach", "zapaleniach", "uszkodzeniach",
        "krwawieniach", "znieczuleniach", "podaniach", "wkłuciach",
        "stłuczeniach", "przemieszczeniach", "powikłaniach", "zwężeniach",
        "wstrzyknięciach", "przetoczeniach", "przeszczepieniach"
    )
    private val masculinePersonalLocativePluralCountNouns = setOf(
        "wnioskodawcach", "pełnomocnikach", "świadkach",
        "pacjentach", "lekarzach", "terapeutach", "fizjoterapeutach",
        "ratownikach", "pielęgniarzach", "uczestnikach", "pracownikach",
        "opiekunach", "chirurgach", "diagnostach", "farmaceutach",
        "specjalistach", "konsultantach", "studentach", "wolontariuszach",
        "asystentach", "rehabilitantach"
    )
    private val locativePrepositionPattern = Regex("""(?iu)\b(?:w|we|na|przy|o|po)\s+$""")
    private val locativePluralCountNouns = feminineLocativePluralCountNouns +
        neuterLocativePluralCountNouns + masculinePersonalLocativePluralCountNouns +
        setOf("wynikach", "pomiarach", "narządach", "stawach", "mięśniach", "kręgach", "nerwach")
    private val unsupportedCaseCountNouns = setOf(
        "osobie", "osobą", "osobom", "osobami", "osobach",
        "kobiecie", "kobietą", "kobietom", "kobietami", "kobietach",
        "pacjentce", "pacjentką", "pacjentkom", "pacjentkami", "pacjentkach",
        "lekarce", "lekarką", "lekarkom", "lekarkami", "lekarkach",
        "pielęgniarce", "pielęgniarką", "pielęgniarkom", "pielęgniarkami", "pielęgniarkach",
        "położną", "położnym", "położnymi",
        "diagnostce", "diagnostką", "diagnostkom", "diagnostkami", "diagnostkach",
        "terapeutce", "terapeutką", "terapeutkom", "terapeutkami", "terapeutkach",
        "fizjoterapeutce", "fizjoterapeutką", "fizjoterapeutkom", "fizjoterapeutkami", "fizjoterapeutkach",
        "godzinie", "godzinom", "godzinami", "godzinach",
        "minucie", "minutom", "minutami", "minutach",
        "sekundzie", "sekundom", "sekundami", "sekundach",
        "tabletce", "tabletką", "tabletkom", "tabletkami", "tabletkach",
        "kapsułce", "kapsułką", "kapsułkom", "kapsułkami", "kapsułkach",
        "dawce", "dawką", "dawkom", "dawkami", "dawkach",
        "kroplą", "kroplom", "kroplami", "kroplach",
        "łyżce", "łyżką", "łyżkom", "łyżkami", "łyżkach",
        "szklance", "szklanką", "szklankom", "szklankami", "szklankach",
        "stronie", "stroną", "stronom", "stronami", "stronach",
        "grupie", "grupą", "grupom", "grupami", "grupach",
        "jednostce", "jednostką", "jednostkom", "jednostkami", "jednostkach",
        "badaniu", "badaniom", "badaniami", "badaniach",
        "miejscu", "miejscom", "miejscami", "miejscach",
        "oknie", "oknom", "oknami", "oknach",
        "zaleceniu", "zaleceniom", "zaleceniami", "zaleceniach",
        "ćwiczeniu", "ćwiczeniom", "ćwiczeniami", "ćwiczeniach",
        "zdarzeniu", "zdarzeniom", "zdarzeniami", "zdarzeniach",
        "rozpoznaniu", "rozpoznaniom", "rozpoznaniami", "rozpoznaniach",
        "świadczeniu", "świadczeniom", "świadczeniami", "świadczeniach",
        "pytaniu", "pytaniom", "pytaniami", "pytaniach",
        "zadaniu", "zadaniom", "zadaniami", "zadaniach",
        "urządzeniu", "urządzeniom", "urządzeniami", "urządzeniach",
        "dzieci"
    ) + setOf(
        "osobą", "kobietą",
        "pacjentką", "lekarką", "pielęgniarką", "diagnostką", "terapeutką", "fizjoterapeutką",
        "godziną", "minutą", "sekundą",
        "tabletką", "kapsułką", "dawką", "kroplą", "łyżką", "szklanką", "stroną", "grupą", "jednostką",
        "badaniem", "miejscem", "oknem", "zaleceniem", "ćwiczeniem", "zdarzeniem",
        "rozpoznaniem", "świadczeniem", "pytaniem", "zadaniem", "urządzeniem",
        "dziecku", "dzieckiem", "dzieciom", "dziećmi", "dzieciach"
    ) + setOf(
        "nerce", "nerką", "nerkom", "nerkami", "nerkach",
        "wątrobie", "wątrobą", "wątrobom", "wątrobami", "wątrobach",
        "śledzionie", "śledzioną", "śledzionom", "śledzionami", "śledzionach",
        "tętnicą", "tętnicom", "tętnicami", "tętnicach",
        "żyle", "żyłą", "żyłom", "żyłami", "żyłach",
        "komórce", "komórką", "komórkom", "komórkami", "komórkach",
        "tkance", "tkanką", "tkankom", "tkankami", "tkankach",
        "kością", "kościom", "kościami", "kościach",
        "kończynie", "kończyną", "kończynom", "kończynami", "kończynach",
        "ranie", "raną", "ranom", "ranami", "ranach",
        "bliźnie", "blizną", "bliznom", "bliznami", "bliznach",
        "próbce", "próbką", "próbkom", "próbkami", "próbkach",
        "komorze", "komorą", "komorom", "komorami", "komorach",
        "jamie", "jamą", "jamom", "jamami", "jamach",
        "chrząstce", "chrząstką", "chrząstkom", "chrząstkami", "chrząstkach",
        "płytce", "płytką", "płytkom", "płytkami", "płytkach",
        "błonie", "błoną", "błonom", "błonami", "błonach",
        "siatkówce", "siatkówką", "siatkówkom", "siatkówkami", "siatkówkach",
        "macicą", "macicom", "macicami", "macicach",
        "trzustce", "trzustką", "trzustkom", "trzustkami", "trzustkach",
        "stężeniu", "stężeniem", "stężeniom", "stężeniami", "stężeniach",
        "ciśnieniu", "ciśnieniem", "ciśnieniom", "ciśnieniami", "ciśnieniach",
        "złamaniu", "złamaniem", "złamaniom", "złamaniami", "złamaniach",
        "zakażeniu", "zakażeniem", "zakażeniom", "zakażeniami", "zakażeniach",
        "zapaleniu", "zapaleniem", "zapaleniom", "zapaleniami", "zapaleniach",
        "uszkodzeniu", "uszkodzeniem", "uszkodzeniom", "uszkodzeniami", "uszkodzeniach",
        "krwawieniu", "krwawieniem", "krwawieniom", "krwawieniami", "krwawieniach",
        "znieczuleniu", "znieczuleniem", "znieczuleniom", "znieczuleniami", "znieczuleniach",
        "podaniu", "podaniem", "podaniom", "podaniami", "podaniach",
        "wkłuciu", "wkłuciem", "wkłuciom", "wkłuciami", "wkłuciach",
        "stłuczeniu", "stłuczeniem", "stłuczeniom", "stłuczeniami", "stłuczeniach",
        "przemieszczeniu", "przemieszczeniem", "przemieszczeniom", "przemieszczeniami", "przemieszczeniach",
        "powikłaniu", "powikłaniem", "powikłaniom", "powikłaniami", "powikłaniach",
        "zwężeniu", "zwężeniem", "zwężeniom", "zwężeniami", "zwężeniach",
        "wstrzyknięciu", "wstrzyknięciem", "wstrzyknięciom", "wstrzyknięciami", "wstrzyknięciach",
        "przetoczeniu", "przetoczeniem", "przetoczeniom", "przetoczeniami", "przetoczeniach",
        "przeszczepieniu", "przeszczepieniem", "przeszczepieniom", "przeszczepieniami", "przeszczepieniach"
    )
    private val countNounForms = feminineSingularCountNouns +
        femininePluralCountNouns + feminineGenitivePluralCountNouns +
        neuterSingularCountNouns + neuterPluralCountNouns +
        neuterGenitivePluralCountNouns + masculinePersonalSingularCountNouns +
        masculinePersonalGenitivePluralCountNouns + feminineAccusativeSingularCountNouns +
        feminineGenitiveSingularCountNouns + neuterGenitiveSingularCountNouns +
        masculinePersonalGenitiveSingularCountNouns + dativePluralCountNouns +
        instrumentalPluralCountNouns + locativePluralCountNouns + unsupportedCaseCountNouns
    // A broad matcher reserves the digits even when the symbol has ambiguous casing.
    private val simpleUnitSpellings = setOf(
        "mg", "mcg", "µg", "μg", "g", "kg", "ml", "mL", "l", "L", "cm", "mm", "mmHg", "°C"
    )
    private val compoundUnitSpellings = setOf(
        "mg/dl", "mg/dL", "mg/kg", "mg/kg/dobę", "ml/h", "mL/h", "mmol/l", "mmol/L",
        "µmol/l", "µmol/L", "μmol/l", "μmol/L", "umol/l", "umol/L", "ng/ml", "ng/mL",
        "mEq/l", "mEq/L", "IU/ml", "IU/mL", "U/l", "U/L"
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
    private val compoundUnitForms = mapOf(
        "mg/dl" to CompoundUnitForms(
            UnitForms("miligram", "miligramy", "miligramów", "miligramu"),
            "na decylitr"
        ),
        "mg/kg" to CompoundUnitForms(
            UnitForms("miligram", "miligramy", "miligramów", "miligramu"),
            "na kilogram"
        ),
        "mg/kg/dobę" to CompoundUnitForms(
            UnitForms("miligram", "miligramy", "miligramów", "miligramu"),
            "na kilogram masy ciała na dobę"
        ),
        "ml/h" to CompoundUnitForms(
            UnitForms("mililitr", "mililitry", "mililitrów", "mililitra"),
            "na godzinę"
        ),
        "mmol/l" to CompoundUnitForms(
            UnitForms("milimol", "milimole", "milimoli", "milimola"),
            "na litr"
        ),
        "µmol/l" to CompoundUnitForms(
            UnitForms("mikromol", "mikromole", "mikromoli", "mikromola"),
            "na litr"
        ),
        "μmol/l" to CompoundUnitForms(
            UnitForms("mikromol", "mikromole", "mikromoli", "mikromola"),
            "na litr"
        ),
        "umol/l" to CompoundUnitForms(
            UnitForms("mikromol", "mikromole", "mikromoli", "mikromola"),
            "na litr"
        ),
        "ng/ml" to CompoundUnitForms(
            UnitForms("nanogram", "nanogramy", "nanogramów", "nanogramu"),
            "na mililitr"
        ),
        "meq/l" to CompoundUnitForms(
            UnitForms("miliekwiwalent", "miliekwiwalenty", "miliekwiwalentów", "miliekwiwalentu"),
            "na litr"
        ),
        "iu/ml" to CompoundUnitForms(
            UnitForms(
                "jednostka międzynarodowa",
                "jednostki międzynarodowe",
                "jednostek międzynarodowych",
                "jednostki międzynarodowej"
            ),
            "na mililitr"
        ),
        "u/l" to CompoundUnitForms(
            UnitForms("jednostka", "jednostki", "jednostek", "jednostki"),
            "na litr"
        )
    )
    // Cache numerator prefixes once; the normalizer may inspect many numbers per document.
    private val compoundUnitPrefixes = compoundUnitForms.keys
        .map { it.substringBefore('/') }
        .filter { it.length > 1 }

    fun normalize(
        source: String,
        prosodyProfile: TtsProsodyProfile = TtsProsodyProfile.GENERAL
    ): TtsTextNormalizationResult {
        validateUtf16(source)
        if (source.isEmpty()) return TtsTextNormalizationResult("", 0, emptyList(), TtsProsodyPlan.EMPTY)

        // Both non-breaking spaces occupy one UTF-16 code unit. Offsets still index the original text.
        val matchingText = source.replace('\u00a0', ' ').replace('\u202f', ' ')
        val replacements = ArrayList<Replacement>()
        // A grouped integer has to stay one token even when individual groups look like cardinals.
        val groupedDigits = groupedNumberPattern.findAll(matchingText)
            .flatMap { match -> digitGroupPattern.findAll(match.value).map { match.range.first + it.range.first } }
            .toHashSet()
        abbreviationPattern.findAll(matchingText).forEach { match ->
            val original = match.value
            val rule = rules.first { it.token.equals(original, ignoreCase = true) }
            replacements += Replacement(match.range.first, match.range.last + 1,
                match.range.first, applySourceCasing(original, rule.spoken))
        }
        numericLabeledTimePattern.findAll(matchingText).forEach { match ->
            val prefix = matchingText.substring(0, match.range.first)
            val locativeMatch = labelledTimeLocativePrefixContextPattern.find(prefix)
            val nominativeMatch = labelledTimeNominativePrefixContextPattern.find(prefix)
            val labelMatch = locativeMatch ?: nominativeMatch ?: return@forEach
            val locative = locativeMatch != null
            val hour = match.groupValues[1].toInt()
            if (hour !in 1..23) return@forEach
            val minute = match.groupValues[2].toInt()
            val spokenHour = (if (locative) timeHourLocative else timeHourNominative)[hour]
            val labelText = labelMatch.value.trim()
            if (abbreviatedTimeLabelPattern.matches(labelText)) {
                val spokenLabel = applySourceCasing(labelText, if (locative) "o godzinie" else "godzina")
                val labelStart = labelMatch.range.first
                val labelEnd = labelStart + labelText.length
                val timeStart = match.range.first
                val expansion = if (labelEnd == timeStart) "$spokenLabel " else spokenLabel
                replacements += Replacement(labelStart, labelEnd, labelStart, expansion)
                if (labelEnd < timeStart) {
                    replacements += Replacement(labelEnd, timeStart, labelEnd, " ")
                }
            }
            val start = match.range.first
            val end = match.range.last + 1
            if (minute == 0) {
                replacements += Replacement(start, end, start, spokenHour)
            } else {
                val colon = start + match.groupValues[1].length
                replacements += Replacement(start, colon, start, spokenHour)
                replacements += Replacement(colon, colon + 1, colon, " ")
                val digits = colon + 1
                if (minute < 10) {
                    replacements += Replacement(digits, digits + 1, digits, "zero ")
                }
                val minuteStart = if (minute < 10) digits + 1 else digits
                replacements += Replacement(minuteStart, end, minuteStart, spellCardinal(minute, null))
            }
        }
        numericLabeledDatePattern.findAll(matchingText).forEach { match ->
            if (match.range.first in groupedDigits) return@forEach
            val prefix = matchingText.substring(0, match.range.first)
            if (!labelledDateOrdinalPrefixContextPattern.containsMatchIn(prefix)) return@forEach
            val day = match.groupValues[1].toIntOrNull() ?: return@forEach
            val monthNumber = match.groupValues[2].toIntOrNull() ?: return@forEach
            val yearText = match.groupValues[3]
            val month = dateMonthGenitiveByNumber.getOrNull(monthNumber) ?: return@forEach
            if (!isValidLabeledDate(day, month, yearText)) return@forEach
            val dayStart = match.range.first
            val firstDot = dayStart + match.groupValues[1].length
            val monthStart = firstDot + 1
            val secondDot = monthStart + match.groupValues[2].length
            replacements += Replacement(dayStart, firstDot, dayStart, spellDateDayOrdinalGenitive(day))
            replacements += Replacement(firstDot, monthStart, firstDot, " ")
            replacements += Replacement(monthStart, secondDot, monthStart, month)
            replacements += Replacement(secondDot, secondDot + 1, secondDot, " ")
            // The four year digits remain unchanged and retain one-to-one offsets.
        }
        standaloneIntegerPattern.findAll(matchingText).forEach { match ->
            val prefix = matchingText.substring(0, match.range.first)
            if (!labelledDateOrdinalPrefixContextPattern.containsMatchIn(prefix)) return@forEach
            val dayToken = match.groupValues[1]
            if (!dayToken.matches(Regex("""(?:0?[1-9]|[12][0-9]|3[01])"""))) return@forEach
            val dateMatch = dateMonthAfterDayPattern.find(matchingText.substring(match.range.last + 1))
                ?: return@forEach
            val day = dayToken.toIntOrNull() ?: return@forEach
            val month = dateMatch.groupValues[1].lowercase(Locale.ROOT)
            val yearText = dateMatch.groupValues[2].takeIf { it.isNotEmpty() }
            if (!isValidLabeledDate(day, month, yearText)) return@forEach
            replacements += Replacement(
                start = match.range.first,
                end = match.range.last + 1,
                tokenStart = match.range.first,
                spoken = spellDateDayOrdinalGenitive(day)
            )
        }
        val compoundMeasurements = numericCompoundUnitPattern.findAll(matchingText).toList()
        val simpleMeasurements = numericUnitPattern.findAll(matchingText).toList()
        val unitNumberStarts = mutableSetOf<Int>()
        val rangeEndpoints = mutableSetOf<Int>()
        for (measurement in compoundMeasurements.asSequence() + simpleMeasurements.asSequence()) {
            unitNumberStarts += measurement.range.first
            val dash = dashBeforeUpperBound.matchAt(matchingText, measurement.range.last + 1) ?: continue
            rangeEndpoints += measurement.range.first
            rangeEndpoints += dash.range.last + 1
        }
        compoundMeasurements.forEach { match ->
            if (match.range.first in rangeEndpoints || match.range.first in groupedDigits) return@forEach
            val prefix = matchingText.substring(0, match.range.first)
            val suffix = matchingText.substring(match.range.last + 1)
            if (ratioUnitContextPattern.containsMatchIn(prefix) ||
                rangeUnitContextPattern.containsMatchIn(prefix) ||
                isTextualRangeContext(prefix, suffix) ||
                compoundUnitSuffixPattern.containsMatchIn(suffix)
            ) return@forEach

            val number = match.groupValues[1]
            val unit = match.groupValues[3]
            val unitRange = match.groups[3]!!.range
            val spelling = unit.filterNot { it.isWhitespace() }
            if (spelling !in compoundUnitSpellings) return@forEach
            val forms = compoundUnitForms.getValue(spelling.lowercase(Locale.ROOT))
            replacements += Replacement(
                start = match.range.first,
                end = match.range.last + 1,
                tokenStart = unitRange.first,
                spoken = inflectUnit(number, forms.numerator) + " " + forms.denominator,
                unchangedPrefixEnd = unitRange.first
            )
        }
        simpleMeasurements.forEach { match ->
            if (match.range.first in rangeEndpoints || match.range.first in groupedDigits) return@forEach
            val prefix = matchingText.substring(0, match.range.first)
            val suffix = matchingText.substring(match.range.last + 1)
            if (ratioUnitContextPattern.containsMatchIn(prefix) ||
                rangeUnitContextPattern.containsMatchIn(prefix) ||
                isTextualRangeContext(prefix, suffix) ||
                compoundUnitSuffixPattern.containsMatchIn(suffix)
            ) return@forEach

            val number = match.groupValues[1]
            val unit = match.groupValues[3]
            val unitRange = match.groups[3]!!.range
            if (unit !in simpleUnitSpellings) return@forEach
            val forms = unitForms.getValue(unit.lowercase(Locale.ROOT))
            replacements += Replacement(
                start = match.range.first,
                end = match.range.last + 1,
                tokenStart = unitRange.first,
                spoken = inflectUnit(number, forms),
                unchangedPrefixEnd = unitRange.first
            )
        }
        unitNumberStarts += rangeEndpoints
        standaloneIntegerPattern.findAll(matchingText).forEach { match ->
            if (match.range.first in groupedDigits) return@forEach
            if (shouldKeepIntegerAsNumeric(matchingText, match, unitNumberStarts)) return@forEach
            val value = match.groupValues[1].toInt()
            replacements += Replacement(
                start = match.range.first,
                end = match.range.last + 1,
                tokenStart = match.range.first,
                spoken = spellCardinal(value, followingNoun(matchingText, match))
            )
        }

        val output = StringBuilder(source.length)
        val mappings = ArrayList<TtsTextSourceMapping>()
        fun appendMapped(
            value: String,
            sourceStart: Int,
            sourceEnd: Int,
            preservesOffsets: Boolean = false
        ) {
            if (value.isEmpty()) return
            require(!preservesOffsets || value.length == sourceEnd - sourceStart)
            val outputStart = output.length
            output.append(value)
            mappings += TtsTextSourceMapping(
                outputStart, output.length, sourceStart, sourceEnd, preservesOffsets
            )
        }

        var sourceCursor = 0
        replacements.sortedBy { it.start }.forEach { replacement ->
            if (replacement.start < sourceCursor) return@forEach
            if (replacement.start > sourceCursor) {
                appendMapped(
                    source.substring(sourceCursor, replacement.start),
                    sourceCursor, replacement.start, preservesOffsets = true
                )
            }
            if (replacement.unchangedPrefixEnd > replacement.start) {
                appendMapped(
                    source.substring(replacement.start, replacement.unchangedPrefixEnd),
                    replacement.start, replacement.unchangedPrefixEnd, preservesOffsets = true
                )
            }
            val needsUnitSpace = replacement.unchangedPrefixEnd > replacement.start &&
                source[replacement.unchangedPrefixEnd - 1].isDigit()
            val spoken = if (needsUnitSpace) " " + replacement.spoken else replacement.spoken
            appendMapped(spoken, replacement.tokenStart, replacement.end)
            sourceCursor = replacement.end
        }
        if (sourceCursor < source.length) {
            appendMapped(source.substring(sourceCursor), sourceCursor, source.length, preservesOffsets = true)
        }
        val normalized = TtsTextNormalizationResult(
            output.toString(), source.length, mappings,
            TtsProsodyPlan.empty(output.length, source.length)
        )
        return normalized.copy(prosodyPlan = TtsProsodyAnalyzer.analyze(normalized, prosodyProfile))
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
        if (match.value.length > 1 && match.value.startsWith('0')) return true
        // The regex cannot start inside dotted decimals, but a comma is also a
        // Polish decimal separator and must protect its fractional digits.
        if (start >= 2 && source[start - 1] == ',' && source[start - 2].isDigit()) return true
        if (addressContextPattern.containsMatchIn(source.substring(0, start))) return true

        val prefix = source.substring(0, start)
        if (monthBeforeYearPattern.containsMatchIn(prefix) ||
            datePrefixContextPattern.containsMatchIn(prefix) ||
            timePrefixContextPattern.containsMatchIn(prefix)
        ) return true
        val suffix = source.substring(match.range.last + 1)
        if (rangeUnitContextPattern.containsMatchIn(prefix) ||
            rangeAfterNumberPattern.containsMatchIn(suffix) ||
            isTextualRangeContext(prefix, suffix) ||
            dateSuffixContextPattern.containsMatchIn(suffix) ||
            timeSuffixContextPattern.containsMatchIn(suffix)
        ) return true
        val token = numberFollowedByTokenPattern.find(suffix)?.groupValues?.getOrNull(1)
            ?: return false
        val normalized = token.lowercase(Locale.ROOT)
        val numericValue = match.groupValues[1].toIntOrNull() ?: return true
        if (normalized.endsWith("ach") && normalized !in locativePluralCountNouns &&
            locativePrepositionPattern.containsMatchIn(prefix)
        ) return true
        if (normalized in monthNameForms || normalized in yearSuffixForms) return true
        if ((normalized in countNounForms || isKnownMasculinePersonalForm(normalized)) &&
            !hasSupportedCountNounAgreement(numericValue, normalized)
        ) return true

        val multiCharacterUnitPrefixes = unitForms.keys.filter { it.length > 1 }
        if (multiCharacterUnitPrefixes.any(normalized::startsWith)) return true
        // Protect numbers before unknown slash units that share a whitelisted numerator.
        if (compoundUnitPrefixes.any(normalized::startsWith)) return true

        return normalized.length <= 3 &&
            normalized.all(Char::isLetter) &&
            normalized !in shortCountNouns
    }

    private fun spellDateDayOrdinalGenitive(day: Int): String {
        require(day in 1..31)
        return when {
            day < 20 -> dateOrdinalUnderTwenty[day]
            day == 20 -> "dwudziestego"
            day < 30 -> "dwudziestego ${dateOrdinalUnderTwenty[day - 20]}"
            day == 30 -> "trzydziestego"
            else -> "trzydziestego pierwszego"
        }
    }

    private fun isValidLabeledDate(day: Int, month: String, yearText: String?): Boolean {
        val maximumDay = dateMonthMaximumDays[month] ?: return false
        if (day !in 1..maximumDay) return false
        val year = if (yearText == null) {
            null
        } else {
            if (yearText.length != 4) return false
            yearText.toIntOrNull()?.takeIf { it in 1..9_999 } ?: return false
        }
        if (month == "lutego" && day == 29 && year != null) {
            return year % 400 == 0 || (year % 4 == 0 && year % 100 != 0)
        }
        return true
    }

    private fun isTextualRangeContext(prefix: String, suffix: String): Boolean =
        (textualRangeStartContextPattern.containsMatchIn(prefix) &&
            textualRangeAfterStartPattern.containsMatchIn(suffix)) ||
            textualRangeContinuationContextPattern.containsMatchIn(prefix)

    private fun hasGenitivePluralLowEnding(value: Int): Boolean =
        value in 2..9_999 && value % 10 in 2..4 && value % 100 !in 12..14

    private fun hasDativePluralCardinal(value: Int): Boolean =
        value in 2..999 && (value % 10 != 1 || value % 100 in 11..19)

    private fun hasInstrumentalPluralCardinal(value: Int): Boolean =
        value in 2..999 && (value % 10 != 1 || value % 100 in 11..19)

    private fun hasLocativePluralCardinal(value: Int): Boolean =
        value in 2..999 && (value % 10 != 1 || value % 100 in 11..19)

    private fun hasSupportedCountNounAgreement(value: Int, noun: String): Boolean {
        val lastTwoDigits = value % 100
        val takesNominativePlural = value % 10 in 2..4 && lastTwoDigits !in 12..14
        val isGenitiveSingular =
            noun in feminineGenitiveSingularCountNouns ||
                noun in neuterGenitiveSingularCountNouns ||
                noun in masculinePersonalGenitiveSingularCountNouns

        // Some surface forms are shared with an already-supported plural class
        // (for example "osoby", "badania" and "kropli"). For value 1 the
        // genitive-singular reading wins; for other values, fall through only
        // when that exact token is also present in a compatible plural lexicon.
        if (value == 1 && isGenitiveSingular) return true
        if (isGenitiveSingular) {
            val hasCompatiblePluralReading = when {
                noun in feminineGenitiveSingularCountNouns ->
                    noun in femininePluralCountNouns || noun in feminineGenitivePluralCountNouns
                noun in neuterGenitiveSingularCountNouns ->
                    noun in neuterPluralCountNouns || noun in neuterGenitivePluralCountNouns
                else ->
                    noun in masculinePersonalGenitivePluralCountNouns ||
                        noun in masculinePersonalNominativePluralForms
            }
            if (!hasCompatiblePluralReading) return false
        }

        return when {
            noun in feminineAccusativeSingularCountNouns -> value == 1
            noun in dativePluralCountNouns -> hasDativePluralCardinal(value)
            noun in instrumentalPluralCountNouns -> hasInstrumentalPluralCardinal(value)
            noun in locativePluralCountNouns -> hasLocativePluralCardinal(value)
            noun in unsupportedCaseCountNouns -> false
            noun in feminineSingularCountNouns -> value == 1
            noun in femininePluralCountNouns ->
                takesNominativePlural ||
                    (noun in feminineGenitivePluralCountNouns && value != 1 && !takesNominativePlural)
            noun in feminineGenitivePluralCountNouns ->
                value != 1 && (!takesNominativePlural || hasGenitivePluralLowEnding(value))
            noun in neuterSingularCountNouns -> value == 1
            noun in neuterPluralCountNouns ->
                takesNominativePlural ||
                    (noun in neuterGenitivePluralCountNouns && value != 1 && !takesNominativePlural)
            noun in neuterGenitivePluralCountNouns ->
                value != 1 && (!takesNominativePlural || hasGenitivePluralLowEnding(value))
            noun in masculinePersonalSingularCountNouns -> value == 1
            noun in masculinePersonalGenitivePluralCountNouns -> value != 1
            noun in masculinePersonalNominativePluralForms -> value in 2..4
            noun in masculinePersonalIrregularUnsupportedForms -> false
            isKnownMasculinePersonalForm(noun) -> false
            else -> true
        }
    }

    private fun isKnownMasculinePersonalForm(noun: String): Boolean =
        noun in masculinePersonalNominativePluralForms ||
            noun in masculinePersonalIrregularUnsupportedForms ||
            masculinePersonalStemPrefixes.any { noun.startsWith(it) }

    private fun followingNoun(source: String, match: MatchResult): String? {
        val suffix = source.substring(match.range.last + 1)
        return numberFollowedByTokenPattern.find(suffix)?.groupValues?.getOrNull(1)
            ?.lowercase(Locale.ROOT)
    }

    private fun spellGenitivePluralCardinal(value: Int): String {
        require(value in 2..9_999)
        val units = listOf("", "jeden", "dwóch", "trzech", "czterech",
            "pięciu", "sześciu", "siedmiu", "ośmiu", "dziewięciu")
        val teens = listOf(
            "dziesięciu", "jedenastu", "dwunastu", "trzynastu", "czternastu",
            "piętnastu", "szesnastu", "siedemnastu", "osiemnastu", "dziewiętnastu"
        )
        val tens = listOf("", "", "dwudziestu", "trzydziestu", "czterdziestu",
            "pięćdziesięciu", "sześćdziesięciu", "siedemdziesięciu",
            "osiemdziesięciu", "dziewięćdziesięciu")
        val hundreds = listOf("", "stu", "dwustu", "trzystu", "czterystu",
            "pięciuset", "sześciuset", "siedmiuset", "ośmiuset", "dziewięciuset")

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
                    if (one > 0) parts += units[one]
                }
            }
            return parts.joinToString(" ")
        }

        val thousands = value / 1_000
        val remainder = value % 1_000
        val parts = ArrayList<String>()
        if (thousands > 0) {
            val lastTwo = thousands % 100
            val thousandPhrase = when {
                thousands == 1 -> "tysiąc"
                thousands % 10 in 2..4 && lastTwo !in 12..14 ->
                    "${spellCardinal(thousands, null)} tysiące"
                else -> "${spellCardinal(thousands, null)} tysięcy"
            }
            parts += thousandPhrase
        }
        if (remainder > 0) parts += belowThousand(remainder)
        return parts.joinToString(" ")
    }

    private fun spellDativePluralCardinal(value: Int): String {
        require(hasDativePluralCardinal(value))
        val units = listOf("", "jeden", "dwóm", "trzem", "czterem",
            "pięciu", "sześciu", "siedmiu", "ośmiu", "dziewięciu")
        val teens = listOf(
            "dziesięciu", "jedenastu", "dwunastu", "trzynastu", "czternastu",
            "piętnastu", "szesnastu", "siedemnastu", "osiemnastu", "dziewiętnastu"
        )
        val tens = listOf("", "", "dwudziestu", "trzydziestu", "czterdziestu",
            "pięćdziesięciu", "sześćdziesięciu", "siedemdziesięciu",
            "osiemdziesięciu", "dziewięćdziesięciu")
        val hundreds = listOf("", "stu", "dwustu", "trzystu", "czterystu",
            "pięciuset", "sześciuset", "siedmiuset", "ośmiuset", "dziewięciuset")

        val parts = ArrayList<String>()
        val hundred = value / 100
        val remainder = value % 100
        if (hundred > 0) parts += hundreds[hundred]
        when {
            remainder in 10..19 -> parts += teens[remainder - 10]
            else -> {
                val ten = remainder / 10
                val one = remainder % 10
                if (ten > 0) parts += tens[ten]
                if (one > 0) parts += units[one]
            }
        }
        return parts.joinToString(" ")
    }

    private fun spellInstrumentalPluralCardinal(value: Int, feminine: Boolean): String {
        require(hasInstrumentalPluralCardinal(value))
        val units = listOf(
            "", "jeden", if (feminine) "dwiema" else "dwoma", "trzema", "czterema",
            "pięcioma", "sześcioma", "siedmioma", "ośmioma", "dziewięcioma"
        )
        val teens = listOf(
            "dziesięcioma", "jedenastoma", "dwunastoma", "trzynastoma", "czternastoma",
            "piętnastoma", "szesnastoma", "siedemnastoma", "osiemnastoma", "dziewiętnastoma"
        )
        val tens = listOf(
            "", "", "dwudziestoma", "trzydziestoma", "czterdziestoma",
            "pięćdziesięcioma", "sześćdziesięcioma", "siedemdziesięcioma",
            "osiemdziesięcioma", "dziewięćdziesięcioma"
        )
        // Deterministic accepted variants: stu, dwustu, trzystu, czterystu,
        // pięciuset ... dziewięciuset. Alternative -oma forms are not emitted.
        val hundreds = listOf(
            "", "stu", "dwustu", "trzystu", "czterystu", "pięciuset",
            "sześciuset", "siedmiuset", "ośmiuset", "dziewięciuset"
        )

        val parts = ArrayList<String>()
        val hundred = value / 100
        val remainder = value % 100
        if (hundred > 0) parts += hundreds[hundred]
        when {
            remainder in 10..19 -> parts += teens[remainder - 10]
            else -> {
                val ten = remainder / 10
                val one = remainder % 10
                if (ten > 0) parts += tens[ten]
                if (one > 0) parts += units[one]
            }
        }
        return parts.joinToString(" ")
    }

    private fun spellMasculinePersonalNominativePlural(value: Int): String {
        require(value in 2..4)
        return when (value) {
            2 -> "dwaj"
            3 -> "trzej"
            else -> "czterej"
        }
    }

    private fun spellCardinal(value: Int, followingNoun: String?): String {
        require(value in 0..9_999)
        if (value == 0) return "zero"
        if (value == 1 && followingNoun in feminineGenitiveSingularCountNouns) return "jednej"
        if (value == 1 && (
                followingNoun in neuterGenitiveSingularCountNouns ||
                    followingNoun in masculinePersonalGenitiveSingularCountNouns
            )
        ) return "jednego"
        val isUnambiguousFeminineGenitivePlural =
            followingNoun in feminineGenitivePluralCountNouns &&
                followingNoun !in femininePluralCountNouns
        val isUnambiguousNeuterGenitivePlural =
            followingNoun in neuterGenitivePluralCountNouns &&
                followingNoun !in neuterPluralCountNouns
        if (hasGenitivePluralLowEnding(value) &&
            (isUnambiguousFeminineGenitivePlural || isUnambiguousNeuterGenitivePlural)
        ) {
            return spellGenitivePluralCardinal(value)
        }
        if (hasDativePluralCardinal(value) && followingNoun in dativePluralCountNouns) {
            return spellDativePluralCardinal(value)
        }
        if (hasInstrumentalPluralCardinal(value) && followingNoun in instrumentalPluralCountNouns) {
            return spellInstrumentalPluralCardinal(
                value, followingNoun in feminineInstrumentalPluralCountNouns
            )
        }
        if (hasLocativePluralCardinal(value) && followingNoun in locativePluralCountNouns) {
            // In this bounded range, locative cardinal forms match the genitive forms.
            return spellGenitivePluralCardinal(value)
        }
        if (followingNoun in masculinePersonalGenitivePluralCountNouns) {
            return spellGenitivePluralCardinal(value)
        }
        if (followingNoun in masculinePersonalNominativePluralForms) {
            return spellMasculinePersonalNominativePlural(value)
        }
        if (followingNoun in feminineAccusativeSingularCountNouns && value == 1) return "jedną"
        if (followingNoun in neuterSingularCountNouns && value == 1) return "jedno"
        if (followingNoun in neuterPluralCountNouns && value == 2) return "dwa"
        if (followingNoun in feminineSingularCountNouns && value == 1) return "jedna"
        if (followingNoun in femininePluralCountNouns) {
            if (value == 2) return "dwie"
            // In a bounded nominative/accusative plural context, only the final
            // component ending in 2 takes the feminine form "dwie" (except 12).
            if (value > 2 && value % 10 == 2 && value % 100 != 12) {
                return "${spellCardinal(value - 2, null)} dwie"
            }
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
        val last = number.last().digitToInt()
        val lastTwo = if (number.length == 1) last else number[number.lastIndex - 1].digitToInt() * 10 + last
        return when {
            last == 1 && number.indexOfFirst { it != '0' } == number.lastIndex -> forms.singular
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
