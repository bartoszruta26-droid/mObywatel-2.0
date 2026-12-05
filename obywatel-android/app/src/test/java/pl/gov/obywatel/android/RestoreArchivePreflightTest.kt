// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertFalse
import org.junit.Test

class RestoreArchivePreflightTest {
    @Test
    fun acceptsKnownArchiveShapesAndLegacyAbsentOptionalArrays() {
        RestoreArchivePreflight.validate(mapOf(
            "churchDocumentArchive" to """{"doc_1":{"title":"Test"}}""",
            "signedPdfArchive" to """{"version":1,"documents":[]}""",
            "brandAssetArchive" to """{"version":1,"assets":[],"assignments":[]}""",
            "familyHealthArchive" to """{"version":1,"children":[{"vaccines":[{}]}]}""",
            "medicalHistoryArchive" to """{"version":1,"entries":[{"images":["test"]}]}""",
            "identityDocumentsArchive" to """{"version":1,"orgs":"[]","signatures":"[]","templates":"[]"}""",
            "originalAttachmentArchive" to """{"version":1,"attachments":[]}""",
            "activityHistoryArchive" to """{"version":1}"""
        ))
        assertEquals(mapOf("doc_1" to mapOf("title" to "Test")),
            RestoreArchivePreflight.parseDocumentFields("""{"doc_1":{"title":"Test"}}"""))
    }

    @Test
    fun rejectsMalformedAuxiliarySectionsBeforeAnyStoreIsOpened() {
        val invalid = listOf(
            "churchDocumentArchive" to """{"../../bad":{}}""",
            "familyEntityDocumentArchive" to """{"doc_1":42}""",
            "signedPdfArchive" to """{"version":2,"documents":[]}""",
            "brandAssetArchive" to """{"version":1,"assets":{}}""",
            "professionalQualificationArchive" to """{"version":1,"files":[1]}""",
            "familyHealthArchive" to """{"version":1,"children":[{"vaccines":[false]}]}""",
            "medicalHistoryArchive" to """{"version":1,"entries":[{"images":[{}]}]}""",
            "originalAttachmentArchive" to """{"version":1}""",
            "identityDocumentsArchive" to """{"version":1,"orgs":"[1]"}""",
            "localRegistryArchive" to """{"version":"invalid","entries":[]}"""
        )
        invalid.forEach { (section, raw) ->
            val failure = assertThrows(IllegalArgumentException::class.java) {
                RestoreArchivePreflight.validate(mapOf(section to raw))
            }
            assertEquals("Nieprawidłowa struktura sekcji archiwum: $section.", failure.message)
        }
    }

    @Test
    fun errorMessageDoesNotIncludePrivatePayload() {
        val failure = assertThrows(IllegalArgumentException::class.java) {
            RestoreArchivePreflight.validate(mapOf("activityHistoryArchive" to "private-test-value"))
        }
        assertFalse(failure.message.orEmpty().contains("private-test-value"))
    }
}
