// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.domain

/** Per-session execution authority: an old dispatcher never borrows a new session's rights. */
internal class AssistantToolSessionLease {
    private val gate = Any()
    private var revoked = false

    fun isOpen(): Boolean = synchronized(gate) { !revoked }

    /** Linearization point: an action admitted here is considered started. */
    fun beginExecution(): Boolean = synchronized(gate) { !revoked }

    fun revoke() = synchronized(gate) { revoked = true }
}
