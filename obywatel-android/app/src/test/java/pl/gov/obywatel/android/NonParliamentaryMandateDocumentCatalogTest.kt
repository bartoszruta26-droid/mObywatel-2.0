package pl.gov.obywatel.android

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NonParliamentaryMandateDocumentCatalogTest {
    private val documentJson: String by lazy {
        val candidates = listOf(
            File("src/main/assets/content/official_document_content.json"),
            File("obywatel-android/app/src/main/assets/content/official_document_content.json")
        )
        candidates.firstOrNull { it.isFile }?.readText(Charsets.UTF_8)
            ?: error("Nie znaleziono official_document_content.json")
    }

    private val legalJson: String by lazy {
        val candidates = listOf(
            File("src/main/assets/content/legal_reference_texts.json"),
            File("obywatel-android/app/src/main/assets/content/legal_reference_texts.json")
        )
        candidates.firstOrNull { it.isFile }?.readText(Charsets.UTF_8)
            ?: error("Nie znaleziono legal_reference_texts.json")
    }

    @Test
    fun jsonCatalogContainsAllDocumentLabelsDefaultsAndSuggestions() {
        val titleCount = Regex("\\"title\\"\\s*:").findAll(documentJson).count()
        val defaultCount = Regex("\\"defaults\\"\\s*:").findAll(documentJson).count()
        val suggestionCount = Regex("\\"suggestions\\"\\s*:").findAll(documentJson).count()
        assertTrue("Oczekiwano co najmniej 200 wzorów dokumentów", titleCount >= 200)
        assertTrue("Brak domyślnych pól dla większości dokumentów", defaultCount >= 200)
        assertTrue("Brak list podpowiedzi", suggestionCount >= 100)
        assertTrue(documentJson.contains("common_rights_nonparliamentary_statute"))
        assertTrue(documentJson.contains("pfc_grant_settlement"))
        assertTrue(documentJson.contains("Imię i nazwisko"))
    }

    @Test
    fun mandateAndPfcWorkingDocumentsAreEditableAndRouted() {
        val ids = setOf(
            "common_rights_nonparliamentary_mandate_act",
            "common_rights_nonparliamentary_oath",
            "common_rights_nonparliamentary_statute",
            "common_rights_nonparliamentary_competency_scheme",
            "pfc_goal_definition",
            "pfc_minister_request",
            "pfc_regulation_project",
            "pfc_funds_entrustment",
            "pfc_grant_application",
            "pfc_grant_settlement",
            "common_rights_nonparliamentary_mandate"
        )
        ids.forEach { id ->
            val type = officialDocTypes.singleOrNull { it.id == id }
            assertNotNull("Brak dokumentu w katalogu: $id", type)
            assertTrue("Brak pól edycyjnych: $id", type!!.fields.isNotEmpty())
            assertNotNull("Brak trasy dokumentu: $id", DocumentRouteRegistry.find(id))
            val defaults = defaultOfficialDocumentFieldValues(id)
            defaults.forEach { (key, value) ->
                assertTrue("Nieprawidłowy klucz domyślny $id/$key", key.matches(Regex("f[0-9]+")))
                val index = key.removePrefix("f").toInt()
                assertTrue("Domyślne pole poza schematem $id/$key", index in type.fields.indices)
                assertFalse("Puste dane domyślne $id/$key", value.isBlank())
            }
        }
    }

    @Test
    fun privateMandateDocumentsStateTheirLegalLimits() {
        val mandate = officialDocTypes.single { it.id == "common_rights_nonparliamentary_mandate_act" }
        val oath = officialDocTypes.single { it.id == "common_rights_nonparliamentary_oath" }
        val statute = officialDocTypes.single { it.id == "common_rights_nonparliamentary_statute" }
        val competencies = officialDocTypes.single { it.id == "common_rights_nonparliamentary_competency_scheme" }

        listOf(mandate, oath, statute, competencies).forEach {
            assertTrue(it.note.contains("nie", ignoreCase = true))
            assertTrue(it.note.contains("kompetenc", ignoreCase = true) ||
                it.note.contains("mandat", ignoreCase = true))
        }
        assertTrue(defaultOfficialDocumentFieldValues(oath.id).getValue("f3").contains("dobrowolnie"))
        assertTrue(legalJson.contains("Nie jest obowiązującym statutem"))
        assertTrue(legalJson.contains("§ 1. Przedmiot statutu"))
        assertTrue(legalJson.contains("Podstawowe źródła do weryfikacji"))
        assertTrue(legalJson.contains("ROZRÓŻNIENIE CZTERECH POZIOMÓW"))
        assertTrue(legalJson.contains("ŚCIEŻKA FINANSOWA"))
    }

    @Test
    fun pfcDefaultsDoNotInventAuthorityOrFinancialAmounts() {
        val goal = defaultOfficialDocumentFieldValues("pfc_goal_definition")
        val request = defaultOfficialDocumentFieldValues("pfc_minister_request")
        val entrustment = defaultOfficialDocumentFieldValues("pfc_funds_entrustment")
        assertTrue(goal.getValue("f10").contains("wyłącznie na podstawie aktu"))
        assertTrue(request.getValue("f6").contains("ustawy tworzącej Fundusz"))
        assertTrue(entrustment.getValue("f7").startsWith("Nie"))
        assertEquals(emptyMap<String, String>(), defaultOfficialDocumentFieldValues("unknown_document"))
    }
}
