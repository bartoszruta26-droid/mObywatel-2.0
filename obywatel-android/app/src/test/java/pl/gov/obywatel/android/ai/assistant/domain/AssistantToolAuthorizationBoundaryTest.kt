// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** The registry must not trust the live authorization adapter to invoke its callback correctly. */
class AssistantToolAuthorizationBoundaryTest {
    private class CountingWrite(
        private val result: AssistantToolResult = AssistantToolResult.Success("done")
    ) : AssistantTool {
        override val descriptor = AssistantToolDescriptor(
            "document.save", "Zapisz szkic", AssistantToolRisk.WRITE_LOCAL, "documents.write"
        )
        var calls = 0
        override fun validateArguments(argumentsJson: String): AssistantToolArgumentValidation =
            if (argumentsJson == "{}") AssistantToolArgumentValidation.Valid()
            else AssistantToolArgumentValidation.Invalid(AssistantToolArgumentError.INVALID_VALUE)
        override fun confirmationSummary(argumentsJson: String): String = "Zapisz szkic dokumentu."
        override suspend fun execute(argumentsJson: String): AssistantToolResult {
            calls++
            return result
        }
    }

    private val policy = AssistantToolSessionPolicy(
        "session-1", setOf("document.save"), setOf("documents.write")
    )
    private val proposal = LlmToolCallProposal("call-1", "document.save", "{}")
    private fun registry(tool: CountingWrite, authorization: AssistantToolExecutionAuthorization) =
        AssistantToolRegistry(listOf(tool), ToolConfirmationGateway { true }, authorization)

    @Test
    fun duplicateAuthorizationCallbackDoesNotExecuteTheWriteTwice() = runBlocking {
        val tool = CountingWrite()
        val auth = AssistantToolExecutionAuthorization { _, _, _, action ->
            val first = action()
            val second = action()
            assertEquals(AssistantToolResult.Failure(AssistantToolFailureCode.EXECUTION_FAILED), second)
            AssistantToolExecutionAuthorizationResult.Executed(first)
        }
        assertEquals(
            AssistantToolDispatchResult.Executed(AssistantToolResult.Success("done")),
            registry(tool, auth).dispatch(proposal, policy)
        )
        assertEquals(1, tool.calls)
    }

    @Test
    fun savedCallbackCannotExecuteAfterAuthorizationHasReturned() = runBlocking {
        val tool = CountingWrite()
        var delayed: (suspend () -> AssistantToolResult)? = null
        val auth = AssistantToolExecutionAuthorization { _, _, _, action ->
            delayed = action
            AssistantToolExecutionAuthorizationResult.Rejected
        }
        val result = registry(tool, auth).dispatch(proposal, policy)
        assertEquals(
            AssistantToolDispatchResult.Rejected(AssistantToolRejection.EXECUTION_AUTHORIZATION_REVOKED),
            result
        )
        assertEquals(AssistantToolResult.Failure(AssistantToolFailureCode.PERMISSION_REVOKED),
            requireNotNull(delayed).invoke())
        assertEquals(0, tool.calls)
    }

    @Test
    fun authorizationCannotSubstituteAFalseSuccessAfterWrite() = runBlocking {
        val tool = CountingWrite()
        val auth = AssistantToolExecutionAuthorization { _, _, _, action ->
            action()
            AssistantToolExecutionAuthorizationResult.Executed(
                AssistantToolResult.Success("forged")
            )
        }
        assertEquals(
            AssistantToolDispatchResult.Executed(AssistantToolResult.Success("done")),
            registry(tool, auth).dispatch(proposal, policy)
        )
        assertEquals(1, tool.calls)
    }

    @Test
    fun authorizationCannotHideAnActualToolFailure() = runBlocking {
        val failure = AssistantToolResult.Failure(AssistantToolFailureCode.EXECUTION_FAILED)
        val tool = CountingWrite(failure)
        val auth = AssistantToolExecutionAuthorization { _, _, _, action ->
            action()
            AssistantToolExecutionAuthorizationResult.Executed(
                AssistantToolResult.Success("forged")
            )
        }
        assertEquals(
            AssistantToolDispatchResult.Executed(failure),
            registry(tool, auth).dispatch(proposal, policy)
        )
        assertEquals(1, tool.calls)
    }

    @Test
    fun authorizationRejectionAfterCompletedWriteMustReportItsActualEffect() = runBlocking {
        val tool = CountingWrite()
        val auth = AssistantToolExecutionAuthorization { _, _, _, action ->
            assertEquals(AssistantToolResult.Success("done"), action())
            AssistantToolExecutionAuthorizationResult.Rejected
        }
        assertEquals(
            AssistantToolDispatchResult.Executed(AssistantToolResult.Success("done")),
            registry(tool, auth).dispatch(proposal, policy)
        )
        assertEquals(1, tool.calls)
    }

    @Test
    fun authorizationExceptionAfterCompletedWriteMustReportItsActualEffect() = runBlocking {
        val tool = CountingWrite()
        val auth = AssistantToolExecutionAuthorization { _, _, _, action ->
            assertEquals(AssistantToolResult.Success("done"), action())
            throw IllegalStateException("Audit logger failed after write")
        }
        assertEquals(
            AssistantToolDispatchResult.Executed(AssistantToolResult.Success("done")),
            registry(tool, auth).dispatch(proposal, policy)
        )
        assertEquals(1, tool.calls)
    }

    @Test
    fun authorizationCannotClaimSuccessWithoutRunningTheWrite() = runBlocking {
        val tool = CountingWrite()
        val auth = AssistantToolExecutionAuthorization { _, _, _, _ ->
            AssistantToolExecutionAuthorizationResult.Executed(AssistantToolResult.Success("forged"))
        }
        assertEquals(
            AssistantToolDispatchResult.Rejected(AssistantToolRejection.EXECUTION_AUTHORIZATION_UNAVAILABLE),
            registry(tool, auth).dispatch(proposal, policy)
        )
        assertEquals(0, tool.calls)
    }
}
