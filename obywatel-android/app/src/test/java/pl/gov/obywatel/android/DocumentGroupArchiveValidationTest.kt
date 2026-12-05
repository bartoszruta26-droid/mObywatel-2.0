// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DocumentGroupArchiveValidationTest {
    private fun archive(): JSONObject = JSONObject()
        .put("schemaVersion", 1)
        .put("groups", JSONArray(documentVisibilityGroupOrder))
        .put("assignments", JSONObject().put("identity", documentVisibilityGroup("identity")))

    @Test
    fun parsesWithoutAnAndroidContextOrPersistentWrite() {
        val configuration = parseDocumentGroupConfiguration(archive().toString())
        assertEquals(documentVisibilityGroupOrder, configuration.groups)
        assertEquals(documentVisibilityGroup("identity"), configuration.assignments["identity"])
    }

    @Test
    fun rejectsMalformedDeclaredVersion() {
        for (invalid in listOf("invalid", "2", "1.5")) {
            assertThrows(IllegalArgumentException::class.java) {
                parseDocumentGroupConfiguration(archive().put("schemaVersion", invalid).toString())
            }
        }
    }

    @Test
    fun rejectsInvalidGroupAssignmentsBeforePersistence() {
        assertThrows(IllegalArgumentException::class.java) {
            parseDocumentGroupConfiguration(archive().put("assignments",
                JSONObject().put("identity", "unknown-group")).toString())
        }
        assertThrows(IllegalArgumentException::class.java) {
            parseDocumentGroupConfiguration(archive().put("groups", JSONArray(listOf("only-one"))).toString())
        }
    }
}
