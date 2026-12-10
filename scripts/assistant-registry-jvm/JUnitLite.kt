// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
// Deliberately minimal compatibility shim for the isolated smoke runner.
// This is NOT a full JUnit implementation and must not enter app tests.
package org.junit

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Test(val timeout: Long = 0)

object Assert {
    @JvmStatic fun assertEquals(expected: Any?, actual: Any?) {
        if (expected != actual) throw AssertionError("Expected <$expected>, actual <$actual>")
    }
    @JvmStatic fun assertTrue(value: Boolean) {
        if (!value) throw AssertionError("Expected true")
    }
    @JvmStatic fun assertFalse(value: Boolean) {
        if (value) throw AssertionError("Expected false")
    }
    @JvmStatic fun <T : Throwable> assertThrows(expected: Class<T>, runnable: () -> Unit): T {
        try {
            runnable()
        } catch (thrown: Throwable) {
            if (expected.isInstance(thrown)) return expected.cast(thrown)
            throw AssertionError("Expected ${expected.name}, got ${thrown.javaClass.name}", thrown)
        }
        throw AssertionError("Expected ${expected.name}, no exception thrown")
    }
}
