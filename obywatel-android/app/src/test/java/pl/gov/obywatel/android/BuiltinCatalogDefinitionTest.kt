// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class BuiltinCatalogDefinitionTest {
    @Test fun positionalSchemaPreservesStorageAndGraphicKeys() {
        val original = BuiltinCatalogDefinition.positional("test", "Tytuł", "Sekcja", "church",
            listOf("Pierwsze", "Drugie"), "Opis", "churchField_", mapOf("f1" to "wartość"))
        val json = original.json("Grupa")
        assertEquals(original, BuiltinCatalogDefinition.parse(json))
        assertEquals("f0", original.fields.first().key)
        assertEquals("churchField_1", original.fields.last().graphicKey)
        assertEquals("", json.getJSONObject("defaults").getString("f0"))
        assertEquals("wartość", json.getJSONObject("defaults").getString("f1"))
    }
    @Test fun inconsistentDefaultsOrLabelsFail() {
        val definition = BuiltinCatalogDefinition.positional("test", "T", "", "official", listOf("Pole"), "")
        val json = definition.json("G")
        json.getJSONObject("defaults").put("f0", "inconsistent")
        assertTrue(runCatching { BuiltinCatalogDefinition.parse(json) }.isFailure)
    }
    @Test fun churchAndFamilyCatalogsRetainAllExistingKeys() {
        assertEquals(churchGraphicDocumentTargets().map { it.first }.toSet(), churchBuiltinCatalogDefinitions().map { it.id }.toSet())
        assertEquals(familyEntityGraphicDocumentTargets().map { it.first }.toSet(), familyBuiltinCatalogDefinitions().map { it.id }.toSet())
        churchBuiltinCatalogDefinitions().forEach { d ->
            assertEquals(churchGraphicDocumentFields(d.id), d.fields.map { it.graphicKey to it.label })
        }
        familyBuiltinCatalogDefinitions().forEach { d ->
            assertEquals(familyEntityGraphicDocumentFields(d.id), d.fields.map { it.graphicKey to it.label })
        }
    }
}
