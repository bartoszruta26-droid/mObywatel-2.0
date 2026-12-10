// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import pl.gov.obywatel.android.ai.assistant.data.DocumentDraftProposalParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentDraftAssistantWorkflowTest {
    private class FakeProvider(
        private val events: List<LlmEvent>,
        location: LlmExecutionLocation = LlmExecutionLocation.LOCAL
    ) : LlmProvider {
        override val providerId = "test-provider"
        override val capabilities = LlmProviderCapabilities(
            executionLocation = location,
            supportsStreaming = true,
            supportsToolCallProposals = false,
            maxContextTokens = 4096
        )
        var lastRequest: LlmRequest? = null
        var generateCount = 0
        var cancelCount = 0

        override fun generate(request: LlmRequest): Flow<LlmEvent> {
            generateCount++
            return flow {
                lastRequest = request
                events.forEach { emit(it) }
            }
        }

        override suspend fun cancel(requestId: String) {
            cancelCount++
        }

        override suspend fun release() = Unit
    }

    private val template = DocumentDraftTemplate(
        templateId = "medical-certificate",
        fields = listOf(
            DocumentDraftTemplateField("patient-name", "Imię i nazwisko", required = true),
            DocumentDraftTemplateField("diagnosis", "Rozpoznanie", required = true)
        )
    )

    private val excerpt = LlmContentPart.UntrustedDocumentExcerpt(
        sourceId = "source-1",
        sourceLabel = "Wybrany dokument",
        text = "Pacjent: Jan Kowalski.",
        sourceStartUtf16 = 0,
        sourceEndUtf16 = 22
    )

    private fun events(
        output: String,
        reason: LlmFinishReason = LlmFinishReason.STOP
    ) = listOf(
        LlmEvent.Started("draft-request"),
        LlmEvent.TextDelta("draft-request", output),
        LlmEvent.Completed("draft-request", reason)
    )

    private fun workflow(provider: FakeProvider) = DocumentDraftAssistantWorkflow(provider)

    @Test
    fun createsUnreviewedDraftFromLocalProviderAndPassesOnlySelectedExcerpts() = runBlocking {
        val provider = FakeProvider(
            events(
                """{"templateId":"medical-certificate","fields":[{"fieldId":"patient-name","value":"Jan Kowalski","sourceDocumentId":"source-1","confidence":0.9}]}"""
            )
        )
        val result = workflow(provider).generate(
            requestId = "draft-request",
            modelId = LlmModelId("qwen-local"),
            template = template,
            selectedSourceDocumentIds = setOf("source-1"),
            sourceExcerpts = listOf(excerpt)
        )

        assertTrue(result is DocumentDraftGenerationResult.Success)
        val draft = (result as DocumentDraftGenerationResult.Success).draft
        assertEquals(2, draft.fields.size)
        assertEquals("Jan Kowalski", draft.fields.first().value)
        assertEquals(DocumentDraftFieldReview.NEEDS_REVIEW, draft.fields.first().review)
        assertEquals(DocumentDraftStatus.DRAFT, draft.status)
        val userMessage = provider.lastRequest!!.messages.last()
        assertTrue(userMessage.content.any { it is LlmContentPart.UntrustedDocumentExcerpt })
        val templatePrompt = (userMessage.content.first() as LlmContentPart.PlainText).text
        assertTrue(templatePrompt.contains("\"fieldId\":\"patient-name\""))
        assertTrue(templatePrompt.contains("\"fieldId\":\"diagnosis\""))
        assertEquals(LlmExecutionMode.LOCAL_ONLY, provider.lastRequest!!.executionMode)
    }

    @Test
    fun validatesTheResponseAgainstTheSchemaAndSourcesSelectedAtRequestTime() = runBlocking {
        val fields = template.fields.toMutableList()
        val sources = mutableSetOf("source-1")
        val provider = FakeProvider(events(
            """{"templateId":"medical-certificate","fields":[{"fieldId":"patient-name","value":"Test","sourceDocumentId":"source-1"}]}"""
        ))
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("local-test"), template.copy(fields = fields), sources, listOf(excerpt)
        ) { progress ->
            if (progress == DocumentDraftGenerationProgress.GENERATING) {
                fields.clear()
                sources.clear()
                sources.add("other-source")
            }
        }
        val draft = (result as DocumentDraftGenerationResult.Success).draft
        assertEquals(template.fields.map { it.fieldId }, draft.fields.map { it.fieldId })
        assertEquals(setOf("source-1"), draft.selectedSourceDocumentIds)
    }

    @Test
    fun rejectsTemplateInvalidatedByEditorBeforeGeneration() = runBlocking {
        val fields = template.fields.toMutableList()
        val editable = template.copy(fields = fields)
        fields[1] = fields.first()
        val provider = FakeProvider(emptyList())
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("local-test"), editable, emptySet(), emptyList()
        )
        assertEquals(DocumentDraftGenerationResult.Failure(DocumentDraftGenerationFailure.INVALID_TEMPLATE_SCHEMA), result)
        assertEquals(null, provider.lastRequest)
    }

    @Test
    fun blocksRemoteProviderWhenLocalOnlyWasRequested() = runBlocking {
        val provider = FakeProvider(
            events("""{"templateId":"medical-certificate","fields":[]}"""),
            location = LlmExecutionLocation.REMOTE
        )
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("remote-model"), template,
            setOf("source-1"), listOf(excerpt)
        )

        assertEquals(
            DocumentDraftGenerationFailure.LOCAL_RUNTIME_REQUIRED,
            (result as DocumentDraftGenerationResult.Failure).reason
        )
        assertEquals(null, provider.lastRequest)
    }

    @Test
    fun blocksRemoteExecutionModeUntilAConsentGatewayExists() = runBlocking {
        val provider = FakeProvider(
            events("""{"templateId":"medical-certificate","fields":[]}"""),
            location = LlmExecutionLocation.REMOTE
        )
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("remote-model"), template,
            setOf("source-1"), listOf(excerpt),
            executionMode = LlmExecutionMode.REMOTE_USER_APPROVED
        )

        assertEquals(
            DocumentDraftGenerationFailure.REMOTE_CONSENT_REQUIRED,
            (result as DocumentDraftGenerationResult.Failure).reason
        )
        assertEquals(null, provider.lastRequest)
    }

    @Test
    fun rejectsOversizedUtf8ExcerptBeforeCallingProvider() = runBlocking {
        val largeText = "ą".repeat(DocumentDraftAssistantWorkflow.MAX_SOURCE_EXCERPT_UTF8_BYTES / 2 + 1)
        val provider = FakeProvider(events("""{"templateId":"medical-certificate","fields":[]}"""))
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("qwen-local"), template,
            setOf("source-1"),
            listOf(excerpt.copy(text = largeText, sourceEndUtf16 = largeText.length))
        )

        assertEquals(
            DocumentDraftGenerationFailure.SOURCE_EXCERPT_TOO_LARGE,
            (result as DocumentDraftGenerationResult.Failure).reason
        )
        assertEquals(null, provider.lastRequest)
    }

    @Test
    fun rejectsAggregateExcerptBytesBeforeCallingProvider() = runBlocking {
        val provider = FakeProvider(events("""{"templateId":"medical-certificate","fields":[]}"""))
        val excerpts = listOf("source-1", "source-2", "source-3").map { sourceId ->
            LlmContentPart.UntrustedDocumentExcerpt(
                sourceId = sourceId,
                sourceLabel = sourceId,
                text = "x".repeat(1_500),
                sourceStartUtf16 = 0,
                sourceEndUtf16 = 1_500
            )
        }
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("qwen-local"), template,
            setOf("source-1", "source-2", "source-3"), excerpts
        )

        assertEquals(
            DocumentDraftGenerationFailure.SOURCE_EXCERPT_TOO_LARGE,
            (result as DocumentDraftGenerationResult.Failure).reason
        )
        assertEquals(null, provider.lastRequest)
    }

    @Test
    fun rejectsExcerptOffsetsThatDoNotMatchUtf16TextLength() {
        // The current LLM contract rejects malformed ranges at construction,
        // before any workflow or provider can receive them.
        val failure = runCatching {
            excerpt.copy(sourceEndUtf16 = excerpt.sourceEndUtf16 + 1)
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
    }

    @Test
    fun acceptsSupplementaryCharacterWithCorrectUtf16Range() = runBlocking {
        val provider = FakeProvider(events("""{"templateId":"medical-certificate","fields":[]}"""))
        val text = "A\uD83D\uDE00B"
        assertEquals(4, text.length)
        val selected = excerpt.copy(text = text, sourceStartUtf16 = 10, sourceEndUtf16 = 14)
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("qwen-local"), template,
            setOf("source-1"), listOf(selected)
        )
        assertTrue(result is DocumentDraftGenerationResult.Success)
        assertTrue(provider.lastRequest!!.messages.last().content.contains(selected))
        assertTrue(runCatching { selected.copy(sourceEndUtf16 = 13) }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun rejectsOversizedTemplateSchemaBeforeCallingProvider() = runBlocking {
        val largeTemplate = DocumentDraftTemplate(
            templateId = "large-template",
            fields = (0 until 40).map { index ->
                DocumentDraftTemplateField(
                    fieldId = "field-$index",
                    label = "L".repeat(DocumentDraftField.MAX_LABEL_LENGTH)
                )
            }
        )
        val provider = FakeProvider(events("""{"templateId":"large-template","fields":[]}"""))
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("qwen-local"), largeTemplate,
            setOf("source-1"), listOf(excerpt)
        )

        assertEquals(
            DocumentDraftGenerationFailure.TEMPLATE_SCHEMA_TOO_LARGE,
            (result as DocumentDraftGenerationResult.Failure).reason
        )
        assertEquals(null, provider.lastRequest)
    }

    @Test
    fun rejectsExcerptsOutsideSelectedDocumentScopeBeforeCallingProvider() = runBlocking {
        val provider = FakeProvider(events("""{"templateId":"medical-certificate","fields":[]}"""))
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("qwen-local"), template,
            setOf("source-1"),
            listOf(excerpt.copy(sourceId = "unselected-document"))
        )

        assertEquals(
            DocumentDraftGenerationFailure.INVALID_SOURCE_SCOPE,
            (result as DocumentDraftGenerationResult.Failure).reason
        )
        assertEquals(null, provider.lastRequest)
    }

    @Test
    fun rejectsToolProposalsInDocumentDraftGeneration() = runBlocking {
        val provider = FakeProvider(
            listOf(
                LlmEvent.Started("draft-request"),
                LlmEvent.ToolCallProposed(
                    "draft-request",
                    LlmToolCallProposal("call-1", "document.write", "{}")
                )
            )
        )
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("qwen-local"), template,
            setOf("source-1"), listOf(excerpt)
        )

        assertEquals(
            DocumentDraftGenerationFailure.UNEXPECTED_TOOL_PROPOSAL,
            (result as DocumentDraftGenerationResult.Failure).reason
        )
        assertEquals(1, provider.cancelCount)
    }

    @Test
    fun rejectsTruncatedAndInvalidJsonOutput() = runBlocking {
        val truncated = FakeProvider(events("{}", LlmFinishReason.LENGTH))
        val truncatedResult = workflow(truncated).generate(
            "draft-request", LlmModelId("qwen-local"), template,
            setOf("source-1"), listOf(excerpt)
        )
        assertEquals(
            DocumentDraftGenerationFailure.OUTPUT_TRUNCATED,
            (truncatedResult as DocumentDraftGenerationResult.Failure).reason
        )

        val invalid = FakeProvider(events("not-json"))
        val invalidResult = workflow(invalid).generate(
            "draft-request", LlmModelId("qwen-local"), template,
            setOf("source-1"), listOf(excerpt)
        )
        assertEquals(
            DocumentDraftGenerationFailure.INVALID_STRUCTURED_OUTPUT,
            (invalidResult as DocumentDraftGenerationResult.Failure).reason
        )
    }

    @Test
    fun cancelsProviderWhenStructuredOutputExceedsLimit() = runBlocking {
        val provider = FakeProvider(events("x".repeat(DocumentDraftProposalParser.MAX_PROPOSAL_BYTES + 1)))
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("qwen-local"), template,
            setOf("source-1"), listOf(excerpt)
        )

        assertEquals(
            DocumentDraftGenerationFailure.OUTPUT_TOO_LARGE,
            (result as DocumentDraftGenerationResult.Failure).reason
        )
        assertEquals(1, provider.cancelCount)
    }

    @Test
    fun enforcesUtf8LimitWhenProviderSplitsASupplementaryCharacter() = runBlocking {
        val symbol = "🧪"
        val provider = FakeProvider(listOf(
            LlmEvent.TextDelta("draft-request", "x".repeat(DocumentDraftProposalParser.MAX_PROPOSAL_BYTES - 3)),
            LlmEvent.TextDelta("draft-request", symbol.substring(0, 1)),
            LlmEvent.TextDelta("draft-request", symbol.substring(1)),
            LlmEvent.Completed("draft-request", LlmFinishReason.STOP)
        ))
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("local-test"), template, emptySet(), emptyList()
        )
        assertEquals(DocumentDraftGenerationResult.Failure(DocumentDraftGenerationFailure.OUTPUT_TOO_LARGE), result)
        assertEquals(1, provider.cancelCount)
    }

    @Test
    fun rejectsMismatchedRequestId() = runBlocking {
        val provider = FakeProvider(
            listOf(
                LlmEvent.Started("different-request"),
                LlmEvent.Completed("different-request", LlmFinishReason.STOP)
            )
        )
        val result = workflow(provider).generate(
            "draft-request", LlmModelId("qwen-local"), template,
            setOf("source-1"), listOf(excerpt)
        )

        assertEquals(
            DocumentDraftGenerationFailure.PROVIDER_PROTOCOL_ERROR,
            (result as DocumentDraftGenerationResult.Failure).reason
        )
        assertEquals(1, provider.cancelCount)
    }

    @Test(timeout = 5000)
    fun initialCancellationStopsBeforeValidationOrProviderInteraction() = runBlocking {
        for (mode in LlmExecutionMode.entries) {
            val provider = FakeProvider(events("""{"templateId":"medical-certificate","fields":[]}"""))
            val progress = mutableListOf<DocumentDraftGenerationProgress>()
            var returnedNormally = false
            val generationJob = launch {
                currentCoroutineContext().cancel()
                workflow(provider).generate(
                    "draft-request", LlmModelId("local-test"), template,
                    emptySet(), emptyList(), executionMode = mode
                ) { progress += it }
                returnedNormally = true
            }
            generationJob.join()

            assertTrue(generationJob.isCancelled)
            assertFalse(returnedNormally)
            assertTrue(progress.isEmpty())
            assertEquals(0, provider.generateCount)
            assertEquals(0, provider.cancelCount)
        }
    }

    @Test(timeout = 5000)
    fun cancellationAtGeneratingDoesNotStartOrCancelProvider() = runBlocking {
        val provider = FakeProvider(events("""{"templateId":"medical-certificate","fields":[]}"""))
        val progress = mutableListOf<DocumentDraftGenerationProgress>()
        var returnedNormally = false
        val generationJob = launch {
            workflow(provider).generate(
                "draft-request", LlmModelId("local-test"), template, emptySet(), emptyList()
            ) { stage ->
                progress += stage
                if (stage == DocumentDraftGenerationProgress.GENERATING) {
                    currentCoroutineContext().cancel()
                }
            }
            returnedNormally = true
        }
        generationJob.join()

        assertTrue(generationJob.isCancelled)
        assertFalse(returnedNormally)
        assertEquals(listOf(DocumentDraftGenerationProgress.GENERATING), progress)
        assertEquals(0, provider.generateCount)
        assertEquals(0, provider.cancelCount)
    }

    @Test(timeout = 5000)
    fun cancellationAtValidatingDoesNotParseOrReturnDraft() = runBlocking {
        val provider = FakeProvider(events("""{"templateId":"medical-certificate","fields":[]}"""))
        var parserCalls = 0
        val workflow = DocumentDraftAssistantWorkflow(provider) { output, request, schema, sources ->
            parserCalls++
            DocumentDraftProposalParser.parse(output, request, schema, sources)
        }
        val progress = mutableListOf<DocumentDraftGenerationProgress>()
        var returnedNormally = false
        val generationJob = launch {
            workflow.generate(
                "draft-request", LlmModelId("local-test"), template, emptySet(), emptyList()
            ) { stage ->
                progress += stage
                if (stage == DocumentDraftGenerationProgress.VALIDATING) {
                    // The cooperative provider flow has already completed. Cancellation
                    // must still stop synchronous parsing without a manually thrown error.
                    currentCoroutineContext().cancel()
                }
            }
            returnedNormally = true
        }
        generationJob.join()

        assertTrue(generationJob.isCancelled)
        assertFalse(returnedNormally)
        assertEquals(listOf(DocumentDraftGenerationProgress.GENERATING, DocumentDraftGenerationProgress.VALIDATING), progress)
        assertEquals(0, parserCalls)
        assertEquals(1, provider.generateCount)
        assertEquals(1, provider.cancelCount)
    }

    @Test(timeout = 5000)
    fun cancellationDuringParsingDoesNotReturnDraft() = runBlocking {
        val provider = FakeProvider(events("""{"templateId":"medical-certificate","fields":[]}"""))
        var parserCalls = 0
        var returnedNormally = false
        val generationJob = launch {
            val generationContext = currentCoroutineContext()
            val workflow = DocumentDraftAssistantWorkflow(provider) { output, request, schema, sources ->
                parserCalls++
                generationContext.cancel()
                DocumentDraftProposalParser.parse(output, request, schema, sources)
            }
            workflow.generate(
                "draft-request", LlmModelId("local-test"), template, emptySet(), emptyList()
            )
            returnedNormally = true
        }
        generationJob.join()

        assertTrue(generationJob.isCancelled)
        assertFalse(returnedNormally)
        assertEquals(1, parserCalls)
        assertEquals(1, provider.generateCount)
        assertEquals(1, provider.cancelCount)
    }
}
