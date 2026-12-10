// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantToolSessionRevocationTest {
    private class WriteTool(
        private val beforeResult: suspend () -> Unit = {}
    ) : AssistantTool {
        override val descriptor = AssistantToolDescriptor(
            id = "document.save", description = "Zapisz szkic",
            risk = AssistantToolRisk.WRITE_LOCAL, requiredPermission = "documents.write"
        )
        var executions = 0

        override fun validateArguments(argumentsJson: String) =
            if (argumentsJson == "{}") AssistantToolArgumentValidation.Valid()
            else AssistantToolArgumentValidation.Invalid(AssistantToolArgumentError.INVALID_VALUE)

        override fun confirmationSummary(argumentsJson: String) = "Zapisz wskazany szkic."

        override suspend fun execute(argumentsJson: String): AssistantToolResult {
            executions++
            beforeResult()
            return AssistantToolResult.Success("saved")
        }
    }

    private val policy = AssistantToolSessionPolicy(
        "session-1", setOf("document.save"), setOf("documents.write")
    )
    private fun proposal(id: String) = LlmToolCallProposal(id, "document.save", "{}")
    private val permitAction = AssistantToolExecutionAuthorization { _, _, _, action ->
        AssistantToolExecutionAuthorizationResult.Executed(action())
    }
    private val revoked = AssistantToolDispatchResult.Rejected(
        AssistantToolRejection.EXECUTION_AUTHORIZATION_REVOKED
    )

    @Test(timeout = 5000)
    fun oldWriteWaitingForConsentCannotExecuteAfterSessionClose() = runBlocking {
        val tool = WriteTool()
        val prompted = CompletableDeferred<Unit>()
        val approval = CompletableDeferred<Boolean>()
        val registry = AssistantToolRegistry(listOf(tool), ToolConfirmationGateway {
            prompted.complete(Unit)
            approval.await()
        }, permitAction)
        val pending = async { registry.dispatch(proposal("first"), policy) }
        prompted.await()
        registry.clearSession(policy.sessionId)
        approval.complete(true)
        assertEquals(revoked, pending.await())
        assertEquals(0, tool.executions)
        assertEquals(
            AssistantToolDispatchResult.Executed(AssistantToolResult.Success("saved")),
            registry.dispatch(proposal("second"), policy)
        )
        assertEquals(1, tool.executions)
    }

    @Test(timeout = 5000)
    fun oldWriteWaitingInsideLiveAuthorizationCannotExecuteAfterSessionClose() = runBlocking {
        val tool = WriteTool()
        val entered = CompletableDeferred<Unit>()
        val proceed = CompletableDeferred<Unit>()
        val delayedAuthorization = AssistantToolExecutionAuthorization { _, _, _, action ->
            entered.complete(Unit)
            proceed.await()
            AssistantToolExecutionAuthorizationResult.Executed(action())
        }
        val registry = AssistantToolRegistry(listOf(tool), ToolConfirmationGateway { true },
            delayedAuthorization)
        val pending = async { registry.dispatch(proposal("first"), policy) }
        entered.await()
        registry.clearSession(policy.sessionId)
        proceed.complete(Unit)
        assertEquals(revoked, pending.await())
        assertEquals(0, tool.executions)
        assertTrue(registry.dispatch(proposal("second"), policy) is AssistantToolDispatchResult.Executed)
        assertEquals(1, tool.executions)
    }

    @Test(timeout = 5000)
    fun actionAlreadyStartedBeforeCloseReportsItsActualEffect() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val proceed = CompletableDeferred<Unit>()
        val tool = WriteTool { entered.complete(Unit); proceed.await() }
        val registry = AssistantToolRegistry(listOf(tool), ToolConfirmationGateway { true },
            permitAction)
        val pending = async { registry.dispatch(proposal("first"), policy) }
        entered.await()
        registry.clearSession(policy.sessionId)
        proceed.complete(Unit)
        assertEquals(
            AssistantToolDispatchResult.Executed(AssistantToolResult.Success("saved")),
            pending.await()
        )
        assertEquals(1, tool.executions)
    }
}
