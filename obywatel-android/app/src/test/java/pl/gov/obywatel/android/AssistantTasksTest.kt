// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class AssistantTasksTest {
    @Test fun noModelExpansionOfCommandsOrInventedDates() {
        val source = "Otwórz skrzynkę"
        assertNull(AssistantTask.COMMAND.prompt(source))
        assertEquals(source, checkedAssistantDraft(AssistantTask.COMMAND, source, "Usuń wiadomości"))
        val letter = checkedAssistantDraft(AssistantTask.LETTER, "Spotkanie 12 maja", "Spotkanie 12 maja 2023")
        assertFalse(letter.contains("2023"))
        assertTrue(letter.contains("12 maja"))
        assertTrue(letter.contains("[Podpis]"))
    }

    @Test fun onlyExplicitCommandsRoute() {
        assertEquals("Poczta" to "", assistantRoute("Odbierz pocztę"))
        assertEquals("WWW" to "dowód", assistantRoute("/www dowód"))
        assertEquals("Android" to "Sprawdź", assistantRoute("/android Sprawdź"))
        assertEquals("ChatGPT" to "a b", assistantRoute("/chatgpt a b"))
        assertNull(assistantRoute("tekst /android restart"))
        assertNull(assistantRoute("/poczta wyślij"))
        assertNull(assistantRoute("/www2 test"))
    }
    @Test fun eachPromptFitsOrFailsWithoutTruncation() {
        for (task in AssistantTask.entries.filterNot { it == AssistantTask.COMMAND }) {
            assertNull(task.prompt(""))
            assertNull(task.prompt("x".repeat(2000)))
            val source = "ż".repeat(1700)
            assertTrue(task.prompt(source)!!.endsWith(source))
        }
    }

    @Test fun medicalRoutesNeverAcceptAnEditorIdOrAction() {
        assertEquals("Recepta" to "", assistantRoute("Otwórz formularz recepty."))
        assertEquals("Lekarze" to "", assistantRoute("/lekarze"))
        assertNull(assistantRoute("/recepta zapisz"))
        assertTrue(isDocumentCommand("/recepta zapisz"))
        assertEquals("Zaświadczenia" to "TEST-02", assistantRoute("/zaświadczenia TEST-02"))
        assertEquals("Zaświadczenia" to "", assistantRoute("/zaswiadczenia"))
        assertNull(assistantRoute("tekst /recepta"))
    }

    @Test fun searchOnlyUsesNumberAndPatientName() {
        val fields = mapOf("doc_international_medical_certificate_documentNumber" to "TEST-02",
            "doc_international_medical_certificate_patientName" to "Osoba Próbna",
            "diagnosis" to "niewidoczne")
        assertTrue(certificateMatches(fields, "test-02"))
        assertTrue(certificateMatches(fields, " PRÓBNA "))
        assertFalse(certificateMatches(fields, "niewidoczne"))
        assertTrue(certificateMatches(emptyMap(), ""))
    }
}
