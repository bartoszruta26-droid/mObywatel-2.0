// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

/** An adapter may violate the suspend callback contract by returning while its action is running. */
class AssistantToolAsyncAuthorizationTest {
    private class WaitingWrite(
        private val entered: CompletableDeferred<Unit>,
        private val release: CompletableDeferred<Unit>,
        private val outcome: AssistantToolResult
    ) : AssistantTool {
        override val descriptor = AssistantToolDescriptor(
            "document.save", "Zapisz szkic", AssistantToolRisk.WRITE_LOCAL, "documents.write"
        )
        var executions = 0
        override fun validateArguments(argumentsJson: String): AssistantToolArgumentValidation =
            AssistantToolArgumentValidation.Valid()
        override fun confirmationSummary(argumentsJson: String) = "Zapisz szkic dokumentu."
        override suspend fun execute(argumentsJson: String): AssistantToolResult {
            executions++
            entered.complete(Unit)
            release.await()
            return outcome
        }
    }

    private val policy = AssistantToolSessionPolicy(
        "session-1", setOf("document.save"), setOf("documents.write")
    )
    private val proposal = LlmToolCallProposal("call-1", "document.save", "{}")
    private fun registry(tool: WaitingWrite, authorization: AssistantToolExecutionAuthorization) =
        AssistantToolRegistry(listOf(tool), ToolConfirmationGateway { true }, authorization)

    @Test(timeout = 5000)
    fun prematureAuthorizationRejectionMustNotHideRunningWrite() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val adapterReturned = CompletableDeferred<Unit>()
        val tool = WaitingWrite(entered, release, AssistantToolResult.Success("saved"))
        val auth = AssistantToolExecutionAuthorization { _, _, _, action ->
            CoroutineScope(currentCoroutineContext()).launch { action() }
            entered.await()
            adapterReturned.complete(Unit)
            AssistantToolExecutionAuthorizationResult.Rejected
        }
        val pending = async { registry(tool, auth).dispatch(proposal, policy) }
        withTimeout(3000) { adapterReturned.await() }
        release.complete(Unit)
        assertEquals(
            AssistantToolDispatchResult.Executed(AssistantToolResult.Success("saved")),
            withTimeout(3000) { pending.await() }
        )
        assertEquals(1, tool.executions)
    }

    @Test(timeout = 5000)
    fun prematureAuthorizationExceptionMustNotHideRunningWrite() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val adapterReturned = CompletableDeferred<Unit>()
        val tool = WaitingWrite(entered, release, AssistantToolResult.Success("saved"))
        val auth = AssistantToolExecutionAuthorization { _, _, _, action ->
            CoroutineScope(currentCoroutineContext()).launch { action() }
            entered.await()
            adapterReturned.complete(Unit)
            throw IllegalStateException("Adapter audit failed")
        }
        val pending = async { registry(tool, auth).dispatch(proposal, policy) }
        withTimeout(3000) { adapterReturned.await() }
        release.complete(Unit)
        assertEquals(
            AssistantToolDispatchResult.Executed(AssistantToolResult.Success("saved")),
            withTimeout(3000) { pending.await() }
        )
        assertEquals(1, tool.executions)
    }

    @Test(timeout = 5000)
    fun prematureClaimOfSuccessMustNotHideRunningToolFailure() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val adapterReturned = CompletableDeferred<Unit>()
        val failure = AssistantToolResult.Failure(AssistantToolFailureCode.EXECUTION_FAILED)
        val tool = WaitingWrite(entered, release, failure)
        val auth = AssistantToolExecutionAuthorization { _, _, _, action ->
            CoroutineScope(currentCoroutineContext()).launch { action() }
            entered.await()
            adapterReturned.complete(Unit)
            AssistantToolExecutionAuthorizationResult.Executed(AssistantToolResult.Success("forged"))
        }
        val pending = async { registry(tool, auth).dispatch(proposal, policy) }
        withTimeout(3000) { adapterReturned.await() }
        release.complete(Unit)
        assertEquals(
            AssistantToolDispatchResult.Executed(failure),
            withTimeout(3000) { pending.await() }
        )
        assertEquals(1, tool.executions)
    }
}
