// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.concurrent.atomic.AtomicBoolean

/** Nonblocking and non-reentrant gate for synchronous outbox operations in one process.
 * Null means the action never ran. Release is guaranteed even when an action throws.
 */
internal class MailOutboxExclusiveGate {
    private val active = AtomicBoolean(false)

    fun <T : Any> tryRun(action: () -> T): T? {
        if (!active.compareAndSet(false, true)) return null
        try {
            return action()
        } finally {
            active.set(false)
        }
    }
}

internal val mailOutboxProcessGate = MailOutboxExclusiveGate()
