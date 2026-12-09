// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import java.io.File
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CivicInterventionAgreementRendererTest {
    private val asset = JSONObject(
        File("src/main/assets/content/documents/official/civic_intervention_cost_agreement.json")
            .readText(Charsets.UTF_8)
    )
    private val template = asset.getString("templateMarkdown")
    private val note = asset.getString("note")

    private fun render(
        values: Map<String, String> = emptyMap(),
        markdown: String = template
    ): String = CivicInterventionAgreementRenderer.render(markdown, values, note).text

    private fun occurrences(text: String, value: String): Int =
        Regex(Regex.escape(value)).findAll(text).count()

    @Test fun all27DifferentValuesAppearInTheirIntendedPlaces() {
        assertEquals(27, asset.getJSONArray("fields").length())
        val values = (0..26).associate { "f$it" to ("WARTOŚĆ_" + it + "_ŁÓDŹ") }
        fun value(index: Int) = values.getValue("f$index")
        val text = render(values)

        val expected = listOf(
            "Numer dokumentu: " + value(0),
            "Miejscowość: " + value(1),
            "Data: " + value(2),
            "Imię i nazwisko: " + value(3),
            "Nazwa reprezentowanej organizacji: " + value(4),
            "Pełniona funkcja społeczna: " + value(5),
            "Adres do korespondencji: " + value(6),
            "Imię i nazwisko: " + value(7),
            "Adres do korespondencji: " + value(8),
            "Data i miejsce zdarzenia: " + value(9),
            "Opis okoliczności zdarzenia:\n\n" + value(10),
            "czynności ochronne, pomocowe, kontrolne lub interwencyjne:\n\n" + value(11),
            "Indywidualna podstawa prawna i faktyczna roszczenia wobec strony B:\n\n" + value(12),
            "Wykorzystane materiały i środki: " + value(13) + " zł",
            "Uzasadnione koszty transportu: " + value(14) + " zł",
            "Szkody majątkowe podlegające naprawieniu: " + value(15) + " zł",
            "Inne udokumentowane wydatki objęte roszczeniem: " + value(16) + " zł",
            "Odliczenie otrzymanych refundacji: − " + value(17) + " zł",
            "Łączna uzgodniona kwota: " + value(18) + " zł",
            "2. Kwota zobowiązania: " + value(18) + " zł.",
            "3. Słownie: " + value(19),
            "4. Termin zapłaty: " + value(20),
            "5. Sposób zapłaty: " + value(21),
            "6. Numer rachunku bankowego: " + value(22),
            "7. Tytuł płatności: " + value(23),
            "Załączniki – dokumentacja wydatków: " + value(24),
            "Podpis strony A\n\n" + value(25),
            "Podpis strony B\n\n" + value(26)
        )
        expected.forEach { assertTrue("Missing or misplaced value: $it", text.contains(it)) }
        values.forEach { (key, value) ->
            assertEquals("Duplicated or missing $key", if (key == "f18") 2 else 1, occurrences(text, value))
        }

        val partyA = text.substringAfter("Strona A – osoba wykonująca społeczną służbę obywatelską:")
            .substringBefore("Strona B – uczestnik zdarzenia:")
        val partyB = text.substringAfter("Strona B – uczestnik zdarzenia:").substringBefore("§ 2.")
        (3..6).forEach {
            assertTrue(partyA.contains(value(it)))
            assertFalse(partyB.contains(value(it)))
        }
        (7..8).forEach {
            assertTrue(partyB.contains(value(it)))
            assertFalse(partyA.contains(value(it)))
        }
        assertFalse(text.contains("{{"))
        assertFalse(text.contains("| ---"))
        assertFalse(text.contains("**"))
        assertFalse(text.contains("# MANDAT"))
    }

    @Test fun missingEmptyAndWhitespaceValuesLeaveVisiblePlacesIncludingBothSignatures() {
        val text = render(mapOf("f0" to "", "f1" to " \t", "f2" to "\n"))
        val blank = CivicInterventionAgreementRenderer.EMPTY_FIELD
        assertEquals(28, occurrences(text, blank))
        assertTrue(text.contains("Numer dokumentu: $blank"))
        assertTrue(text.contains("Podpis strony A\n\n$blank"))
        assertTrue(text.contains("Podpis strony B\n\n$blank"))
        assertTrue(text.startsWith(note + "\n\n"))
        assertTrue(text.contains("§ 7. Postanowienia końcowe"))
    }

    @Test fun userTextIsLiteralAndTokenReplacementIsNotRecursive() {
        val literal = "  Zażółć gęślą jaźń.\n{{f1}} {{f99}} \$1 C:\\dokument\\plik\n**dosłownie** | # nagłówek\n  "
        val text = render(
            mapOf(
                "f1" to "Gdańsk",
                "f10" to literal,
                "f13" to "100 | 250",
                "f23" to "Mój własny tytuł"
            )
        )
        assertTrue(text.contains("Miejscowość: Gdańsk"))
        assertTrue(text.contains(literal))
        assertEquals(1, occurrences(text, "{{f1}}"))
        assertEquals(1, occurrences(text, "{{f99}}"))
        assertTrue(text.contains("Wykorzystane materiały i środki: 100 | 250 zł"))
        assertTrue(text.contains("7. Tytuł płatności: Mój własny tytuł"))
        assertFalse(text.contains("Rozliczenie kosztów interwencji nr Mój własny tytuł"))
    }

    @Test fun longMultilineDescriptionIsNotTruncatedAndDoesNotRemoveFollowingClauses() {
        val description = (1..1600).joinToString("\n") {
            "Opis $it: Późnym wieczorem świadek opisał okoliczności zdarzenia — Łódź, Źródlana."
        } + "\nKONIEC DŁUGIEGO OPISU"
        val text = render(mapOf("f10" to description))
        assertTrue(description.length > 100_000)
        assertTrue(text.contains("Opis okoliczności zdarzenia:\n\n" + description))
        assertEquals(1, occurrences(text, description))
        assertTrue(text.indexOf("§ 3. Podstawa prawna") > text.indexOf("KONIEC DŁUGIEGO OPISU"))
        assertTrue(text.contains("§ 7. Postanowienia końcowe"))
        assertTrue(text.contains("Podpis strony B"))
    }

    @Test fun fullNoticeSevenSectionsAndUnchangedClausesRemainInTheSameText() {
        val expectedNote = "Porozumienie prywatnoprawne, nie mandat karny ani akt organu państwa. " +
            "Wyłącznie rzeczywiste, indywidualnie uzasadnione roszczenia; dobrowolne podpisanie obu stron. " +
            "Zapłata nie jest warunkiem zwolnienia, pomocy ani zaniechania zawiadomienia."
        assertEquals(expectedNote, note)
        val text = render()
        assertTrue(text.startsWith(expectedNote + "\n\n"))
        val headings = listOf(
            "§ 1. Strony porozumienia",
            "§ 2. Przedmiot porozumienia",
            "§ 3. Podstawa prawna",
            "§ 4. Zestawienie uzasadnionych kosztów interwencji",
            "§ 5. Zobowiązanie strony B",
            "§ 6. Rozstrzyganie spraw spornych",
            "§ 7. Postanowienia końcowe"
        )
        var previous = -1
        headings.forEach {
            val position = text.indexOf(it)
            assertTrue("Missing or reordered section: $it", position > previous)
            assertEquals(1, occurrences(text, it))
            previous = position
        }
        val clauses = listOf(
            "4. Strony postanawiają uregulować roszczenia cywilne związane ze zdarzeniem, naprawieniem szkody oraz uzasadnionymi wydatkami poniesionymi podczas interwencji.",
            "Porozumienie uwzględnia następujące przepisy:",
            "- art. 353¹ Kodeksu cywilnego – swoboda zawierania umów;",
            "- art. 361 Kodeksu cywilnego – zakres odpowiedzialności odszkodowawczej;",
            "- art. 415 Kodeksu cywilnego – odpowiedzialność za wyrządzoną szkodę;",
            "- art. 752–753 Kodeksu cywilnego – prowadzenie cudzych spraw bez zlecenia i zwrot uzasadnionych wydatków, po spełnieniu ustawowych przesłanek;",
            "- art. 917 Kodeksu cywilnego – ugoda, jeżeli porozumienie obejmuje wzajemne ustępstwa stron.",
            "Dokumentacja poniesionych wydatków stanowi załącznik do porozumienia. Uwzględnia się wyłącznie koszty posiadające podstawę prawną i faktyczną.",
            "1. Strona B, po zapoznaniu się z okolicznościami zdarzenia, podstawą roszczenia i zestawieniem wydatków, przyjmuje odpowiedzialność cywilną w uzgodnionym zakresie oraz zobowiązuje się do zapłaty ustalonej kwoty.",
            "1. W przypadku niezawarcia porozumienia albo niewykonania wynikającego z niego zobowiązania strona uprawniona może dochodzić istniejącego roszczenia przed właściwym sądem cywilnym.",
            "2. Niezależnie od porozumienia każda ze stron zachowuje przysługujące jej ustawowo uprawnienia do zawiadomienia właściwych organów.",
            "3. Pokrzywdzony może skorzystać z prawa wniesienia wniosku o ukaranie na zasadach określonych w art. 27 Kodeksu postępowania w sprawach o wykroczenia.",
            "4. Odmowa podpisania porozumienia nie stanowi dowodu winy ani samodzielnej podstawy odpowiedzialności karnej.",
            "1. Strony zawierają porozumienie świadomie, dobrowolnie i bez przymusu.",
            "2. Zapłata nie może stanowić warunku odzyskania wolności, udzielenia pomocy ani zaniechania zawiadomienia właściwych organów.",
            "3. Porozumienie dotyczy wyłącznie zobowiązań cywilnoprawnych.",
            "4. Dokument zostaje sporządzony w dwóch jednobrzmiących egzemplarzach, po jednym dla każdej ze stron."
        )
        clauses.forEach { assertTrue("Missing or changed clause: $it", text.contains(it)) }
    }

    @Test fun unknownTemplateTokensAreRejectedBeforeAnyValuesAreInserted() {
        listOf("f27", "f99", "other", "F1").forEach { unknown ->
            val error = assertThrows(IllegalArgumentException::class.java) {
                render(markdown = template + "\n{{" + unknown + "}}")
            }
            assertTrue(error.message.orEmpty().contains(unknown))
        }
    }

    @Test fun missingTemplateBindingIsAnErrorEvenWhenItsValueIsAvailable() {
        listOf("f0", "f18", "f24").forEach { missing ->
            val error = assertThrows(IllegalArgumentException::class.java) {
                render(
                    values = mapOf(missing to "Dane obecne"),
                    markdown = template.replace("{{" + missing + "}}", "miejsce bez powiązania")
                )
            }
            assertTrue(error.message.orEmpty().contains(missing))
        }
    }

    @Test fun malformedBindingsAreRejectedInsteadOfBecomingDocumentText() {
        listOf("{{f0}", "{f0}}", "{{{f0}}}", "{{ f0 }}", "{{}}", "{{f-1}}", "{{f0\n}}").forEach { malformed ->
            assertThrows(IllegalArgumentException::class.java) {
                render(markdown = template.replace("{{f0}}", malformed))
            }
        }
    }

    @Test fun aMissingRepeatedTotalOrAnExtraBindingIsRejected() {
        val missingTotal = assertThrows(IllegalArgumentException::class.java) {
            render(markdown = template.replaceFirst("{{f18}}", "kwota bez powiązania"))
        }
        assertTrue(missingTotal.message.orEmpty().contains("f18"))
        val duplicate = assertThrows(IllegalArgumentException::class.java) {
            render(markdown = template + "\n{{f0}}")
        }
        assertTrue(duplicate.message.orEmpty().contains("f0"))
    }

    @Test fun extraValueKeysAreIgnoredAndNeverDumpedIntoTheDocument() {
        val text = render(mapOf("f99" to "EXTRA_VALUE_MUST_NOT_BE_EXPORTED"))
        assertFalse(text.contains("EXTRA_VALUE_MUST_NOT_BE_EXPORTED"))
        assertTrue(text.contains("Podpis strony B"))
    }

    @Test fun missingNoticePreventsRendering() {
        assertThrows(IllegalArgumentException::class.java) {
            CivicInterventionAgreementRenderer.render(template, emptyMap(), " \n")
        }
    }
}

