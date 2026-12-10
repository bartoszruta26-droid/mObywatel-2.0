// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
// Bounded reflection runner for the production domain classes + existing tests.
import java.lang.reflect.InvocationTargetException
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Test
import pl.gov.obywatel.android.ai.assistant.domain.AssistantToolRegistryTest
import pl.gov.obywatel.android.ai.assistant.domain.AssistantToolSessionLeaseTest
import pl.gov.obywatel.android.ai.assistant.domain.AssistantToolSessionRevocationTest
import pl.gov.obywatel.android.ai.assistant.domain.AssistantToolAuthorizationBoundaryTest
import pl.gov.obywatel.android.ai.assistant.domain.AssistantToolAsyncAuthorizationTest

fun main() {
    val suites = listOf(
        AssistantToolRegistryTest::class.java,
        AssistantToolSessionLeaseTest::class.java,
        AssistantToolSessionRevocationTest::class.java,
        AssistantToolAuthorizationBoundaryTest::class.java,
        AssistantToolAsyncAuthorizationTest::class.java
    )
    var passed = 0
    var failed = 0
    for (klass in suites) {
        val tests = klass.declaredMethods
            .filter { it.isAnnotationPresent(Test::class.java) }
            .sortedBy { it.name }
        for (method in tests) {
            val timeout = method.getAnnotation(Test::class.java).timeout.takeIf { it > 0 } ?: 15_000L
            val executor = Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "assistant-registry-smoke").apply { isDaemon = true }
            }
            try {
                val future = executor.submit {
                    method.invoke(klass.getDeclaredConstructor().newInstance())
                }
                future.get(timeout, TimeUnit.MILLISECONDS)
                println("PASS ${klass.simpleName}.${method.name}")
                passed++
            } catch (error: Throwable) {
                val inner = if (error is ExecutionException) error.cause ?: error else error
                val cause = if (inner is InvocationTargetException) inner.targetException else inner
                System.err.println("FAIL ${klass.simpleName}.${method.name}: $cause")
                failed++
            } finally {
                executor.shutdownNow()
            }
        }
    }
    println("RESULT PASSED $passed FAILED $failed TOTAL ${passed + failed}")
    if (failed > 0) error("Assistant registry JVM smoke tests failed")
}
