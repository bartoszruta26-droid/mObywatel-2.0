// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftFieldReview
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftTemplate
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftTemplateField
import pl.gov.obywatel.android.ai.assistant.domain.DocumentDraftValueOrigin

class DocumentDraftProposalParserTest {
    private val template = DocumentDraftTemplate(
        templateId = "medical-certificate",
        fields = listOf(
            DocumentDraftTemplateField("patient-name", "Imię i nazwisko", required = true, maxLength = 200),
            DocumentDraftTemplateField("diagnosis", "Rozpoznanie", required = true, maxLength = 1_000),
            DocumentDraftTemplateField("notes", "Uwagi", required = false)
        )
    )

    @Test
    fun parsesKnownFieldsAndCreatesUnreviewedSuggestionsForEveryTemplateField() {
        val draft = DocumentDraftProposalParser.parse(
            """{"templateId":"medical-certificate","fields":[{"fieldId":"patient-name","value":"Jan Kowalski","confidence":0.92}]}""",
            "draft-1",
            template,
            emptySet()
        )

        assertEquals(3, draft.fields.size)
        assertEquals("Jan Kowalski", draft.fields[0].value)
        assertEquals(0.92f, draft.fields[0].confidence)
        assertEquals("", draft.fields[1].value)
        assertEquals(DocumentDraftValueOrigin.AI_SUGGESTION, draft.fields[0].origin)
        assertEquals(DocumentDraftFieldReview.NEEDS_REVIEW, draft.fields[0].review)
        assertTrue(draft.fields.all { it.review == DocumentDraftFieldReview.NEEDS_REVIEW })
    }

    @Test
    fun rejectsOutOfRangeScoresBeforeNarrowingToFloat() {
        for (score in listOf("1.00000001", "-1e-50")) {
            assertThrows(DocumentDraftProposalException::class.java) {
                DocumentDraftProposalParser.parse(
                    """{"templateId":"medical-certificate","fields":[{"fieldId":"notes","value":"Test","confidence":$score}]}""",
                    "draft-test", template, emptySet()
                )
            }
        }
    }

    @Test
    fun acceptsSourceReferenceOnlyForUserSelectedDocument() {
        val accepted = DocumentDraftProposalParser.parse(
            """{"templateId":"medical-certificate","fields":[{"fieldId":"patient-name","value":"Jan Kowalski","sourceDocumentId":"source-1"}]}""",
            "draft-2",
            template,
            setOf("source-1")
        )
        assertEquals("source-1", accepted.fields.first().sourceDocumentId)

        assertThrows(DocumentDraftProposalException::class.java) {
            DocumentDraftProposalParser.parse(
                """{"templateId":"medical-certificate","fields":[{"fieldId":"patient-name","value":"Jan Kowalski","sourceDocumentId":"private-other"}]}""",
                "draft-3",
                template,
                setOf("source-1")
            )
        }
    }

    @Test
    fun rejectsUnknownDuplicateAndOverlongFields() {
        assertThrows(DocumentDraftProposalException::class.java) {
            DocumentDraftProposalParser.parse(
                """{"templateId":"medical-certificate","fields":[{"fieldId":"unexpected","value":"x"}]}""",
                "draft-4", template, emptySet()
            )
        }
        assertThrows(DocumentDraftProposalException::class.java) {
            DocumentDraftProposalParser.parse(
                """{"templateId":"medical-certificate","fields":[{"fieldId":"patient-name","value":"A"},{"fieldId":"patient-name","value":"B"}]}""",
                "draft-5", template, emptySet()
            )
        }
        assertThrows(DocumentDraftProposalException::class.java) {
            DocumentDraftProposalParser.parse(
                """{"templateId":"medical-certificate","fields":[{"fieldId":"patient-name","value":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"}]}""",
                "draft-6", template, emptySet()
            )
        }
    }

    @Test
    fun rejectsMismatchedTemplateAndModelAttemptToApproveFields() {
        assertThrows(DocumentDraftProposalException::class.java) {
            DocumentDraftProposalParser.parse(
                """{"templateId":"other-template","fields":[]}""",
                "draft-7", template, emptySet()
            )
        }
        assertThrows(DocumentDraftProposalException::class.java) {
            DocumentDraftProposalParser.parse(
                """{"templateId":"medical-certificate","fields":[{"fieldId":"patient-name","value":"Jan","review":"USER_CONFIRMED"}]}""",
                "draft-8", template, emptySet()
            )
        }
    }

