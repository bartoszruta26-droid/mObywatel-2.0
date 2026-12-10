// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.tts.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TtsPolishTextNormalizerTest {
    @Test fun repeatedMixedCountNormalizationPreservesTextAndSourceMappings() {
        val source = "🧪 W 3 kuwetach, z 22 pipetami i 21 pipetami. Przyjrzano się 2 probówkom."
        val expected = "🧪 W trzech kuwetach, z dwudziestoma dwiema pipetami i 21 pipetami. Przyjrzano się dwóm probówkom."
        val first = TtsPolishTextNormalizer.normalize(source)
        assertEquals(expected, first.text)
        TtsPolishTextNormalizer.normalize("Tekst bez liczb.")
        val second = TtsPolishTextNormalizer.normalize(source)
        assertEquals(first.text, second.text)
        assertEquals(first.mappings, second.mappings)
        assertEquals(source.indexOf("22") until source.indexOf("22") + 2,
            second.sourceRangeForOutput(expected.indexOf("dwudziestoma"), expected.indexOf("dwudziestoma") + "dwudziestoma dwiema".length))
    }

    @Test fun inflectsFeminineLaboratoryEquipmentAndKeepsUncertainCountsNumeric() {
        val source = "🧪 W 3 kuwetach, z 22 pipetami i 21 pipetami. Przyjrzano się 2 probówkom."
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals("🧪 W trzech kuwetach, z dwudziestoma dwiema pipetami i 21 pipetami. Przyjrzano się dwóm probówkom.", result.text)
        val numeral = "dwudziestoma dwiema"
        val outputStart = result.text.indexOf(numeral)
        val digits = source.indexOf("22")
        assertEquals(digits until digits + 2, result.sourceRangeForOutput(outputStart, outputStart + numeral.length))
    }

    @Test fun inflectsDativeAndInstrumentalForClinicalMeasurementsAndStructures() {
        val source = "😀 Przyjrzano się 22 wynikom i 3 stawom. Porównano z 2 pomiarami i 21 wynikami."
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals(
            "😀 Przyjrzano się dwudziestu dwóm wynikom i trzem stawom. Porównano z dwoma pomiarami i 21 wynikami.",
            result.text
        )
        val start = result.text.indexOf("dwudziestu")
        val digits = source.indexOf("22")
        assertEquals(digits until digits + 2, result.sourceRangeForOutput(start, start + "dwudziestu dwóm".length))
    }

    @Test fun mapsAbbreviatedLabelSeparatelyFromTimeIncludingAdjacentAndSpacedInput() {
        for (gap in listOf("", " ", "   ")) {
            val source = "😀 O godz.${gap}08:05"
            val result = TtsPolishTextNormalizer.normalize(source)
            assertEquals("😀 O godzinie ósmej zero pięć", result.text)
            val labelStart = source.indexOf("O godz.")
            assertEquals(labelStart until labelStart + "O godz.".length,
                result.sourceRangeForOutput(result.text.indexOf("godzinie"), result.text.indexOf("godzinie") + "godzinie".length))
            assertEquals(source.indexOf("08:05") until source.length,
                result.sourceRangeForOutput(result.text.indexOf("ósmej"), result.text.length))
        }
    }

    @Test fun inflectsClinicalMasculineLocativesAndMapsOnlyTheNumber() {
        val source = "😀 W 22 wynikach, 3 pomiarach i 21 stawach."
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals("😀 W dwudziestu dwóch wynikach, trzech pomiarach i 21 stawach.", result.text)
        val start = result.text.indexOf("dwudziestu")
        val digits = source.indexOf("22")
        assertEquals(digits until digits + 2, result.sourceRangeForOutput(start, start + "dwudziestu dwóch".length))
    }

    @Test fun expandsOnlyExplicitlySupportedPolishAbbreviations() {
        val result = TtsPolishTextNormalizer.normalize(
            "Wyniki, m.in. ciśnienie, np. 120/80, tzn. wartości pomiaru itd."
        )
        assertEquals(
            "Wyniki, między innymi ciśnienie, na przykład 120/80, to znaczy wartości pomiaru i tak dalej",
            result.text
        )
    }

    @Test fun preservesUnknownAbbreviationsNamesNumbersAndPunctuation() {
        val source = "dr n. med. Anna Kowalska, ul. Łąkowa 7, 12.05.2026, 5 mg."
        assertEquals(
            "dr n. med. Anna Kowalska, ul. Łąkowa 7, 12.05.2026, 5 miligramów.",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun recognizesNonBreakingSpacesWithoutMovingSourceOffsets() {
        for (space in listOf("\u00a0", "\u202f")) {
            val source = "😀 2${space}mg${space}/${space}kg"
            val result = TtsPolishTextNormalizer.normalize(source)
            assertEquals("😀 2${space}miligramy na kilogram", result.text)
            val word = result.text.indexOf("miligramy")
            assertEquals(source.indexOf("mg") until source.length, result.sourceRangeForOutput(word, result.text.length))
            assertEquals(word - 1 until word, result.sourceRangeForOutput(word - 1, word))
            val range = "2${space}mg${space}–${space}4${space}mg"
            assertEquals(range, TtsPolishTextNormalizer.normalize(range).text)
        }
    }

    @Test fun groupedMeasurementsKeepEveryDigitAndSeparator() {
        for (space in listOf(" ", "\u00a0", "\u202f")) {
            for (number in listOf("1${space}234", "12${space}345${space}678", "123${space}456,78")) {
                val source = "😀 $number${space}mg/kg"
                val result = TtsPolishTextNormalizer.normalize(source)
                assertEquals(source, result.text)
                assertEquals(3 until source.length, result.sourceRangeForOutput(3, source.length))
            }
        }
    }

    @Test fun groupedQuantitiesAreNeverInflectedFromJustTheirLastThreeDigits() {
        for (space in listOf(" ", "\u00a0", "\u202f")) {
            for (quantity in listOf("1${space}001", "12${space}002", "2${space}001,5")) {
                val source = "🧪 " + quantity + space + "mg"
                val result = TtsPolishTextNormalizer.normalize(source)
                assertEquals(source, result.text)
                assertEquals(3 until source.length, result.sourceRangeForOutput(3, source.length))
            }
        }
        assertEquals("2 miligramy", TtsPolishTextNormalizer.normalize("2 mg").text)
    }

    @Test fun expandsUnitsWithPolishNumeralInflection() {
        val source = "1 mg, 2 mg, 4 mg, 5 mg, 12 mg, 14 mg, 21 mg, 22 mg, 24 mg, 25 mg, 101 mg, 102 mg, 112 mg, 121 mg, 1,5 mg"
        assertEquals(
            "1 miligram, 2 miligramy, 4 miligramy, 5 miligramów, 12 miligramów, 14 miligramów, 21 miligramów, 22 miligramy, 24 miligramy, 25 miligramów, 101 miligramów, 102 miligramy, 112 miligramów, 121 miligramów, 1,5 miligramu",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun expandsCommonClinicalAndMeasurementUnits() {
        val source = "120 mmHg; 37,5 °C; 500 ml; 2 kg; 3 cm; 4 µg"
        assertEquals(
            "120 milimetrów słupa rtęci; 37,5 stopnia Celsjusza; 500 mililitrów; 2 kilogramy; 3 centymetry; 4 mikrogramy",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun leavesUnknownUnitsAndUnattachedUnitsUnchanged() {
        val source = "5 xyz, xyz, mg, 5 mg/dl-extra, 5 mmol/mol"
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun doesNotExpandUnitsInsideAlphanumericTokens() {
        val source = "5 mg2, 5 mg_foo, 5 mgfoo"
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
        assertEquals(
            "5 miligramów na decylitr",
            TtsPolishTextNormalizer.normalize("5 mg/dl").text
        )
    }

    @Test fun expandsOnlyWhitelistedCompoundClinicalUnits() {
        val source = "1 mg/dl, 2 mg/dl, 22 mg/dl, 5 mg/kg, 1,5 mg/kg/dobę, 2 ml/h, 5 mmol/l"
        assertEquals(
            "1 miligram na decylitr, 2 miligramy na decylitr, 22 miligramy na decylitr, " +
                "5 miligramów na kilogram, 1,5 miligramu na kilogram masy ciała na dobę, " +
                "2 mililitry na godzinę, 5 milimoli na litr",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun expandsWhitelistedLaboratoryCompoundUnitsWithPolishInflection() {
        val source = "1 µmol/l, 2 μmol/l, 5 umol/l, 1,5 ng/ml, 12 ng/ml, 22 ng/ml, " +
            "2 mEq/l, 5 IU/ml, 1 U/l, 2 U/l, 5 U/l, 2,5 U/l"
        assertEquals(
            "1 mikromol na litr, 2 mikromole na litr, 5 mikromoli na litr, " +
                "1,5 nanogramu na mililitr, 12 nanogramów na mililitr, 22 nanogramy na mililitr, " +
                "2 miliekwiwalenty na litr, 5 jednostek międzynarodowych na mililitr, " +
                "1 jednostka na litr, 2 jednostki na litr, 5 jednostek na litr, 2,5 jednostki na litr",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun expandsLaboratoryCompoundUnitsWithOptionalSlashSpacing() {
        val source = "2 µmol / l; 2 ng / ml; 3 mEq / l; 4 IU / ml; 5 U / l"
        assertEquals(
            "2 mikromole na litr; 2 nanogramy na mililitr; 3 miliekwiwalenty na litr; " +
                "4 jednostki międzynarodowe na mililitr; 5 jednostek na litr",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun preservesUnknownLaboratoryUnitsAndRangesWithoutPartialExpansion() {
        val source = "5 µmol/mol, 5 ng/mg, 5 mEq/kg, 5 IU/l/min, 5 U/ml, " +
            "5–10 µmol/l, od 5 ng/ml do 10 ng/ml, między 2 a 4 mEq/l"
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun mapsExpandedLaboratoryCompoundUnitToExactUtf16TokenAfterSupplementaryCharacter() {
        val source = "😀 Wynik 5 µmol/l"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals("😀 Wynik 5 mikromoli na litr", result.text)
        val spokenStart = result.text.indexOf("mikromoli")
        val mapped = result.sourceRangeForOutput(spokenStart, result.text.length)
        assertEquals(source.indexOf("µmol/l"), mapped.first)
        assertEquals(source.length, mapped.last + 1)
    }

    @Test fun expandsWhitelistedCompoundUnitsWithOptionalSlashSpacing() {
        val source = "1 mg / dL; 2 mg / kg; 1,5 mL / h"
        assertEquals(
            "1 miligram na decylitr; 2 miligramy na kilogram; 1,5 mililitra na godzinę",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun ambiguousUnitCasePreservesNumbersAndEveryUtf16Offset() {
        val source = "🧪 2 Mg, 5 ML, 1 MG / DL, 1,5 ML / H, 3 Mmol/L, 4 ng/ML"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals(source, result.text)
        var offset = 0
        while (offset < source.length) {
            val end = source.offsetByCodePoints(offset, 1)
            assertEquals(offset until end, result.sourceRangeForOutput(offset, end))
            offset = end
        }
        assertThrows(IllegalArgumentException::class.java) { result.sourceRangeForOutput(0, 1) }
        assertEquals("2 miligramy, 5 mililitrów, 3 milimole na litr",
            TtsPolishTextNormalizer.normalize("2 mg, 5 mL, 3 mmol/L").text)
    }

    @Test fun preservesUnlistedCompoundUnitsRatiosAndRanges() {
        val source = "120/80 mmHg, 5 mg/24h, 5 mg/kg/min, 5 mg / kg / min, " +
            "5 mg/kg/dobę-extra, 5 mmol/mol, 120/80 mg/dl, " +
            "5–10 mg/kg, od 5 mg/kg do 10 mg/kg, między 2 a 4 ml/h"
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun mapsExpandedCompoundClinicalUnitToExactUtf16TokenAfterSupplementaryCharacter() {
        val source = "😀 Dawka 1,5 mg/kg/dobę"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals(
            "😀 Dawka 1,5 miligramu na kilogram masy ciała na dobę",
            result.text
        )
        val spokenStart = result.text.indexOf("miligramu")
        val mapped = result.sourceRangeForOutput(spokenStart, result.text.length)
        assertEquals(source.indexOf("mg/kg/dobę"), mapped.first)
        assertEquals(source.length, mapped.last + 1)
    }

    @Test fun separatesAttachedExpandedUnitsAndMapsNumbersIndependently() {
        val source = "🧪 2mg, 1,5ml/h"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals("🧪 2 miligramy, 1,5 mililitra na godzinę", result.text)
        val digits = source.indexOf("1,5")
        val outputDigits = result.text.indexOf("1,5")
        assertEquals(digits until digits + 3, result.sourceRangeForOutput(outputDigits, outputDigits + 3))
        assertEquals(source.indexOf("ml/h") until source.length,
            result.sourceRangeForOutput(outputDigits + 3, result.text.length))
    }

    @Test fun choosesMeasurementAgreementFromDigitsWithoutIntegerOverflow() {
        val prefix = "9".repeat(80)
        for ((digits, spoken) in listOf(
            "0001" to "miligram", "0011" to "miligramów",
            prefix + "12" to "miligramów", prefix + "22" to "miligramy"
        )) {
            assertEquals("$digits $spoken", TtsPolishTextNormalizer.normalize("$digits mg").text)
        }
    }

    @Test fun keepsDashedRangesWhenTheLowerBoundCarriesAUnit() {
        val source = "🧪 2mg–4mg, 1,5 ml/h — 3 ml/h, 5 mg - 10"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals(source, result.text)
        val upper = source.indexOf("4mg")
        assertEquals(upper until upper + 3, result.sourceRangeForOutput(upper, upper + 3))
    }

    @Test fun preservesBothEndpointsOfRangesWithAttachedUnits() {
        val source = "🧪 od 2mg do 4mg, między 1,5mg/kg a 3mg/kg"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals(source, result.text)
        val start = source.lastIndexOf("3mg/kg")
        assertEquals(start until source.length, result.sourceRangeForOutput(start, source.length))
    }

    @Test fun keepsTextualNumericRangesAndClinicalDoseUnitsUnchanged() {
        val source = "od 5 do 10 mg, od 5 mg do 10 mg, od 0,5 do 1,5 ml, między 8 a 16, między 2 a 4 godziny, między 5 mg a 10 mg"
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun keepsDatesWithNamedMonthsAndYearSuffixesNumeric() {
        val source = "1 maja 2026, 22 grudnia 2026 roku, 5 stycznia, 2026 roku, 2026 r."
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun preservesAddressNumbersAndUnsupportedUnitLikeTokens() {
        val source = "ul. Łąkowa 7, 5 xyz, 5 km, 5 mg2, 5 mg_foo, 5 mgfoo"
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun readsNumbersBeforeExplicitShortCountNouns() {
        assertEquals(
            "Mam pięć dni i pięć lat",
            TtsPolishTextNormalizer.normalize("Mam 5 dni i 5 lat").text
        )
    }

    @Test fun spellsStandaloneIntegersInPolishCardinalForm() {
        val source = "Mam 0, 1, 2, 9, 10, 11, 19, 20, 21, 34, 100, 101, 999, 1000, 2000, 5000, 9999 osób"
        assertEquals(
            "Mam zero, jeden, dwa, dziewięć, dziesięć, jedenaście, dziewiętnaście, dwadzieścia, dwadzieścia jeden, trzydzieści cztery, sto, sto jeden, dziewięćset dziewięćdziesiąt dziewięć, tysiąc, dwa tysiące, pięć tysięcy, dziewięć tysięcy dziewięćset dziewięćdziesiąt dziewięć osób",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun usesExplicitFeminineFormsForOneAndTwoBeforeKnownFeminineNouns() {
        val source = "1 osoba, 2 osoby, 3 osoby, 4 osoby, 1 godzina, 2 tabletki"
        assertEquals(
            "jedna osoba, dwie osoby, trzy osoby, cztery osoby, jedna godzina, dwie tabletki",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun usesExplicitNeuterFormsForOneAndTwoBeforeKnownNeuterNouns() {
        val source = "1 badanie, 2 badania, 1 miejsce, 2 miejsca, 1 urządzenie, 2 urządzenia"
        assertEquals(
            "jedno badanie, dwa badania, jedno miejsce, dwa miejsca, jedno urządzenie, dwa urządzenia",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun usesFeminineDualFormInCompoundCardinalsEndingInTwo() {
        val source = "22 godziny, 32 minuty, 42 sekundy, 102 tabletki, 122 kapsułki, 202 dawki, 1002 krople, 9992 jednostki"
        assertEquals(
            "dwadzieścia dwie godziny, trzydzieści dwie minuty, czterdzieści dwie sekundy, sto dwie tabletki, sto dwadzieścia dwie kapsułki, dwieście dwie dawki, tysiąc dwie krople, dziewięć tysięcy dziewięćset dziewięćdziesiąt dwie jednostki",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun inflectsMasculinePersonalClinicalCountsOnlyInSupportedForms() {
        val source = "1 pacjent, 2 pacjentów, 5 lekarzy, 22 terapeutów, 102 ratowników, 2002 fizjoterapeutów"
        assertEquals(
            "jeden pacjent, dwóch pacjentów, pięciu lekarzy, dwudziestu dwóch terapeutów, stu dwóch ratowników, dwa tysiące dwóch fizjoterapeutów",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun inflectsExplicitMasculinePersonalNominativePluralAndInstrumentalForms() {
        val source = "2 pacjenci, 3 lekarze, 4 terapeuci, 22 pacjenci, 23 lekarze, 24 terapeuci, 5 pacjenci, 2 pacjentami, 3 lekarzach, 2 dzieci"
        assertEquals(
            "dwaj pacjenci, trzej lekarze, czterej terapeuci, 22 pacjenci, 23 lekarze, 24 terapeuci, 5 pacjenci, dwoma pacjentami, trzech lekarzach, 2 dzieci",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun preservesMasculinePersonalGenitivePluralForCompoundCounts() {
        val source = "2 pacjentów, 3 lekarzy, 4 terapeutów, 22 pacjentów"
        assertEquals(
            "dwóch pacjentów, trzech lekarzy, czterech terapeutów, dwudziestu dwóch pacjentów",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun mapsMasculinePersonalNominativePluralCardinalsToExactUtf16SourceDigits() {
        val source = "😀 W oddziale: 2 pacjenci i 3 lekarze."
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals("😀 W oddziale: dwaj pacjenci i trzej lekarze.", result.text)

        val firstStart = result.text.indexOf("dwaj")
        val firstRange = result.sourceRangeForOutput(firstStart, firstStart + "dwaj".length)
        assertEquals(source.indexOf("2 pacjenci"), firstRange.first)
        assertEquals(source.indexOf("2 pacjenci") + 1, firstRange.last + 1)

        val secondStart = result.text.indexOf("trzej")
        val secondRange = result.sourceRangeForOutput(secondStart, secondStart + "trzej".length)
        assertEquals(source.indexOf("3 lekarze"), secondRange.first)
        assertEquals(source.indexOf("3 lekarze") + 1, secondRange.last + 1)
    }

    @Test fun inflectsFeminineClinicalRolesAndInstrumentalMasculinePersonalForms() {
        val source = "1 pacjentka, 2 pacjentki, 5 pielęgniarek, 22 terapeutki, 2 pacjentami, 2 lekarze, 2 dzieci"
        assertEquals(
            "jedna pacjentka, dwie pacjentki, pięć pielęgniarek, dwadzieścia dwie terapeutki, dwoma pacjentami, dwaj lekarze, 2 dzieci",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun keepsNeuterCompoundCardinalsInTheirExistingDwaForm() {
        val source = "22 badania, 102 miejsca, 122 urządzenia"
        assertEquals(
            "dwadzieścia dwa badania, sto dwa miejsca, sto dwadzieścia dwa urządzenia",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun keepsGenitivePluralForTeenEndingCompoundCardinals() {
        val source = "112 godzin, 212 minut, 312 badań"
        assertEquals(
            "sto dwanaście godzin, dwieście dwanaście minut, trzysta dwanaście badań",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }


    @Test fun inflectsSupportedGenitivePluralLowEndingsAndPreservesMismatchedCases() {
        val source = "21 godziny, 25 tabletki, 5 osoba, 22 osób, 22 godzin, 22 godzinom, 22 godzinami, 22 godzinach, 5 badania, 22 badań, 22 badaniu"
        assertEquals(
            "21 godziny, 25 tabletki, 5 osoba, dwudziestu dwóch osób, dwudziestu dwóch godzin, dwudziestu dwóm godzinom, dwudziestoma dwiema godzinami, dwudziestu dwóch godzinach, 5 badania, dwudziestu dwóch badań, 22 badaniu",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun keepsCompoundDatesAndTimesAsNumericTokens() {
        val source = "22.12.2026, 2026-12-22, 22:30, 08:22, 22/24"
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun keepsExplicitDateAndTimeLabelContextsNumeric() {
        val source = "dnia 22, dn. 5, data: 12, z dnia 2, w dniu 3, rok 2026, termin wizyty: 4, 5 dnia, 6 dzień, godz. 8, godzina 9, o godzinie 10, 8 rano, 7 wieczorem, 6 w nocy, 5 po południu, 4 nad ranem, 8 godz., 9 godz."
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun expandsOnlyExplicitFeminineAccusativeSingularForOne() {
        val source = "1 osobę, 1 kobietę, 1 godzinę, 1 minutę, 1 sekundę, 1 tabletkę, 1 kapsułkę, 1 dawkę, 1 kroplę, 1 łyżkę, 1 szklankę, 1 stronę, 1 grupę, 1 jednostkę, 1 pacjentkę, 1 lekarkę, 1 pielęgniarkę, 1 diagnostkę, 1 terapeutkę, 1 fizjoterapeutkę"
        assertEquals(
            "jedną osobę, jedną kobietę, jedną godzinę, jedną minutę, jedną sekundę, jedną tabletkę, jedną kapsułkę, jedną dawkę, jedną kroplę, jedną łyżkę, jedną szklankę, jedną stronę, jedną grupę, jedną jednostkę, jedną pacjentkę, jedną lekarkę, jedną pielęgniarkę, jedną diagnostkę, jedną terapeutkę, jedną fizjoterapeutkę",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun preservesOtherFeminineCasesAndUnsupportedAccusativeValues() {
        val source = "2 osobę, 2 kobietę, 2 godzinę, 2 minutę, 1 osobą, 1 kobietą, 1 godziną, 1 dawką, 1 położną, 2 minutą, 3 badaniem, 4 miejscem, 5 dziecka, 6 dziecku, 7 dzieckiem, 8 dzieciom, 9 dziećmi, 10 dzieciach"
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun inflectsOneInExplicitGenitiveSingularCountContexts() {
        val source = "1 osoby, 1 kobiety, 1 godziny, 1 tabletki, 1 pacjentki, 1 położnej, " +
            "1 pacjenta, 1 lekarza, 1 badania, 1 miejsca, 1 dziecka"
        assertEquals(
            "jednej osoby, jednej kobiety, jednej godziny, jednej tabletki, jednej pacjentki, " +
                "jednej położnej, jednego pacjenta, jednego lekarza, jednego badania, " +
                "jednego miejsca, jednego dziecka",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun inflectsUnambiguousGenitivePluralAndPreservesOtherObliqueCases() {
        val source = "1 osobie, 1 osobą, 1 godzinom, 1 badaniu, 1 pacjentowi, 1 pacjentem, " +
            "2 osób, 2 badań, 2 osoby, 2 badania, 2 pacjentów, 2 położnej, 2 dziecka, 2 pacjenta"
        assertEquals(
            "1 osobie, 1 osobą, 1 godzinom, 1 badaniu, 1 pacjentowi, 1 pacjentem, " +
                "dwóch osób, dwóch badań, dwie osoby, dwa badania, dwóch pacjentów, " +
                "2 położnej, 2 dziecka, 2 pacjenta",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun mapsGenitiveSingularNumeralsToExactUtf16DigitsAfterSupplementaryCharacters() {
        val source = "😀 1 osoby; 1 pacjenta; 1 badania"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals("😀 jednej osoby; jednego pacjenta; jednego badania", result.text)

        val feminineStart = result.text.indexOf("jednej")
        val feminineRange = result.sourceRangeForOutput(feminineStart, feminineStart + "jednej".length)
        assertEquals(source.indexOf("1 osoby"), feminineRange.first)
        assertEquals(source.indexOf("1 osoby") + 1, feminineRange.last + 1)

        val masculineStart = result.text.indexOf("jednego pacjenta")
        val masculineRange = result.sourceRangeForOutput(
            masculineStart,
            masculineStart + "jednego".length
        )
        assertEquals(source.indexOf("1 pacjenta"), masculineRange.first)
        assertEquals(source.indexOf("1 pacjenta") + 1, masculineRange.last + 1)

        val neuterStart = result.text.indexOf("jednego badania")
        val neuterRange = result.sourceRangeForOutput(
            neuterStart,
            neuterStart + "jednego".length
        )
        assertEquals(source.indexOf("1 badania"), neuterRange.first)
        assertEquals(source.indexOf("1 badania") + 1, neuterRange.last + 1)
    }

    @Test fun mapsFeminineAccusativeCardinalToExactUtf16SourceDigitRange() {
        val source = "😀 Podano 1 pacjentkę i 1 tabletkę."
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals("😀 Podano jedną pacjentkę i jedną tabletkę.", result.text)
        val spokenStart = result.text.indexOf("jedną")
        val mapped = result.sourceRangeForOutput(spokenStart, spokenStart + "jedną".length)
        assertEquals(source.indexOf("1 pacjentkę"), mapped.first)
        assertEquals(source.indexOf("1 pacjentkę") + 1, mapped.last + 1)
    }

    @Test fun supportsGenitivePluralKropliWithCaseAppropriateCardinals() {
        assertEquals(
            "pięć kropli, dwie krople, dwóch kropli",
            TtsPolishTextNormalizer.normalize("5 kropli, 2 krople, 2 kropli").text
        )
    }

    @Test fun mapsMasculinePersonalCompoundCardinalBackToItsExactSourceDigits() {
        val source = "Liczba pacjentów: 102 ratowników"
        val result = TtsPolishTextNormalizer.normalize(source)
        val spokenStart = result.text.indexOf("stu dwóch")
        val mapped = result.sourceRangeForOutput(spokenStart, spokenStart + "stu dwóch".length)
        assertEquals(source.indexOf("102"), mapped.first)
        assertEquals(source.indexOf("102") + 3, mapped.last + 1)
    }

    @Test fun mapsCompoundFeminineCardinalBackToItsExactSourceDigits() {
        val source = "Dawka: 122 tabletki"
        val result = TtsPolishTextNormalizer.normalize(source)
        val spokenStart = result.text.indexOf("sto dwadzieścia dwie")
        val mapped = result.sourceRangeForOutput(
            spokenStart, spokenStart + "sto dwadzieścia dwie".length
        )
        assertEquals(source.indexOf("122"), mapped.first)
        assertEquals(source.indexOf("122") + 3, mapped.last + 1)
    }


    @Test fun keepsMasculineAndUnknownContextsOnTheExistingBoundedRule() {
        assertEquals(
            "jeden rok, 2 xyz",
            TtsPolishTextNormalizer.normalize("1 rok, 2 xyz").text
        )
    }

    @Test fun expandsOnlyValidLabelledDatesWithPolishGenitiveMonthNames() {
        val source = "Data urodzenia: 5 maja 2026; dnia 21 listopada 2026 r.; termin wizyty: 1 stycznia"
        assertEquals(
            "Data urodzenia: piątego maja 2026; dnia dwudziestego pierwszego listopada 2026 r.; termin wizyty: pierwszego stycznia",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun preservesUnlabelledAndInvalidCalendarDates() {
        val source = "5 maja 2026; rok 5 maja 2026; data: 005 maja 2026; data: 31 kwietnia 2026; data: 29 lutego 1900; data: 29 lutego 10000; data: 29 lutego 0000; data: 29 lutego 2024"
        assertEquals(
            "5 maja 2026; rok 5 maja 2026; data: 005 maja 2026; data: 31 kwietnia 2026; data: 29 lutego 1900; data: 29 lutego 10000; data: 29 lutego 0000; data: dwudziestego dziewiątego lutego 2024",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun expandsOnlyValidLabelledPolishDottedDates() {
        val source = "Data urodzenia: 05.03.2026; dnia 29.02.2024; termin wizyty: 1.01.2026"
        assertEquals(
            "Data urodzenia: piątego marca 2026; dnia dwudziestego dziewiątego lutego 2024; termin wizyty: pierwszego stycznia 2026",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun preservesUnlabelledAndInvalidDottedDates() {
        val source = "05.03.2026; data: 31.04.2026; data: 29.02.1900; data: 00.03.2026; data: 05.13.2026"
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun mapsExpandedDottedDateToExactUtf16SourceRangeAfterSupplementaryCharacter() {
        val source = "😀 Data: 05.03.2026"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals("😀 Data: piątego marca 2026", result.text)
        val spokenStart = result.text.indexOf("piątego marca 2026")
        val dayStart = source.indexOf("05")
        val monthStart = source.indexOf("03")
        val yearStart = source.indexOf("2026")
        val monthOutput = result.text.indexOf("marca")
        assertEquals(dayStart until dayStart + 2, result.sourceRangeForOutput(spokenStart, spokenStart + 1))
        assertEquals(monthStart until monthStart + 2, result.sourceRangeForOutput(monthOutput + 1, monthOutput + 2))
        assertEquals(monthStart - 1 until monthStart, result.sourceRangeForOutput(monthOutput - 1, monthOutput))
        assertEquals(yearStart + 2 until yearStart + 3, result.sourceRangeForOutput(result.text.length - 2, result.text.length - 1))
        val mapped = result.sourceRangeForOutput(
            spokenStart, spokenStart + "piątego marca 2026".length
        )
        assertEquals(source.indexOf("05.03.2026"), mapped.first)
        assertEquals(source.indexOf("05.03.2026") + "05.03.2026".length, mapped.last + 1)
    }

    @Test fun mapsExpandedDateOrdinalToExactUtf16DayDigitsAfterSupplementaryCharacter() {
        val source = "😀 Data urodzenia: 05 marca 2026"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals("😀 Data urodzenia: piątego marca 2026", result.text)
        val spokenStart = result.text.indexOf("piątego")
        val mapped = result.sourceRangeForOutput(spokenStart, spokenStart + "piątego".length)
        assertEquals(source.indexOf("05"), mapped.first)
        assertEquals(source.indexOf("05") + 2, mapped.last + 1)
    }

    @Test fun leavesDatesDecimalsRatiosTimesAndOutOfRangeIntegersUnchanged() {
        val source = "12.05.2026, 1,5, 0,25, 120/80, 08:30, 10000"
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun expandsOnlyExplicitlyLabelled24HourTimesWithCaseAgreement() {
        val source = "Godzina 08:30; godz. 9:05; o godzinie 14:00; o godz. 21:45; godzina 01:00; godzina 8:05"
        assertEquals(
            "Godzina ósma trzydzieści; godzina dziewiąta zero pięć; o godzinie czternastej; o godzinie dwudziestej pierwszej czterdzieści pięć; godzina pierwsza; godzina ósma zero pięć",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun preservesUnlabelledInvalidAndSecondsBasedTimes() {
        val source = "08:30; godzina 00:30; godzina 24:00; godzina 08:60; godzina 08:30:45; 2026-11-30T08:30; godzina 8:5"
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun mapsExpandedAbbreviatedLabelledTimeToExactUtf16SourceRangeAfterSupplementaryCharacter() {
        val source = "😀 O godz. 08:05"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals("😀 O godzinie ósmej zero pięć", result.text)
        val spokenStart = result.text.indexOf("O godzinie")
        val mapped = result.sourceRangeForOutput(
            spokenStart, result.text.length
        )
        assertEquals(source.indexOf("O godz."), mapped.first)
        assertEquals(source.length, mapped.last + 1)
    }


    @Test fun preservesNumbersBeforeSupportedMeasurementUnits() {
        val source = "5 mg, 37,5 °C, 120 mmHg"
        assertEquals(
            "5 miligramów, 37,5 stopnia Celsjusza, 120 milimetrów słupa rtęci",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun mapsSpokenIntegerBackToItsExactSourceDigits() {
        val source = "Wynik: 42 punktów"
        val result = TtsPolishTextNormalizer.normalize(source)
        val spokenStart = result.text.indexOf("czterdzieści dwa")
        val mapped = result.sourceRangeForOutput(spokenStart, spokenStart + "czterdzieści dwa".length)
        assertEquals(source.indexOf("42"), mapped.first)
        assertEquals(source.indexOf("42") + 2, mapped.last + 1)
    }

    @Test fun preservesPolishDiacriticsAndAppliesSimpleSourceCasing() {
        assertEquals(
            "Między innymi Łódź; NA PRZYKŁAD żółć.",
            TtsPolishTextNormalizer.normalize("M.in. Łódź; NP. żółć.").text
        )
    }

    @Test fun mapsExpandedPhraseToCompleteAbbreviationSourceRange() {
        val source = "A np. B"
        val result = TtsPolishTextNormalizer.normalize(source)
        val phraseStart = result.text.indexOf("na przykład")
        val mapped = result.sourceRangeForOutput(phraseStart, phraseStart + "na przykład".length)
        assertEquals(source.indexOf("np."), mapped.first)
        assertEquals(source.indexOf("np.") + "np.".length, mapped.last + 1)
    }

    @Test fun mapsExpandedUnitToUnitTokenWithoutStealingNumericPrefix() {
        val source = "Dawka 5 mg dziennie"
        val result = TtsPolishTextNormalizer.normalize(source)
        val phraseStart = result.text.indexOf("miligramów")
        val mapped = result.sourceRangeForOutput(phraseStart, phraseStart + "miligramów".length)
        assertEquals(source.indexOf("mg"), mapped.first)
        assertEquals(source.indexOf("mg") + 2, mapped.last + 1)
    }

    @Test fun unchangedRunsKeepExactUtf16SourceOffsets() {
        val source = "Łódź 😀 np. test"
        val result = TtsPolishTextNormalizer.normalize(source)
        val suffixStart = result.text.indexOf(" test")
        val mapped = result.sourceRangeForOutput(suffixStart, result.text.length)
        assertEquals(source.indexOf(" test"), mapped.first)
        assertEquals(source.length, mapped.last + 1)
    }

    @Test fun doesNotExpandAbbreviationInsideAnotherWord() {
        val source = "xnp. oraz np. przykład"
        assertEquals("xnp. oraz na przykład przykład", TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun sourceRangeLookupRejectsOffsetsInsideSupplementaryCharacter() {
        val result = TtsPolishTextNormalizer.normalize("😀 np. test")

        assertThrows(IllegalArgumentException::class.java) {
            result.sourceRangeForOutput(0, 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            result.sourceRangeForOutput(1, 2)
        }

        val completeEmoji = result.sourceRangeForOutput(0, 2)
        assertEquals(0, completeEmoji.first)
        assertEquals(1, completeEmoji.last)
    }

    @Test fun unchangedSupplementaryCharactersAfterReplacementKeepExactUtf16Ranges() {
        val source = "😀 np. 🧪"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals("😀 na przykład 🧪", result.text)

        val emojiStart = result.text.indexOf("🧪")
        val mapped = result.sourceRangeForOutput(emojiStart, emojiStart + 2)
        assertEquals(source.indexOf("🧪"), mapped.first)
        assertEquals(source.indexOf("🧪") + 2, mapped.last + 1)
    }

    @Test fun rejectsMalformedUtf16() {
        assertThrows(IllegalArgumentException::class.java) {
            TtsPolishTextNormalizer.normalize("tekst\uD800")
        }
    }

    @Test fun emptyInputProducesNoMappings() {
        val result = TtsPolishTextNormalizer.normalize("")
        assertEquals("", result.text)
        assertEquals(emptyList<TtsTextSourceMapping>(), result.mappings)
    }

    @Test fun inflectsExplicitClinicalAnatomyNounsByGenderAndCount() {
        val source = "1 nerki, 2 nerki, 5 nerek, 1 tętnicy, 2 tętnice, 5 tętnic, 1 kości, 2 kości, 5 kości, 12 kości, 25 kości, 1 komórki, 2 komórki, 5 komórek"
        assertEquals(
            "jednej nerki, dwie nerki, pięć nerek, jednej tętnicy, dwie tętnice, pięć tętnic, jednej kości, dwie kości, pięć kości, dwanaście kości, dwadzieścia pięć kości, jednej komórki, dwie komórki, pięć komórek",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun inflectsExplicitClinicalNeuterNounsAcrossGenitiveAndPluralForms() {
        val source = "1 stężenia, 2 stężenia, 5 stężeń, 1 wkłucia, 2 wkłucia, 5 wkłuć, 1 zakażenia, 2 zakażenia, 5 zakażeń"
        assertEquals(
            "jednego stężenia, dwa stężenia, pięć stężeń, jednego wkłucia, dwa wkłucia, pięć wkłuć, jednego zakażenia, dwa zakażenia, pięć zakażeń",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun inflectsFeminineAndNeuterGenitivePluralLowEndingsIncludingCompounds() {
        val source = "2 nerek, 3 nerek, 4 nerek, 22 nerek, 23 nerek, 24 nerek, 102 nerek, 122 nerek, 1002 nerek, " +
            "2 badań, 3 badań, 4 badań, 22 badań, 23 badań, 24 badań, 112 badań, 2002 badań, 5 nerek, 25 nerek"
        assertEquals(
            "dwóch nerek, trzech nerek, czterech nerek, dwudziestu dwóch nerek, dwudziestu trzech nerek, " +
                "dwudziestu czterech nerek, stu dwóch nerek, stu dwudziestu dwóch nerek, tysiąc dwóch nerek, " +
                "dwóch badań, trzech badań, czterech badań, dwudziestu dwóch badań, dwudziestu trzech badań, " +
                "dwudziestu czterech badań, sto dwanaście badań, dwa tysiące dwóch badań, pięć nerek, dwadzieścia pięć nerek",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun inflectsClinicalCompoundCardinalsWithoutChangingNeuterAgreement() {
        val source = "22 nerki, 25 nerek, 22 stężenia, 25 stężeń"
        assertEquals(
            "dwadzieścia dwie nerki, dwadzieścia pięć nerek, dwadzieścia dwa stężenia, dwadzieścia pięć stężeń",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun preservesClinicalObliqueCasesOutsideTheExplicitLexicon() {
        val source = "2 nerce, 2 ciśnieniu, 2 wkłuciem, 2 tętnicą, 2 wątrobie"
        assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun inflectsDativePluralCardinalsForExplicitClinicalAndEverydayNouns() {
        val source = "2 osobom, 2 nerkom, 3 kobietom, 4 godzinom, 5 tabletkom, 11 badaniom, 12 stężeniom, " +
            "15 wkłuciom, 20 zaleceniom, 22 pacjentom, 25 lekarzom, 32 nerkom, 33 tętnicom, " +
            "34 komórkom, 104 badaniom, 115 wkłuciom, 200 urządzeniom, 222 pacjentom, 999 powikłaniom"
        assertEquals(
            "dwóm osobom, dwóm nerkom, trzem kobietom, czterem godzinom, pięciu tabletkom, jedenastu badaniom, " +
                "dwunastu stężeniom, piętnastu wkłuciom, dwudziestu zaleceniom, " +
                "dwudziestu dwóm pacjentom, dwudziestu pięciu lekarzom, trzydziestu dwóm nerkom, " +
                "trzydziestu trzem tętnicom, trzydziestu czterem komórkom, stu czterem badaniom, " +
                "stu piętnastu wkłuciom, dwustu urządzeniom, dwustu dwudziestu dwóm pacjentom, " +
                "dziewięciuset dziewięćdziesięciu dziewięciu powikłaniom",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun inflectsInstrumentalPluralCardinalsForExplicitClinicalAndEverydayNouns() {
        val source = "2 osobami, 2 badaniami, 2 pacjentami, 3 kobietami, 4 godzinami, 5 tabletkami, " +
            "11 badaniami, 12 stężeniami, 15 wkłuciami, 20 zaleceniami, 22 pacjentami, 25 lekarzami, " +
            "32 nerkami, 33 tętnicami, 34 komórkami, 104 badaniami, 115 wkłuciami, 200 urządzeniami, " +
            "222 pacjentami, 999 powikłaniami, 2 kośćmi, 2 rękami, 2 nogami, 2 stopami"
        assertEquals(
            "dwiema osobami, dwoma badaniami, dwoma pacjentami, trzema kobietami, czterema godzinami, pięcioma tabletkami, " +
                "jedenastoma badaniami, dwunastoma stężeniami, piętnastoma wkłuciami, dwudziestoma zaleceniami, " +
                "dwudziestoma dwoma pacjentami, dwudziestoma pięcioma lekarzami, trzydziestoma dwiema nerkami, " +
                "trzydziestoma trzema tętnicami, trzydziestoma czterema komórkami, stu czterema badaniami, " +
                "stu piętnastoma wkłuciami, dwustu urządzeniami, dwustu dwudziestoma dwoma pacjentami, " +
                "dziewięciuset dziewięćdziesięcioma dziewięcioma powikłaniami, dwiema kośćmi, dwiema rękami, " +
                "dwiema nogami, dwiema stopami",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun preservesInstrumentalPluralFormsOutsideTheBoundedRangeAndCollectiveOrAmbiguousForms() {
        val source = "1 osobami, 21 osobami, 101 badaniami, 1000 pacjentami, 2 dziećmi, " +
            "2 położnymi, 2 pacjentowi, 2 osobach, 2 nerce, 2 wkłuciem"
        assertEquals(source.replace("2 osobach", "dwóch osobach"), TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun mapsCompoundInstrumentalPluralCardinalsToExactUtf16DigitsAfterEmoji() {
        val source = "😀 122 nerkami; 😀 222 badaniami"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals(
            "😀 stu dwudziestoma dwiema nerkami; 😀 dwustu dwudziestoma dwoma badaniami",
            result.text
        )

        val firstStart = result.text.indexOf("stu dwudziestoma dwiema")
        val firstRange = result.sourceRangeForOutput(
            firstStart, firstStart + "stu dwudziestoma dwiema".length
        )
        assertEquals(source.indexOf("122 nerkami"), firstRange.first)
        assertEquals(source.indexOf("122 nerkami") + 3, firstRange.last + 1)

        val secondStart = result.text.indexOf("dwustu dwudziestoma dwoma")
        val secondRange = result.sourceRangeForOutput(
            secondStart, secondStart + "dwustu dwudziestoma dwoma".length
        )
        assertEquals(source.indexOf("222 badaniami"), secondRange.first)
        assertEquals(source.indexOf("222 badaniami") + 3, secondRange.last + 1)
    }

    @Test fun inflectsLocativePluralCardinalsForExplicitClinicalAndEverydayNouns() {
        val source = "2 osobach, 3 kobietach, 4 godzinach, 5 tabletkach, " +
            "11 badaniach, 12 stężeniach, 15 wkłuciach, 20 zaleceniach, " +
            "22 pacjentach, 25 lekarzach, 32 nerkach, 33 tętnicach, " +
            "34 komórkach, 104 badaniach, 115 wkłuciach, 200 urządzeniach, " +
            "222 pacjentach, 999 powikłaniach, 2 przeszczepieniach"
        assertEquals(
            "dwóch osobach, trzech kobietach, czterech godzinach, pięciu tabletkach, " +
                "jedenastu badaniach, dwunastu stężeniach, piętnastu wkłuciach, " +
                "dwudziestu zaleceniach, dwudziestu dwóch pacjentach, " +
                "dwudziestu pięciu lekarzach, trzydziestu dwóch nerkach, " +
                "trzydziestu trzech tętnicach, trzydziestu czterech komórkach, " +
                "stu czterech badaniach, stu piętnastu wkłuciach, " +
                "dwustu urządzeniach, dwustu dwudziestu dwóch pacjentach, " +
                "dziewięciuset dziewięćdziesięciu dziewięciu powikłaniach, dwóch przeszczepieniach",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun preservesLocativePluralFormsOutsideTheBoundedRangeAndAmbiguousOrCollectiveForms() {
        val source = "1 osobach, 21 osobach, 101 badaniach, 1000 pacjentach, " +
            "2 dzieciach, 2 położnych, 2 pacjentowi, 2 nerce, 2 wkłuciem"
        assertEquals(source.replace("2 położnych", "dwóch położnych"), TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun mapsCompoundLocativePluralCardinalsToExactUtf16DigitsAfterEmoji() {
        val source = "😀 122 nerkach; 😀 222 badaniach"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals(
            "😀 stu dwudziestu dwóch nerkach; 😀 dwustu dwudziestu dwóch badaniach",
            result.text
        )

        val firstStart = result.text.indexOf("stu dwudziestu dwóch")
        val firstRange = result.sourceRangeForOutput(
            firstStart, firstStart + "stu dwudziestu dwóch".length
        )
        assertEquals(source.indexOf("122 nerkach"), firstRange.first)
        assertEquals(source.indexOf("122 nerkach") + 3, firstRange.last + 1)

        val secondStart = result.text.indexOf("dwustu dwudziestu dwóch")
        val secondRange = result.sourceRangeForOutput(
            secondStart, secondStart + "dwustu dwudziestu dwóch".length
        )
        assertEquals(source.indexOf("222 badaniach"), secondRange.first)
        assertEquals(source.indexOf("222 badaniach") + 3, secondRange.last + 1)
    }

    @Test fun preservesDativePluralFormsOutsideTheBoundedRangeAndCollectiveNumerals() {
        val source = "1 osobom, 21 osobom, 101 badaniom, 1000 pacjentom, 2 dzieciom, " +
            "2 pacjentowi, 2 osobach, 2 pacjentach, 2 dziećmi"
        assertEquals(source.replace("2 osobach", "dwóch osobach").replace("2 pacjentach", "dwóch pacjentach"), TtsPolishTextNormalizer.normalize(source).text)
    }

    @Test fun mapsCompoundDativePluralCardinalsToExactUtf16DigitsAfterEmoji() {
        val source = "😀 122 badaniom; 😀 222 pacjentom"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals(
            "😀 stu dwudziestu dwóm badaniom; 😀 dwustu dwudziestu dwóm pacjentom",
            result.text
        )

        val firstStart = result.text.indexOf("stu dwudziestu dwóm")
        val firstRange = result.sourceRangeForOutput(
            firstStart, firstStart + "stu dwudziestu dwóm".length
        )
        assertEquals(source.indexOf("122 badaniom"), firstRange.first)
        assertEquals(source.indexOf("122 badaniom") + 3, firstRange.last + 1)

        val secondStart = result.text.indexOf("dwustu dwudziestu dwóm")
        val secondRange = result.sourceRangeForOutput(
            secondStart, secondStart + "dwustu dwudziestu dwóm".length
        )
        assertEquals(source.indexOf("222 pacjentom"), secondRange.first)
        assertEquals(source.indexOf("222 pacjentom") + 3, secondRange.last + 1)
    }

    @Test fun mapsClinicalGenitiveSingularExpansionsToExactUtf16DigitsAfterEmoji() {
        val source = "😀 1 nerki; 😀 1 stężenia"
        val result = TtsPolishTextNormalizer.normalize(source)

        val feminineStart = result.text.indexOf("jednej")
        val feminineRange = result.sourceRangeForOutput(feminineStart, feminineStart + "jednej".length)
        assertEquals(source.indexOf("1 nerki"), feminineRange.first)
        assertEquals(source.indexOf("1 nerki") + 1, feminineRange.last + 1)

        val neuterStart = result.text.indexOf("jednego")
        val neuterRange = result.sourceRangeForOutput(neuterStart, neuterStart + "jednego".length)
        assertEquals(source.indexOf("1 stężenia"), neuterRange.first)
        assertEquals(source.indexOf("1 stężenia") + 1, neuterRange.last + 1)
    }

    @Test fun mapsCompoundGenitivePluralCardinalsToExactUtf16DigitsAfterEmoji() {
        val source = "😀 22 nerek; 😀 122 badań"
        val result = TtsPolishTextNormalizer.normalize(source)
        assertEquals("😀 dwudziestu dwóch nerek; 😀 stu dwudziestu dwóch badań", result.text)

        val feminineStart = result.text.indexOf("dwudziestu dwóch")
        val feminineRange = result.sourceRangeForOutput(
            feminineStart, feminineStart + "dwudziestu dwóch".length
        )
        assertEquals(source.indexOf("22 nerek"), feminineRange.first)
        assertEquals(source.indexOf("22 nerek") + 2, feminineRange.last + 1)

        val neuterStart = result.text.indexOf("stu dwudziestu dwóch")
        val neuterRange = result.sourceRangeForOutput(
            neuterStart, neuterStart + "stu dwudziestu dwóch".length
        )
        assertEquals(source.indexOf("122 badań"), neuterRange.first)
        assertEquals(source.indexOf("122 badań") + 3, neuterRange.last + 1)
    }


    @Test fun preservesZeroPaddedIdentifiersOutsideLabelledDates() {
        val source = "😀 Numer 007, 0000, 0, data: 05 marca 2026"
        assertEquals(
            "😀 Numer 007, 0000, zero, data: piątego marca 2026",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun preservesUnitTokensInsideUnderscoreIdentifiers() {
        val source = "ID_5mg, ID_5mg/kg, 5 mg"
        assertEquals(
            "ID_5mg, ID_5mg/kg, 5 miligramów",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun inflectsLocativeLegalParticipantsWithinBounds() {
        val source = "O 2 świadkach, o 23 pełnomocnikach, o 21 wnioskodawcach"
        assertEquals(
            "O dwóch świadkach, o dwudziestu trzech pełnomocnikach, o 21 wnioskodawcach",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun inflectsInstrumentalLegalParticipantsByGender() {
        val source = "Z 2 pełnomocniczkami, z 2 świadkami, z 21 wnioskodawcami"
        assertEquals(
            "Z dwiema pełnomocniczkami, z dwoma świadkami, z 21 wnioskodawcami",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun inflectsDativeLegalRecipientsWithinBounds() {
        val source = "Doręczono 2 świadkom, 33 pełnomocniczkom, 1000 wnioskodawcom"
        assertEquals(
            "Doręczono dwóm świadkom, trzydziestu trzem pełnomocniczkom, 1000 wnioskodawcom",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun inflectsFeminineLegalLocativesAndKeepsUncertainValues() {
        val source = "O 32 pełnomocniczkach, o 3 wnioskodawczyniach, o 1 pełnomocniczkach"
        assertEquals(
            "O trzydziestu dwóch pełnomocniczkach, o trzech wnioskodawczyniach, o 1 pełnomocniczkach",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun preservesAbbreviationsAdjacentToIdentifierUnderscores() {
        val source = "plik_np. oraz np._wersja, np. dokument"
        assertEquals(
            "plik_np. oraz np._wersja, na przykład dokument",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun preservesSignedNumbersAndSubtractionWrittenWithUnicodeMinus() {
        val source = "Temperatura −5, różnica 7−2, wynik 5"
        assertEquals(
            "Temperatura −5, różnica 7−2, wynik pięć",
            TtsPolishTextNormalizer.normalize(source).text
        )
    }

    @Test fun inflectsListedClinicalLocativesAndPreservesUncertainPhrases() {
        val source = "😀 w 122 kręgach, w 2 nerwach, w 3 więzadłach, w 4 ścięgnach, w 21 kręgach, przy 22 splotach"
        val result = TtsPolishTextNormalizer.normalize(source)
        val spoken = "stu dwudziestu dwóch"
        assertEquals(
            "😀 w $spoken kręgach, w dwóch nerwach, w trzech więzadłach, w czterech ścięgnach, w 21 kręgach, przy 22 splotach",
            result.text
        )
        val outputStart = result.text.indexOf(spoken)
        val sourceStart = source.indexOf("122")
        assertEquals(sourceStart until sourceStart + 3, result.sourceRangeForOutput(outputStart, outputStart + spoken.length))
    }

    @Test fun labelledDateAndTimeMustEndAtACompleteToken() {
        val identifiers = listOf(
            "data: 05.03.2026_archiwum", "data: 05.03.2026.2", "data: 05.03.2026/03",
            "godzina 08:05_A", "godzina 08:05.123", "godzina 08:05+01:00"
        )
        for (source in identifiers) {
            assertEquals(source, TtsPolishTextNormalizer.normalize(source).text)
        }
        val source = "😀 data: 05.03.2026. Godzina 08:05."
        val result = TtsPolishTextNormalizer.normalize(source)
        val time = "ósma zero pięć"
        assertEquals("😀 data: piątego marca 2026. Godzina $time.", result.text)
        val outputStart = result.text.indexOf(time)
        val originalStart = source.indexOf("08:05")
        assertEquals(originalStart until originalStart + 5, result.sourceRangeForOutput(outputStart, outputStart + time.length))
    }

    @Test fun mapsHourColonAndMinuteDigitsInLabelledTime() {
        val source = "😀 o godzinie 21:05"
        val result = TtsPolishTextNormalizer.normalize(source)
        val hour = "dwudziestej pierwszej"
        assertEquals("😀 o godzinie $hour zero pięć", result.text)
        val start = result.text.indexOf(hour)
        val digits = source.indexOf("21")
        val colon = source.indexOf(':')
        assertEquals(digits until colon, result.sourceRangeForOutput(start, start + hour.length))
        assertEquals(colon..colon, result.sourceRangeForOutput(start + hour.length, start + hour.length + 1))
        assertEquals(colon + 1..colon + 1, result.sourceRangeForOutput(result.text.indexOf("zero"), result.text.indexOf("zero") + 4))
        assertEquals(source.lastIndex..source.lastIndex, result.sourceRangeForOutput(result.text.indexOf("pięć"), result.text.length))
        val exact = TtsPolishTextNormalizer.normalize("godzina 8:00")
        assertEquals(8 until 12, exact.sourceRangeForOutput(8, exact.text.length))
    }
}
