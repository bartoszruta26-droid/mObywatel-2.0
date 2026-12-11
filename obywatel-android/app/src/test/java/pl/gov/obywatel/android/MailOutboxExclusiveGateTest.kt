// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Test

class MailOutboxExclusiveGateTest {
    @Test fun activeSubmissionExcludesRecoveryAndAnotherSubmission() {
        val gate = MailOutboxExclusiveGate()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val result = AtomicReference<String?>()
        val failure = AtomicReference<Throwable?>()
        val worker = Thread {
            try {
                result.set(gate.tryRun {
                    entered.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                    "submitted"
                })
            } catch (error: Throwable) { failure.set(error) }
        }
        worker.start()
        try {
            check(entered.await(5, TimeUnit.SECONDS))
            check(gate.tryRun<String> { error("Recovery entered while sender active") } == null)
            check(gate.tryRun<String> { error("Second sender entered") } == null)
        } finally {
            release.countDown()
            worker.join(5000)
        }
        check(!worker.isAlive && failure.get() == null)
        check(result.get() == "submitted")
        check(gate.tryRun { "recovered" } == "recovered")
    }

    @Test fun failuresAndNestedAttemptsCannotLeaveOrBypassTheGate() {
        val gate = MailOutboxExclusiveGate()
        check(gate.tryRun {
            check(gate.tryRun { "nested" } == null)
            "outer"
        } == "outer")
        val cancellation = java.util.concurrent.CancellationException("cancelled")
        check(runCatching { gate.tryRun<String> { throw cancellation } }.exceptionOrNull() === cancellation)
        check(gate.tryRun { "next" } == "next")
    }
}
