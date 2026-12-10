// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

enum class AssistantToolRisk(val requiresConfirmation: Boolean) {
    READ_PUBLIC(false),
    READ_PRIVATE(false),
    READ_SENSITIVE(true),
    PREPARE_LOCAL_CHANGE(false),
    WRITE_LOCAL(true),
    EXTERNAL_ACTION(true)
}

data class AssistantToolDescriptor(
    val id: String,
    val description: String,
    val risk: AssistantToolRisk,
    val requiredPermission: String? = null,
    val requiresSelectedDocument: Boolean = false
) {
    init {
        require(IDENTIFIER_PATTERN.matches(id))
        require(description.isNotBlank() && description.length <= 256)
        require(requiredPermission == null || IDENTIFIER_PATTERN.matches(requiredPermission))
        val permissionRequired = risk == AssistantToolRisk.READ_PRIVATE ||
            risk == AssistantToolRisk.READ_SENSITIVE ||
            risk == AssistantToolRisk.WRITE_LOCAL ||
            risk == AssistantToolRisk.EXTERNAL_ACTION
        require(!permissionRequired || requiredPermission != null) {
            "Odczyt prywatny, dane wrażliwe, zapis i działanie zewnętrzne wymagają jawnego uprawnienia."
        }
        require(
            (risk != AssistantToolRisk.READ_PRIVATE && risk != AssistantToolRisk.READ_SENSITIVE) ||
                requiresSelectedDocument
        ) {
            "Odczyt prywatny lub wrażliwy zawsze wymaga jawnie wybranego dokumentu."
        }
    }

    private companion object {
        val IDENTIFIER_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    }
}

sealed interface AssistantToolArgumentValidation {
    data class Valid(
        /** IDs extracted by the tool-specific schema validator from its typed arguments. */
        val referencedDocumentIds: Set<String> = emptySet()
    ) : AssistantToolArgumentValidation {
        override fun toString(): String = "Valid(documents=${referencedDocumentIds.size})"

        init {
            require(referencedDocumentIds.size <= AssistantToolSessionPolicy.MAX_SELECTED_DOCUMENTS)
            require(referencedDocumentIds.all { it.isNotBlank() && it.length <= 256 })
        }
    }

    data class Invalid(val reason: AssistantToolArgumentError) : AssistantToolArgumentValidation
}

enum class AssistantToolArgumentError {
    MALFORMED,
    MISSING_FIELD,
    INVALID_VALUE,
    OUT_OF_RANGE
}

sealed interface AssistantToolResult {
    data class Success(val output: String) : AssistantToolResult {
        override fun toString(): String = "Success"

        init { require(output.length <= MAX_OUTPUT_LENGTH) }
    }

    data class Failure(val code: AssistantToolFailureCode) : AssistantToolResult

    companion object {
        const val MAX_OUTPUT_LENGTH = 65_536
    }
}

enum class AssistantToolFailureCode { EXECUTION_FAILED, RESOURCE_UNAVAILABLE, PERMISSION_REVOKED }

interface AssistantTool {
    val descriptor: AssistantToolDescriptor

    /** Must parse and validate the complete argument object; never trust model-generated JSON. */
    fun validateArguments(argumentsJson: String): AssistantToolArgumentValidation

    /** A short, human-readable description of the exact effect, required for confirmed actions. */
    fun confirmationSummary(argumentsJson: String): String? = null

    /** Called only by AssistantToolRegistry after allowlist, permission, scope and consent checks. */
    suspend fun execute(argumentsJson: String): AssistantToolResult
}

data class AssistantToolSessionPolicy(
    val sessionId: String,
    val allowedToolIds: Set<String>,
    val grantedPermissions: Set<String>,
    val selectedDocumentIds: Set<String> = emptySet()
) {
    override fun toString(): String = "AssistantToolSessionPolicy(tools=${allowedToolIds.size})"

    init {
        require(SESSION_ID_PATTERN.matches(sessionId))
        require(allowedToolIds.size <= MAX_SESSION_TOOL_IDS)
        require(grantedPermissions.size <= MAX_SESSION_PERMISSIONS)
        require(selectedDocumentIds.size <= MAX_SELECTED_DOCUMENTS)
        require(allowedToolIds.all(IDENTIFIER_PATTERN::matches))
        require(grantedPermissions.all(IDENTIFIER_PATTERN::matches))
        require(selectedDocumentIds.all { it.isNotBlank() && it.length <= 256 })
    }

    companion object {
        const val MAX_SESSION_TOOL_IDS = 64
        const val MAX_SESSION_PERMISSIONS = 64
        const val MAX_SELECTED_DOCUMENTS = 64
        private val SESSION_ID_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
        private val IDENTIFIER_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    }
}

