package pl.gov.obywatel.android

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ChurchMinistryJsonCatalogTest {
    @Test fun shippedMinistryTemplatesMatchCatalogAndGroup() {
        val ids = listOf("church_altar_server_admission", "church_lector_institution", "church_acolyte_institution", "church_diaconate_ordination", "church_presbyterate_ordination", "church_episcopate_ordination")
        val definitions = churchBuiltinCatalogDefinitions().associateBy { it.id }
        val assets = File("src/main/assets/content/documents/church")
        assertTrue(assets.isDirectory)
        ids.forEach { id ->
            val compiled = definitions.getValue(id)
            val root = JSONObject(File(assets, "$id.json").readText())
            val parsed = BuiltinCatalogDefinition.parse(root)
            assertEquals("Służba kościelna", root.getString("group"))
            assertEquals("Służba kościelna", documentVisibilityGroup(id))
            assertEquals(compiled.title, parsed.title)
            assertEquals(compiled.section, parsed.section)
            assertEquals(compiled.note, parsed.note)
            assertEquals(compiled.fields.map { Triple(it.key, it.label, it.graphicKey) },
                parsed.fields.map { Triple(it.key, it.label, it.graphicKey) })
            assertTrue(parsed.fields.first { it.label.startsWith("Podstawa kanoniczna") }.defaultValue.isNotBlank())
            assertTrue(parsed.fields.first { it.label == "Status dokumentu" }.defaultValue.startsWith("Wzór"))
            assertTrue(parsed.fields.first { it.label == "Osoba podpisująca i jej funkcja" }.defaultValue.isEmpty())
        }
    }
}
