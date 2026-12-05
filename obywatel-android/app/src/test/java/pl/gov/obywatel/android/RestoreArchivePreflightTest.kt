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
    fun rejectsNonStringDocumentFieldValuesWithoutCoercion() {
        for (value in listOf("42", "true", "null", "{}", "[]")) {
            assertThrows(IllegalArgumentException::class.java) {
                RestoreArchivePreflight.parseDocumentFields("""{"doc_1":{"title":$value}}""")
            }
        }
        assertEquals(mapOf("doc_1" to mapOf("title" to "42")),
            RestoreArchivePreflight.parseDocumentFields("""{"doc_1":{"title":"42"}}"""))
    }

    @Test
    fun errorMessageDoesNotIncludePrivatePayload() {
        val failure = assertThrows(IllegalArgumentException::class.java) {
            RestoreArchivePreflight.validate(mapOf("activityHistoryArchive" to "private-test-value"))
        }
        assertFalse(failure.message.orEmpty().contains("private-test-value"))
    }

    @Test
    fun rejectsInvalidPdfAndRegistryDigestBeforeAnyPersistentWrite() {
        val pdf = java.util.Base64.getEncoder().encodeToString("%PDF-1.7".toByteArray())
        val data = java.util.Base64.getEncoder().encodeToString("test".toByteArray())
        val id = "1234567890abcdef"
        val hash = java.security.MessageDigest.getInstance("SHA-256").digest("test".toByteArray())
            .joinToString("") { "%02x".format(it) }
        RestoreArchivePreflight.validate(mapOf(
            "signedPdfArchive" to """{"version":1,"documents":[{"id":"$id","name":"test","pdf":"$pdf"}]}""",
            "localRegistryArchive" to """{"version":1,"entries":[{"id":"$id","title":"test","bytes":"$data","sha256":"$hash"}]}"""
        ))
        assertThrows(IllegalArgumentException::class.java) {
            RestoreArchivePreflight.validate(mapOf("signedPdfArchive" to
                """{"version":1,"documents":[{"id":"$id","name":"test","pdf":"$data"}]}"""))
        }
        assertThrows(IllegalArgumentException::class.java) {
            RestoreArchivePreflight.validate(mapOf("localRegistryArchive" to
                """{"version":1,"entries":[{"id":"$id","title":"test","bytes":"$data","sha256":"wrong"}]}"""))
        }
    }

    @Test
    fun rejectsDuplicateIdsMalformedBinaryAndUnsupportedImportedMime() {
        val id = "1234567890abcdef"
        val pdf = java.util.Base64.getEncoder().encodeToString("%PDF-1.7".toByteArray())
        val item = """{"id":"$id","name":"test","pdf":"$pdf"}"""
        val invalid = listOf(
            "signedPdfArchive" to """{"version":1,"documents":[$item,$item]}""",
            "professionalQualificationArchive" to
                """{"version":1,"files":[{"id":"$id","name":"test","mimeType":"application/pdf","bytes":"@@@"}]}""",
            "importedAttachmentArchive" to
                """{"version":1,"documents":[{"mimeType":"image/svg+xml","bytes":"YQ=="}]}"""
        )
        invalid.forEach { (key, raw) ->
            assertThrows(IllegalArgumentException::class.java) {
                RestoreArchivePreflight.validate(mapOf(key to raw))
            }
        }
    }
    @Test
    fun originalAttachmentPreflightRejectsBadIdsAndPayloads() {
        val pdf = java.util.Base64.getEncoder().encodeToString("%PDF-1.7".toByteArray())
        val dtd = java.util.Base64.getEncoder().encodeToString("<!DOCTYPE x><x/>".toByteArray())
        val good = """{"documentId":"doc_1","id":"attachment-1","name":"test","mime":"application/pdf","dataBase64":"$pdf"}"""
        RestoreArchivePreflight.validate(mapOf("originalAttachmentArchive" to
            """{"version":1,"attachments":[$good]}"""))
        val invalid = listOf(
            """{"version":1,"attachments":[$good,$good]}""",
            """{"version":1,"attachments":[${good.replace("doc_1", "../invalid")}]}""",
            """{"version":1,"attachments":[${good.replace(pdf, "YQ==")}]}""",
            """{"version":1,"attachments":[${good.replace("application/pdf", "application/xml").replace(pdf, dtd)}]}"""
        )
        invalid.forEach { raw ->
            assertThrows(IllegalArgumentException::class.java) {
                RestoreArchivePreflight.validate(mapOf("originalAttachmentArchive" to raw))
            }
        }
    }

    @Test
    fun importedMimeNormalizationMatchesTheStore() {
        RestoreArchivePreflight.validate(mapOf("importedAttachmentArchive" to
            """{"version":1,"documents":[{"mimeType":" APPLICATION/PDF ","bytes":"YQ=="}]}"""))
    }

}