    @Test
    fun rejectsInvalidConfidenceAndOversizedPayload() {
        assertThrows(DocumentDraftProposalException::class.java) {
            DocumentDraftProposalParser.parse(
                """{"templateId":"medical-certificate","fields":[{"fieldId":"patient-name","value":"Jan","confidence":1.5}]}""",
                "draft-9", template, emptySet()
            )
        }
        assertThrows(DocumentDraftProposalException::class.java) {
            DocumentDraftProposalParser.parse(
                " ".repeat(DocumentDraftProposalParser.MAX_PROPOSAL_BYTES + 1),
                "draft-10", template, emptySet()
            )
        }
    }

    @Test
    fun malformedProposalsDoNotExposeTheirContentThroughDiagnosticExceptions() {
        val marker = "FIKCYJNA-TRESC-POLA"
        for (invalid in listOf(
            """{"templateId":"medical-certificate","fields":"$marker"}""",
            """{"templateId":"medical-certificate","fields":["$marker", """
        )) {
            val error = assertThrows(DocumentDraftProposalException::class.java) {
                DocumentDraftProposalParser.parse(invalid, "draft-test", template, emptySet())
            }
            assertNull(error.cause)
            assertFalse(error.toString().contains(marker))
        }
    }

    @Test
    fun rejectsMultibyteInputWithinCharacterLimitButOverByteLimit() {
        val multibyte = "ą".repeat(DocumentDraftProposalParser.MAX_PROPOSAL_BYTES / 2 + 1)
        val error = assertThrows(DocumentDraftProposalException::class.java) {
            DocumentDraftProposalParser.parse(multibyte, "draft-test", template, emptySet())
        }
        assertEquals("Odpowiedź asystenta przekracza limit rozmiaru.", error.message)
    }

    @Test
    fun rejectsTrailingTextAndAdditionalJsonObjectsWithoutExposingTheirContent() {
        val valid = """{"templateId":"medical-certificate","fields":[]}"""
        val marker = "FIKCYJNA-TRESC-POZA-JSON"
        for (suffix in listOf(" $marker", " {}", "\n```", "\u0000$marker")) {
            val error = assertThrows(DocumentDraftProposalException::class.java) {
                DocumentDraftProposalParser.parse(valid + suffix, "draft-test", template, emptySet())
            }
            assertNull(error.cause)
            assertFalse(error.toString().contains(marker))
        }
    }

    @Test
    fun rejectsLenientPlatformJsonSyntax() {
        for (invalid in listOf(
            """{'templateId':'medical-certificate','fields':[]}""",
            """{templateId:"medical-certificate",fields:[]}""",
            """{"templateId":"medical-certificate";"fields":[]}""",
            """{"templateId":"medical-certificate","fields":[],}"""
        )) {
            assertThrows(DocumentDraftProposalException::class.java) {
                DocumentDraftProposalParser.parse(invalid, "draft-test", template, emptySet())
            }
        }
    }

    @Test
    fun rejectsDuplicateMemberNamesIncludingEscapedAliases() {
        for (invalid in listOf(
            """{"templateId":"medical-certificate","templateId":"medical-certificate","fields":[]}""",
            """{"templateId":"medical-certificate","\u0074emplateId":"medical-certificate","fields":[]}""",
            """{"templateId":"medical-certificate","fields":[{"fieldId":"notes","value":"A","value":"B"}]}""",
            """{"templateId":"medical-certificate","fields":[{"fieldId":"notes","value":"A","\u0076alue":"B"}]}"""
        )) {
            val error = assertThrows(DocumentDraftProposalException::class.java) {
                DocumentDraftProposalParser.parse(invalid, "draft-test", template, emptySet())
            }
            assertNull(error.cause)
        }
    }

    @Test
    fun acceptsJsonWhitespaceAndPreservesEscapedAndMultibyteValues() {
        val json = " \t\r\n" +
            """{"\u0074emplateId":"medical-certificate","fields":[{"fieldId":"notes","value":"Zażółć 😀 \"cytat\" {tekst}\n\u0105"}]}""" +
            "\n\t "
        val draft = DocumentDraftProposalParser.parse(json, "draft-test", template, emptySet())

        assertEquals("Zażółć 😀 \"cytat\" {tekst}\ną", draft.fields.single { it.fieldId == "notes" }.value)
    }

    @Test
    fun rejectsMalformedUtf16InsteadOfReplacingProposedValues() {
        for (invalidValue in listOf("\uD800", "\uDC00", "\uD800x")) {
            val error = assertThrows(DocumentDraftProposalException::class.java) {
                DocumentDraftProposalParser.parse(
                    """{"templateId":"medical-certificate","fields":[{"fieldId":"notes","value":"$invalidValue"}]}""",
                    "draft-test", template, emptySet()
                )
            }
            assertNull(error.cause)
        }
    }
}
