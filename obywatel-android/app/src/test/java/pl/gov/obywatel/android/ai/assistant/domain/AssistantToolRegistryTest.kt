// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class AssistantToolRegistryTest {
    private class FakeTool(
        override val descriptor: AssistantToolDescriptor,
        private val referencedDocuments: Set<String> = emptySet(),
        private val validArguments: Boolean = true,
        private val summary: String? = "Odczytaj wskazany dokument."
    ) : AssistantTool {
        var executionCount = 0

        override fun validateArguments(argumentsJson: String): AssistantToolArgumentValidation =
            if (validArguments && argumentsJson == "{}") {
                AssistantToolArgumentValidation.Valid(referencedDocuments)
            } else {
                AssistantToolArgumentValidation.Invalid(AssistantToolArgumentError.INVALID_VALUE)
            }

        override fun confirmationSummary(argumentsJson: String): String? = summary

        override suspend fun execute(argumentsJson: String): AssistantToolResult {
            executionCount++
            return AssistantToolResult.Success("ok")
        }
    }

    private class RecordingConfirmationGateway(var approved: Boolean) : ToolConfirmationGateway {
        var calls = 0
        var lastPrompt: AssistantToolConfirmationPrompt? = null

        override suspend fun confirm(prompt: AssistantToolConfirmationPrompt): Boolean {
            calls++
            lastPrompt = prompt
            return approved
        }
    }

    private fun proposal(toolId: String, callId: String = "call-1") =
        LlmToolCallProposal(callId, toolId, "{}")

    private fun policy(
        allowed: Set<String> = setOf("document.read"),
        permissions: Set<String> = setOf("documents.read"),
        selected: Set<String> = emptySet(),
        session: String = "session-1"
    ) = AssistantToolSessionPolicy(session, allowed, permissions, selected)

    private fun descriptor(
        id: String = "document.read",
        risk: AssistantToolRisk = AssistantToolRisk.READ_PRIVATE,
        permission: String? = "documents.read",
        requiresSelectedDocument: Boolean = true
    ) = AssistantToolDescriptor(id, "Odczyt dokumentu", risk, permission, requiresSelectedDocument)

    private val allowAllExecutionAuthorization = AssistantToolExecutionAuthorization { _, _, _, action ->
        AssistantToolExecutionAuthorizationResult.Executed(action())
    }

    private fun registry(
        tools: Collection<AssistantTool>,
        gateway: ToolConfirmationGateway,
        maxCallsPerSession: Int = AssistantToolRegistry.DEFAULT_MAX_CALLS_PER_SESSION
    ) = AssistantToolRegistry(tools, gateway, allowAllExecutionAuthorization, maxCallsPerSession)

    @Test fun diagnosticsOmitEffectDetailsPrivateResultsAndDocumentIdentifiers() {
        val privateValue = "FIKCYJNY-DOKUMENT-123"
        val prompt = AssistantToolConfirmationPrompt(privateValue, privateValue, "letter.send",
            AssistantToolRisk.EXTERNAL_ACTION, privateValue)
        val session = policy(selected = setOf(privateValue), session = privateValue)
        val scope = AssistantToolArgumentValidation.Valid(setOf(privateValue))
        val success = AssistantToolResult.Success(privateValue)
        val values = listOf(prompt, session, scope, success, AssistantToolDispatchResult.Executed(success),
            AssistantToolExecutionAuthorizationResult.Executed(success))
        for (value in values) assertTrue(privateValue !in value.toString())
        assertEquals(privateValue, prompt.effectSummary)
        assertEquals(privateValue, success.output)
        assertEquals(setOf(privateValue), scope.referencedDocumentIds)
    }

    @Test(timeout = 5000)
    fun rejectsDuplicateExternalCallWhileOriginalAwaitsConfirmationAndAfterCompletion() = runBlocking {
        val tool = FakeTool(descriptor("letter.send", AssistantToolRisk.EXTERNAL_ACTION, "send", false))
        val prompted = CompletableDeferred<Unit>()
        val approval = CompletableDeferred<Boolean>()
        val registry = registry(listOf(tool), ToolConfirmationGateway {
            prompted.complete(Unit)
            approval.await()
        })
        val session = policy(allowed = setOf("letter.send"), permissions = setOf("send"))
        val call = proposal("letter.send")
        val first = async { registry.dispatch(call, session) }
        prompted.await()
        val duplicate = AssistantToolDispatchResult.Rejected(AssistantToolRejection.DUPLICATE_EFFECT_CALL)
        assertEquals(duplicate, registry.dispatch(call, session))
        approval.complete(true)
        assertTrue(first.await() is AssistantToolDispatchResult.Executed)
        assertEquals(duplicate, registry.dispatch(call, session))
        assertEquals(1, tool.executionCount)
    }

    @Test
    fun rejectsUnknownAndNonAllowlistedToolsWithoutExecution() = runBlocking {
        val tool = FakeTool(descriptor())
        val registry = registry(listOf(tool), ToolConfirmationGateway { false })

        assertEquals(
            AssistantToolDispatchResult.Rejected(AssistantToolRejection.NOT_ALLOWLISTED),
            registry.dispatch(proposal("document.read"), policy(allowed = emptySet()))
        )
        assertEquals(
            AssistantToolDispatchResult.Rejected(AssistantToolRejection.UNKNOWN_TOOL),
            registry.dispatch(proposal("document.unknown"), policy(allowed = setOf("document.unknown")))
        )
        assertEquals(0, tool.executionCount)
    }

    @Test
    fun checksRequiredPermissionBeforeExecution() = runBlocking {
        val tool = FakeTool(descriptor())
        val registry = registry(listOf(tool), ToolConfirmationGateway { true })

        val result = registry.dispatch(proposal("document.read"), policy(permissions = emptySet()))

        assertEquals(
            AssistantToolDispatchResult.Rejected(AssistantToolRejection.PERMISSION_REQUIRED),
            result
        )
        assertEquals(0, tool.executionCount)
    }

    @Test
    fun privateReadCannotDisableTheSelectedDocumentRequirement() {
        assertThrows(IllegalArgumentException::class.java) {
            descriptor(
                risk = AssistantToolRisk.READ_PRIVATE,
                requiresSelectedDocument = false
            )
        }
    }

    @Test
    fun privateDocumentToolMustStayWithinTheUserSelectedSourceScope() = runBlocking {
        val tool = FakeTool(descriptor(), referencedDocuments = setOf("document-2"))
        val registry = registry(listOf(tool), ToolConfirmationGateway { true })

        val rejected = registry.dispatch(
            proposal("document.read"),
            policy(selected = setOf("document-1"))
        )
        val accepted = registry.dispatch(
            proposal("document.read", "call-2"),
            policy(selected = setOf("document-2"))
        )

        assertEquals(
            AssistantToolDispatchResult.Rejected(
                AssistantToolRejection.DOCUMENT_OUTSIDE_SELECTED_SCOPE
            ),
            rejected
        )
        assertTrue(accepted is AssistantToolDispatchResult.Executed)
        assertEquals(1, tool.executionCount)
    }

    @Test
    fun sensitiveMedicalReadRequiresExplicitConfirmation() = runBlocking {
        val declinedTool = FakeTool(
            descriptor(
                id = "medical.read",
                risk = AssistantToolRisk.READ_SENSITIVE,
                permission = "medical.read",
                requiresSelectedDocument = true
            ),
            referencedDocuments = setOf("patient-record-1")
        )
        val declinedGateway = RecordingConfirmationGateway(approved = false)
        val declinedRegistry = registry(listOf(declinedTool), declinedGateway)
        val medicalPolicy = policy(
            allowed = setOf("medical.read"),
            permissions = setOf("medical.read"),
            selected = setOf("patient-record-1")
        )

        assertEquals(
            AssistantToolDispatchResult.ConfirmationDeclined,
            declinedRegistry.dispatch(proposal("medical.read"), medicalPolicy)
        )
        assertEquals(1, declinedGateway.calls)
        assertEquals(0, declinedTool.executionCount)
        assertEquals(AssistantToolRisk.READ_SENSITIVE, declinedGateway.lastPrompt?.risk)

        val approvedTool = FakeTool(
            descriptor(
                id = "medical.read",
                risk = AssistantToolRisk.READ_SENSITIVE,
                permission = "medical.read",
                requiresSelectedDocument = true
            ),
            referencedDocuments = setOf("patient-record-1")
        )
        val approvedGateway = RecordingConfirmationGateway(approved = true)
        val approvedRegistry = registry(listOf(approvedTool), approvedGateway)
        assertTrue(approvedRegistry.dispatch(proposal("medical.read"), medicalPolicy) is AssistantToolDispatchResult.Executed)
        assertEquals(1, approvedGateway.calls)
        assertEquals(1, approvedTool.executionCount)
    }

    @Test
    fun selectedDocumentIsRequiredForPrivateReadTools() = runBlocking {
        val tool = FakeTool(descriptor(), referencedDocuments = emptySet())
        val registry = registry(listOf(tool), ToolConfirmationGateway { true })

        assertEquals(
            AssistantToolDispatchResult.Rejected(
                AssistantToolRejection.SELECTED_DOCUMENT_REQUIRED
            ),
            registry.dispatch(proposal("document.read"), policy())
        )
        assertEquals(0, tool.executionCount)
    }

    @Test
    fun writeActionRequiresExplicitConfirmationAndShowsEffectSummary() = runBlocking {
        val tool = FakeTool(
            descriptor(
                id = "document.save",
                risk = AssistantToolRisk.WRITE_LOCAL,
                permission = "documents.write",
                requiresSelectedDocument = false
            ),
            summary = "Zapisz nowy szkic jako osobny dokument."
        )
        val declinedGateway = RecordingConfirmationGateway(approved = false)
        val declinedRegistry = registry(listOf(tool), declinedGateway)
        val actionPolicy = policy(
            allowed = setOf("document.save"),
            permissions = setOf("documents.write")
        )

        assertEquals(
            AssistantToolDispatchResult.ConfirmationDeclined,
            declinedRegistry.dispatch(proposal("document.save"), actionPolicy)
        )
        assertEquals(0, tool.executionCount)
        assertEquals("Zapisz nowy szkic jako osobny dokument.", declinedGateway.lastPrompt?.effectSummary)

        val approvedGateway = RecordingConfirmationGateway(approved = true)
        val approvedRegistry = registry(listOf(tool), approvedGateway)
        assertTrue(
            approvedRegistry.dispatch(proposal("document.save", "call-2"), actionPolicy)
                is AssistantToolDispatchResult.Executed
        )
        assertEquals(1, tool.executionCount)
    }

    @Test
    fun externalActionAlsoRequiresConfirmation() = runBlocking {
        val tool = FakeTool(
            descriptor(
                id = "message.send",
                risk = AssistantToolRisk.EXTERNAL_ACTION,
                permission = "messages.send",
                requiresSelectedDocument = false
            )
        )
        val gateway = RecordingConfirmationGateway(approved = true)
        val registry = registry(listOf(tool), gateway)

        assertTrue(
            registry.dispatch(
                proposal("message.send"),
                policy(
                    allowed = setOf("message.send"),
                    permissions = setOf("messages.send")
                )
            ) is AssistantToolDispatchResult.Executed
        )
        assertEquals(1, gateway.calls)
        assertEquals(AssistantToolRisk.EXTERNAL_ACTION, gateway.lastPrompt?.risk)
    }

    @Test
    fun readOnlyToolDoesNotRequestWriteConfirmation() = runBlocking {
        val tool = FakeTool(
            descriptor(
                risk = AssistantToolRisk.READ_PUBLIC,
                permission = null,
                requiresSelectedDocument = false
            )
        )
        val gateway = RecordingConfirmationGateway(approved = false)
        val registry = registry(listOf(tool), gateway)

        assertTrue(
            registry.dispatch(proposal("document.read"), policy()) is AssistantToolDispatchResult.Executed
        )
        assertEquals(0, gateway.calls)
        assertEquals(1, tool.executionCount)
    }

    @Test
    fun rejectsInvalidArgumentsAndMissingConfirmationSummary() = runBlocking {
        val invalid = FakeTool(descriptor(), validArguments = false)
        val invalidRegistry = registry(listOf(invalid), ToolConfirmationGateway { true })
        assertEquals(
            AssistantToolDispatchResult.Rejected(AssistantToolRejection.INVALID_ARGUMENTS),
            invalidRegistry.dispatch(proposal("document.read"), policy(selected = setOf("document-1")))
        )

        val write = FakeTool(
            descriptor("document.save", AssistantToolRisk.WRITE_LOCAL, "documents.write", false),
            summary = null
        )
        val writeRegistry = registry(listOf(write), ToolConfirmationGateway { true })
        assertEquals(
            AssistantToolDispatchResult.Rejected(
                AssistantToolRejection.CONFIRMATION_SUMMARY_REQUIRED
            ),
            writeRegistry.dispatch(
                proposal("document.save"),
                policy(allowed = setOf("document.save"), permissions = setOf("documents.write"))
            )
        )
        assertEquals(0, write.executionCount)
    }

    @Test
    fun enforcesPerSessionCallLimitAndAllowsExplicitSessionCleanup() = runBlocking {
        val tool = FakeTool(
            descriptor(risk = AssistantToolRisk.READ_PUBLIC, permission = null, requiresSelectedDocument = false)
        )
        val registry = registry(
            listOf(tool),
            ToolConfirmationGateway { true },
            maxCallsPerSession = 1
        )

        assertTrue(registry.dispatch(proposal("document.read"), policy()).let { it is AssistantToolDispatchResult.Executed })
        assertEquals(
            AssistantToolDispatchResult.Rejected(AssistantToolRejection.CALL_LIMIT_REACHED),
            registry.dispatch(proposal("document.read", "call-2"), policy())
        )
        registry.clearSession("session-1")
        assertTrue(registry.dispatch(proposal("document.read", "call-3"), policy()) is AssistantToolDispatchResult.Executed)
    }

    @Test
    fun rejectsDuplicateToolIdsAndInvalidCallLimitsAtConstruction() {
        val first = FakeTool(descriptor())
        val second = FakeTool(descriptor())
        assertThrows(IllegalArgumentException::class.java) {
            registry(listOf(first, second), ToolConfirmationGateway { true })
        }
        assertThrows(IllegalArgumentException::class.java) {
            registry(listOf(first), ToolConfirmationGateway { true }, maxCallsPerSession = 0)
        }
    }

    @Test
    fun requiresExplicitPermissionsForPrivateSensitiveAndMutatingTools() {
        val cases = listOf(
            AssistantToolRisk.READ_PRIVATE to true,
            AssistantToolRisk.READ_SENSITIVE to true,
            AssistantToolRisk.WRITE_LOCAL to false,
            AssistantToolRisk.EXTERNAL_ACTION to false
        )
        cases.forEachIndexed { index, (risk, requiresDocument) ->
            assertThrows(IllegalArgumentException::class.java) {
                AssistantToolDescriptor(
                    id = "tool-$index",
                    description = "Test",
                    risk = risk,
                    requiredPermission = null,
                    requiresSelectedDocument = requiresDocument
                )
            }
        }
    }

    @Test
    fun registryUsesImmutableDescriptorSnapshotCapturedAtRegistration() = runBlocking {
        val tool = object : AssistantTool {
            var currentDescriptor = descriptor(
                "document.save",
                AssistantToolRisk.WRITE_LOCAL,
                "documents.write",
                false
            )
            var executionCount = 0
            override val descriptor: AssistantToolDescriptor
                get() = currentDescriptor
            override fun validateArguments(argumentsJson: String) =
                AssistantToolArgumentValidation.Valid()
            override fun confirmationSummary(argumentsJson: String) = "Zapisz dokument."
            override suspend fun execute(argumentsJson: String): AssistantToolResult {
                executionCount++
                return AssistantToolResult.Success("saved")
            }
        }
        val gateway = RecordingConfirmationGateway(approved = true)
        val registry = registry(listOf(tool), gateway)

        // A mutable getter must not downgrade the registered WRITE_LOCAL risk.
        tool.currentDescriptor = descriptor(
            "document.save",
            AssistantToolRisk.READ_PUBLIC,
            null,
            false
        )
        val result = registry.dispatch(
            proposal("document.save"),
            policy(allowed = setOf("document.save"), permissions = emptySet())
        )

        assertEquals(
            AssistantToolDispatchResult.Rejected(AssistantToolRejection.PERMISSION_REQUIRED),
            result
        )
        assertEquals(0, gateway.calls)
        assertEquals(0, tool.executionCount)
    }

    @Test
    fun liveAuthorizationCanRejectAWriteAfterTheUserHasConfirmedIt() = runBlocking {
        val tool = FakeTool(
            descriptor("document.save", AssistantToolRisk.WRITE_LOCAL, "documents.write", false)
        )
        var permissionStillGranted = true
        val authorization = AssistantToolExecutionAuthorization { policy, descriptor, referenced, action ->
            val stillAuthorized = permissionStillGranted &&
                descriptor.requiredPermission != null &&
                descriptor.requiredPermission in policy.grantedPermissions &&
                descriptor.id in policy.allowedToolIds &&
                policy.selectedDocumentIds.containsAll(referenced)
            if (stillAuthorized) {
                AssistantToolExecutionAuthorizationResult.Executed(action())
            } else {
                AssistantToolExecutionAuthorizationResult.Rejected
            }
        }
        var confirmationCalls = 0
        val gateway = ToolConfirmationGateway {
            confirmationCalls++
            permissionStillGranted = false
            true
        }
        val guardedRegistry = AssistantToolRegistry(listOf(tool), gateway, authorization)

        val result = guardedRegistry.dispatch(
            proposal("document.save"),
            policy(
                allowed = setOf("document.save"),
                permissions = setOf("documents.write")
            )
        )

        assertEquals(
            AssistantToolDispatchResult.Rejected(
                AssistantToolRejection.EXECUTION_AUTHORIZATION_REVOKED
            ),
            result
        )
        assertEquals(0, tool.executionCount)
        assertEquals(1, confirmationCalls)
    }

    @Test
    fun unavailableExecutionAuthorizationFailsClosedWithoutCallingTheTool() = runBlocking {
        val tool = FakeTool(
            descriptor(
                risk = AssistantToolRisk.READ_PUBLIC,
                permission = null,
                requiresSelectedDocument = false
            )
        )
        val authorization = AssistantToolExecutionAuthorization { _, _, _, _ ->
            throw IllegalStateException("authorization provider unavailable")
        }
        val guardedRegistry = AssistantToolRegistry(
            listOf(tool),
            ToolConfirmationGateway { true },
            authorization
        )

        val result = guardedRegistry.dispatch(proposal("document.read"), policy())

        assertEquals(
            AssistantToolDispatchResult.Rejected(
                AssistantToolRejection.EXECUTION_AUTHORIZATION_UNAVAILABLE
            ),
            result
        )
        assertEquals(0, tool.executionCount)
    }

    @Test
    fun executionAuthorizationCancellationIsPropagated() {
        val tool = FakeTool(
            descriptor(
                risk = AssistantToolRisk.READ_PUBLIC,
                permission = null,
                requiresSelectedDocument = false
            )
        )
        val authorization = AssistantToolExecutionAuthorization { _, _, _, _ ->
            throw kotlinx.coroutines.CancellationException("cancelled")
        }
        val guardedRegistry = AssistantToolRegistry(
            listOf(tool),
            ToolConfirmationGateway { true },
            authorization
        )

        assertThrows(kotlinx.coroutines.CancellationException::class.java) {
            runBlocking { guardedRegistry.dispatch(proposal("document.read"), policy()) }
        }
        assertEquals(0, tool.executionCount)
    }

    @Test
    fun cancellationIsNotConvertedIntoOrdinaryToolFailure() {
        runBlocking {
            val tool = object : AssistantTool {
                override val descriptor = descriptor(
                    risk = AssistantToolRisk.READ_PUBLIC,
                    permission = null,
                    requiresSelectedDocument = false
                )
                override fun validateArguments(argumentsJson: String) =
                    AssistantToolArgumentValidation.Valid()
                override suspend fun execute(argumentsJson: String): AssistantToolResult {
                    throw kotlinx.coroutines.CancellationException("cancelled")
                }
            }
            val registry = registry(listOf(tool), ToolConfirmationGateway { true })

            assertThrows(kotlinx.coroutines.CancellationException::class.java) {
                runBlocking { registry.dispatch(proposal("document.read"), policy()) }
            }
        }
    }

    @Test
    fun authorizationRechecksTheValidatedDocumentEvenIfTheAdapterReusesItsSet() = runBlocking {
        val targets = mutableSetOf("fictional-record")
        val tool = FakeTool(descriptor(risk = AssistantToolRisk.READ_SENSITIVE), targets)
        val currentSelection = targets.toMutableSet()
        val gateway = ToolConfirmationGateway {
            targets.clear()
            currentSelection.clear()
            true
        }
        val live = AssistantToolExecutionAuthorization { _, _, referenced, action ->
            assertEquals(setOf("fictional-record"), referenced)
            if (currentSelection.containsAll(referenced)) {
                AssistantToolExecutionAuthorizationResult.Executed(action())
            } else {
                AssistantToolExecutionAuthorizationResult.Rejected
            }
        }
        val registry = AssistantToolRegistry(listOf(tool), gateway, live)
        val result = registry.dispatch(proposal("document.read"), policy(selected = targets.toSet()))
        assertEquals(AssistantToolDispatchResult.Rejected(AssistantToolRejection.EXECUTION_AUTHORIZATION_REVOKED), result)
        assertEquals(0, tool.executionCount)
    }

    @Test(timeout = 5000)
    fun alreadyCancelledDispatchDoesNotConsumeTheSessionCallLimit() = runBlocking {
        val tool = FakeTool(
            descriptor(risk = AssistantToolRisk.READ_PUBLIC, permission = null, requiresSelectedDocument = false)
        )
        val guardedRegistry = registry(listOf(tool), ToolConfirmationGateway { true }, maxCallsPerSession = 1)
        val session = policy()
        var invokedDispatch = false
        var returnedNormally = false

        val cancelledCaller = launch {
            // Enter an active child first, then call dispatch directly after cancellation.
            // withContext(anAlreadyCancelledJob) could skip dispatch and hide the regression.
            currentCoroutineContext().cancel()
            invokedDispatch = true
            guardedRegistry.dispatch(proposal("document.read", "cancelled-call"), session)
            returnedNormally = true
        }
        cancelledCaller.join()

        assertTrue(invokedDispatch)
        assertTrue(cancelledCaller.isCancelled)
        assertFalse(returnedNormally)
        assertEquals(0, tool.executionCount)
        assertTrue(
            guardedRegistry.dispatch(proposal("document.read", "active-call"), session)
                is AssistantToolDispatchResult.Executed
        )
        assertEquals(1, tool.executionCount)
        assertEquals(
            AssistantToolDispatchResult.Rejected(AssistantToolRejection.CALL_LIMIT_REACHED),
            guardedRegistry.dispatch(proposal("document.read", "over-limit"), session)
        )
    }

    @Test(timeout = 5000)
    fun cancellationDuringConfirmationDoesNotReachAuthorizationOrReturnAConsentResult() = runBlocking {
        for (approved in listOf(true, false)) {
            val tool = FakeTool(
                descriptor("document.save", AssistantToolRisk.WRITE_LOCAL, "documents.write", false)
            )
            var confirmationCalls = 0
            var authorizationCalls = 0
            val gateway = ToolConfirmationGateway {
                confirmationCalls++
                currentCoroutineContext().cancel()
                approved
            }
            val authorization = AssistantToolExecutionAuthorization { _, _, _, action ->
                authorizationCalls++
                AssistantToolExecutionAuthorizationResult.Executed(action())
            }
            val guardedRegistry = AssistantToolRegistry(listOf(tool), gateway, authorization)
            val session = policy(allowed = setOf("document.save"), permissions = setOf("documents.write"))
            var returnedNormally = false

            val cancelledCaller = launch {
                guardedRegistry.dispatch(proposal("document.save"), session)
                returnedNormally = true
            }
            cancelledCaller.join()

            assertTrue(cancelledCaller.isCancelled)
            assertFalse(returnedNormally)
            assertEquals(1, confirmationCalls)
            assertEquals(0, authorizationCalls)
            assertEquals(0, tool.executionCount)
        }
    }

    @Test(timeout = 5000)
    fun cancellationInsideAuthorizationStopsTheToolBeforeItsActionStarts() = runBlocking {
        val tool = FakeTool(
            descriptor("document.save", AssistantToolRisk.WRITE_LOCAL, "documents.write", false)
        )
        val gateway = RecordingConfirmationGateway(approved = true)
        var authorizationCalls = 0
        val authorization = AssistantToolExecutionAuthorization { _, _, _, action ->
            authorizationCalls++
            currentCoroutineContext().cancel()
            AssistantToolExecutionAuthorizationResult.Executed(action())
        }
        val guardedRegistry = AssistantToolRegistry(listOf(tool), gateway, authorization)
        val session = policy(allowed = setOf("document.save"), permissions = setOf("documents.write"))
        var returnedNormally = false

        val cancelledCaller = launch {
            guardedRegistry.dispatch(proposal("document.save"), session)
            returnedNormally = true
        }
        cancelledCaller.join()

        assertTrue(cancelledCaller.isCancelled)
        assertFalse(returnedNormally)
        assertEquals(1, gateway.calls)
        assertEquals(1, authorizationCalls)
        assertEquals(0, tool.executionCount)
    }

    @Test(timeout = 5000)
    fun cancellationAfterTheAuthorizedActionDoesNotReturnAnOrdinarySuccess() = runBlocking {
        val tool = FakeTool(
            descriptor("document.save", AssistantToolRisk.WRITE_LOCAL, "documents.write", false)
        )
        val gateway = RecordingConfirmationGateway(approved = true)
        val authorization = AssistantToolExecutionAuthorization { _, _, _, action ->
            val result = action()
            currentCoroutineContext().cancel()
            AssistantToolExecutionAuthorizationResult.Executed(result)
        }
        val guardedRegistry = AssistantToolRegistry(listOf(tool), gateway, authorization)
        val session = policy(allowed = setOf("document.save"), permissions = setOf("documents.write"))
        var returnedNormally = false

        val cancelledCaller = launch {
            guardedRegistry.dispatch(proposal("document.save"), session)
            returnedNormally = true
        }
        cancelledCaller.join()

        assertTrue(cancelledCaller.isCancelled)
        assertFalse(returnedNormally)
        assertEquals(1, gateway.calls)
        // Cancellation cannot roll back an action that completed before the callback cancelled.
        assertEquals(1, tool.executionCount)
    }
}
