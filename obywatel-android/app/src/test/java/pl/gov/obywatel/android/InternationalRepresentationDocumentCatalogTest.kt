package pl.gov.obywatel.android

import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InternationalRepresentationDocumentCatalogTest {
    private val expectedIds = setOf(
        "un_charter_record",
        "un_official_document_record",
        "un_general_assembly_resolution",
        "un_security_council_resolution",
        "un_treaty_status_record",
        "un_credentials_dossier",
        "un_human_rights_submission",
        "un_international_memorandum",
        "un_human_rights_report",
        "who_constitution_record",
        "who_ihr_status_record",
        "who_fctc_status_record",
        "who_pandemic_agreement_status",
        "who_classification_record",
        "who_guideline_record",
        "who_public_health_report",
        "nations_service_card",
        "nations_service_declaration",
        "nations_appointment_act",
        "nations_representative_dossier",
        "nations_humanitarian_mission",
        "nations_annual_service_report"
    )

    private val contentRoot: JSONObject by lazy {
        val candidates = listOf(
            File("src/main/assets/content/official_document_content.json"),
            File("obywatel-android/app/src/main/assets/content/official_document_content.json")
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Nie znaleziono official_document_content.json")
        JSONObject(file.readText(Charsets.UTF_8))
    }

    @Test
    fun allInternationalDocumentsAreRegisteredOnceAndHaveDocumentRoutes() {
        val catalogIds = officialDocTypes.map { it.id }
        assertEquals(catalogIds.size, catalogIds.toSet().size)
        expectedIds.forEach { id ->
            val type = officialDocTypes.singleOrNull { it.id == id }
            assertNotNull("Brak formularza: $id", type)
            assertTrue("Brak pól formularza: $id", type!!.fields.isNotEmpty())
            assertEquals(DocumentRouteType.DOCUMENT, DocumentRouteRegistry.find(id)?.type)
            assertTrue("Brak kafelka dokumentu: $id", documentDisplayOptions.any { it.first == id })
        }
    }

    @Test
    fun internationalDocumentsAreAssignedToDedicatedGroup() {
        assertTrue("Brak grupy służby międzynarodowej", "Służba międzynarodowa" in documentVisibilityGroupOrder)
        expectedIds.forEach { id ->
            assertEquals(id, "Służba międzynarodowa", documentVisibilityGroup(id))
        }
    }

    @Test
    fun everyFormHasSafeDefaultsWithinItsFieldSchema() {
        assertEquals(5, contentRoot.optInt("schemaVersion"))
        val documents = contentRoot.getJSONObject("documents")
        expectedIds.forEach { id ->
            val document = documents.optJSONObject(id)
            assertNotNull("Brak treści JSON: $id", document)
            val fields = document!!.getJSONArray("fields")
            val defaults = document.getJSONObject("defaults")
            assertTrue("Brak danych domyślnych: $id", defaults.length() > 0)
            defaults.keys().forEach { key ->
                assertTrue("Nieprawidłowy klucz domyślny $id/$key", key.matches(Regex("f[0-9]+")))
                val index = key.removePrefix("f").toInt()
                assertTrue("Domyślne pole poza schematem $id/$key", index in 0 until fields.length())
                assertFalse("Pusta wartość domyślna $id/$key", defaults.getString(key).isBlank())
            }
        }
    }

    @Test
    fun ownDocumentsAreNotPresentedAsOfficialUnOrWhoCredentials() {
        val documents = contentRoot.getJSONObject("documents")
        val nationsCard = documents.getJSONObject("nations_service_card")
        val nationsDeclaration = documents.getJSONObject("nations_service_declaration")
        val credentials = documents.getJSONObject("un_credentials_dossier")
        assertTrue(nationsCard.getJSONObject("defaults").getString("f12").contains("nie jest legitymacją"))
        assertTrue(nationsDeclaration.getJSONObject("defaults").getString("f0").contains("prywatny"))
        assertTrue(credentials.getJSONObject("defaults").getString("f8").contains("Niepotwierdzone"))
        val pandemic = documents.getJSONObject("who_pandemic_agreement_status").getJSONObject("defaults")
        assertTrue(pandemic.getString("f3").contains("PABS"))
        assertTrue(pandemic.getString("f3").contains("nie należy oznaczać"))
        assertTrue(pandemic.getString("f10").contains("30 listopada 2026 r."))
    }
}