data class AssistantToolConfirmationPrompt(
    val sessionId: String,
    val callId: String,
    val toolId: String,
    val risk: AssistantToolRisk,
    val effectSummary: String
) {
    override fun toString(): String = "AssistantToolConfirmationPrompt(risk=$risk)"

    init {
        require(IDENTIFIER_PATTERN.matches(sessionId))
        require(IDENTIFIER_PATTERN.matches(callId))
        require(IDENTIFIER_PATTERN.matches(toolId))
        require(effectSummary.isNotBlank() && effectSummary.length <= 512)
        require(risk.requiresConfirmation)
    }

    private companion object {
        val IDENTIFIER_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    }
}

fun interface ToolConfirmationGateway {
    /** Must show the effect summary and return true only after an explicit user action. */
    suspend fun confirm(prompt: AssistantToolConfirmationPrompt): Boolean
}

/**
 * Rechecks live session authorization and keeps it valid while the action runs.
 *
 * Implementations must consult current application state rather than merely echoing
 * the immutable policy snapshot. They must serialize permission/session revocation
 * with the supplied action, verify the current allowlist and selected-document scope,
 * invoke action at most once, and never invoke it after rejection.
 */
fun interface AssistantToolExecutionAuthorization {
    suspend fun executeIfAuthorized(
        policy: AssistantToolSessionPolicy,
        descriptor: AssistantToolDescriptor,
        referencedDocumentIds: Set<String>,
        action: suspend () -> AssistantToolResult
    ): AssistantToolExecutionAuthorizationResult
}

sealed interface AssistantToolExecutionAuthorizationResult {
    data class Executed(val result: AssistantToolResult) : AssistantToolExecutionAuthorizationResult
    data object Rejected : AssistantToolExecutionAuthorizationResult
}

enum class AssistantToolRejection {
    UNKNOWN_TOOL,
    NOT_ALLOWLISTED,
    PERMISSION_REQUIRED,
    SELECTED_DOCUMENT_REQUIRED,
    DOCUMENT_OUTSIDE_SELECTED_SCOPE,
    INVALID_ARGUMENTS,
    CALL_LIMIT_REACHED,
    DUPLICATE_EFFECT_CALL,
    CONFIRMATION_SUMMARY_REQUIRED,
    CONFIRMATION_UNAVAILABLE,
    EXECUTION_AUTHORIZATION_REVOKED,
    EXECUTION_AUTHORIZATION_UNAVAILABLE
}

sealed interface AssistantToolDispatchResult {
    data class Executed(val result: AssistantToolResult) : AssistantToolDispatchResult
    data class Rejected(val reason: AssistantToolRejection) : AssistantToolDispatchResult
    data object ConfirmationDeclined : AssistantToolDispatchResult
}

/**
 * Session-scoped allowlist and execution gate for model-proposed tools.
 *
 * A proposal never executes merely because it is syntactically valid. The registry
 * checks session allowlisting, app permissions, selected-document scope, tool-owned
 * argument validation, call limits and (for writes/external effects) explicit consent.
 */
class AssistantToolRegistry(
    tools: Collection<AssistantTool>,
    private val confirmationGateway: ToolConfirmationGateway,
    private val executionAuthorization: AssistantToolExecutionAuthorization,
    private val maxCallsPerSession: Int = DEFAULT_MAX_CALLS_PER_SESSION
) {
    private data class RegisteredTool(
        val tool: AssistantTool,
        val descriptor: AssistantToolDescriptor
    )

    private val toolsById: Map<String, RegisteredTool>
    private class SessionCalls {
        val attempts = AtomicInteger()
        val effectIds = ConcurrentHashMap.newKeySet<String>()
        val lease = AssistantToolSessionLease()
    }

    private val sessionCalls = ConcurrentHashMap<String, SessionCalls>()

    init {
        require(maxCallsPerSession in 1..MAX_ALLOWED_CALLS_PER_SESSION)
        require(tools.size <= MAX_REGISTERED_TOOLS)
        val indexed = LinkedHashMap<String, RegisteredTool>()
        tools.forEach { tool ->
            val descriptorSnapshot = tool.descriptor
            require(indexed.put(
                descriptorSnapshot.id,
                RegisteredTool(tool, descriptorSnapshot)
            ) == null) {
                "Identyfikator narzędzia musi być unikalny."
            }
        }
        toolsById = indexed.toMap()
    }

    suspend fun dispatch(
        proposal: LlmToolCallProposal,
        policy: AssistantToolSessionPolicy
    ): AssistantToolDispatchResult {
        currentCoroutineContext().ensureActive()
        val calls = sessionCalls.computeIfAbsent(policy.sessionId) { SessionCalls() }
        if (!calls.lease.isOpen()) {
            return AssistantToolDispatchResult.Rejected(
                AssistantToolRejection.EXECUTION_AUTHORIZATION_REVOKED
            )
        }
        if (calls.attempts.getAndUpdate { if (it < maxCallsPerSession) it + 1 else it } >= maxCallsPerSession) {
            return AssistantToolDispatchResult.Rejected(AssistantToolRejection.CALL_LIMIT_REACHED)
        }

        if (proposal.toolId !in policy.allowedToolIds) {
            return AssistantToolDispatchResult.Rejected(AssistantToolRejection.NOT_ALLOWLISTED)
        }
        val registration = toolsById[proposal.toolId]
            ?: return AssistantToolDispatchResult.Rejected(AssistantToolRejection.UNKNOWN_TOOL)
        val tool = registration.tool
        val descriptor = registration.descriptor

        if (descriptor.requiredPermission != null &&
            descriptor.requiredPermission !in policy.grantedPermissions
        ) {
            return AssistantToolDispatchResult.Rejected(AssistantToolRejection.PERMISSION_REQUIRED)
        }

        val validation = try {
            tool.validateArguments(proposal.argumentsJson)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return AssistantToolDispatchResult.Rejected(AssistantToolRejection.INVALID_ARGUMENTS)
        }
        if (validation !is AssistantToolArgumentValidation.Valid) {
            return AssistantToolDispatchResult.Rejected(AssistantToolRejection.INVALID_ARGUMENTS)
        }
        // Keep the scope validated before the potentially suspending consent prompt.
        val referencedDocumentIds = validation.referencedDocumentIds.toSet()
        if (descriptor.requiresSelectedDocument && referencedDocumentIds.isEmpty()) {
            return AssistantToolDispatchResult.Rejected(AssistantToolRejection.SELECTED_DOCUMENT_REQUIRED)
        }
        if (!policy.selectedDocumentIds.containsAll(referencedDocumentIds)) {
            return AssistantToolDispatchResult.Rejected(
                AssistantToolRejection.DOCUMENT_OUTSIDE_SELECTED_SCOPE
            )
        }
        if (!calls.lease.isOpen()) {
            return AssistantToolDispatchResult.Rejected(
                AssistantToolRejection.EXECUTION_AUTHORIZATION_REVOKED
            )
        }

        if (descriptor.risk.requiresConfirmation) {
            val summary = try {
                tool.confirmationSummary(proposal.argumentsJson)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && it.length <= MAX_CONFIRMATION_SUMMARY_LENGTH }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            } ?: return AssistantToolDispatchResult.Rejected(
                AssistantToolRejection.CONFIRMATION_SUMMARY_REQUIRED
            )
            val changesState = descriptor.risk == AssistantToolRisk.WRITE_LOCAL ||
                descriptor.risk == AssistantToolRisk.EXTERNAL_ACTION
            if (changesState && !calls.effectIds.add(proposal.callId)) {
                return AssistantToolDispatchResult.Rejected(AssistantToolRejection.DUPLICATE_EFFECT_CALL)
            }
            val approved = try {
                confirmationGateway.confirm(
                    AssistantToolConfirmationPrompt(
                        sessionId = policy.sessionId,
                        callId = proposal.callId,
                        toolId = descriptor.id,
                        risk = descriptor.risk,
                        effectSummary = summary
                    )
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return AssistantToolDispatchResult.Rejected(
                    AssistantToolRejection.CONFIRMATION_UNAVAILABLE
                )
            }
            currentCoroutineContext().ensureActive()
            if (!approved) return AssistantToolDispatchResult.ConfirmationDeclined
        }
        // Consent does not outlive the session that requested it.
        if (!calls.lease.isOpen()) {
            return AssistantToolDispatchResult.Rejected(
                AssistantToolRejection.EXECUTION_AUTHORIZATION_REVOKED
            )
        }

        // 0=pending, 1=the action was admitted, 2=authorization has returned.
        // CAS gives one linearization point for both duplicate and late callbacks.
        val actionState = AtomicInteger(0)
        // The authorization adapter controls permission checks, not the result
        // of a tool that actually ran. Record that result at the callback boundary.
        val actualResult = AtomicReference<AssistantToolResult?>(null)
        // A buggy authorization adapter can return while its callback is suspended.
        // Wait for that already-started action before reporting its outcome.
        val actionFinished = CompletableDeferred<Unit>()
        val authorizationResult = try {
            executionAuthorization.executeIfAuthorized(
                policy = policy,
                descriptor = descriptor,
                referencedDocumentIds = referencedDocumentIds
            ) {
                if (!calls.lease.beginExecution()) {
                    AssistantToolResult.Failure(AssistantToolFailureCode.PERMISSION_REVOKED)
                } else if (!actionState.compareAndSet(0, 1)) {
                    // Never execute the same callback twice or after authorization ended.
                    AssistantToolResult.Failure(
                        if (actionState.get() == 2) AssistantToolFailureCode.PERMISSION_REVOKED
                        else AssistantToolFailureCode.EXECUTION_FAILED
                    )
                } else {
                    // Once admitted, the effect has begun and the result must not
                    // be misleadingly changed to "rejected" by a later close.
                    try {
                        val result = try {
                            currentCoroutineContext().ensureActive()
                            tool.execute(proposal.argumentsJson)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            AssistantToolResult.Failure(AssistantToolFailureCode.EXECUTION_FAILED)
                        }
                        actualResult.set(result)
                        result
                    } finally {
                        // Also unblock a waiting dispatcher if execution was cancelled.
                        actionFinished.complete(Unit)
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A thrown adapter exception does not prove that the action was never
            // started: check the completed callback before reporting rejection.
            null
        } finally {
            // A callback saved by the authorization adapter expires on return,
            // including rejection, exception and cancellation paths.
            actionState.compareAndSet(0, 2)
        }

        currentCoroutineContext().ensureActive()
        if (actionState.get() == 1) {
            // The adapter may have exited before the action finished. Awaiting is
            // cancellable and never authorizes a callback that was not started.
            actionFinished.await()
            actualResult.get()?.let { return AssistantToolDispatchResult.Executed(it) }
        }
        if (actionState.get() != 1 && !calls.lease.isOpen()) {
            return AssistantToolDispatchResult.Rejected(
                AssistantToolRejection.EXECUTION_AUTHORIZATION_REVOKED
            )
        }
        return when (authorizationResult) {
            is AssistantToolExecutionAuthorizationResult.Executed, null ->
                AssistantToolDispatchResult.Rejected(
                    AssistantToolRejection.EXECUTION_AUTHORIZATION_UNAVAILABLE
                )
            AssistantToolExecutionAuthorizationResult.Rejected ->
                AssistantToolDispatchResult.Rejected(
                    AssistantToolRejection.EXECUTION_AUTHORIZATION_REVOKED
                )
        }
    }

    /** Close pending work before allowing reuse of the same session ID. */
    fun clearSession(sessionId: String) {
        require(sessionId.matches(SESSION_ID_PATTERN))
        sessionCalls.computeIfPresent(sessionId) { _, calls ->
            calls.lease.revoke()
            null
        }
    }

    companion object {
        const val DEFAULT_MAX_CALLS_PER_SESSION = 8
        const val MAX_ALLOWED_CALLS_PER_SESSION = 64
        const val MAX_REGISTERED_TOOLS = 64
        const val MAX_CONFIRMATION_SUMMARY_LENGTH = 512
        private val SESSION_ID_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
    }
}
