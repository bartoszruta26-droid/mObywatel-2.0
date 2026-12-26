// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class PreviewMotionEnvironmentInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private class ControlledOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private fun showControlledOwner(
        initialState: Lifecycle.State,
        owner: AtomicReference<ControlledOwner?>,
        observed: AtomicReference<PreviewMotionEnvironment?>
    ) {
        composeRule.setContent {
            val controlled = remember {
                ControlledOwner().apply { registry.currentState = initialState }
            }
            CompositionLocalProvider(LocalLifecycleOwner provides controlled) {
                val environment = rememberPreviewMotionEnvironment()
                SideEffect {
                    owner.set(controlled)
                    observed.set(environment)
                }
            }
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            owner.get() != null && observed.get() != null
        }
    }

    @Test fun inactiveLifecycleNeverAllowsRequestedMotion() {
        val owner = AtomicReference<ControlledOwner?>()
        val observed = AtomicReference<PreviewMotionEnvironment?>()
        showControlledOwner(Lifecycle.State.STARTED, owner, observed)
        assertFalse(requireNotNull(observed.get()).resumed)
        assertFalse(requireNotNull(observed.get()).isActive(true))
    }

    @Test fun repeatedLifecycleTransitionsSuspendAndRestoreEnvironment() {
        val owner = AtomicReference<ControlledOwner?>()
        val observed = AtomicReference<PreviewMotionEnvironment?>()
        showControlledOwner(Lifecycle.State.RESUMED, owner, observed)
        repeat(3) {
            composeRule.runOnIdle {
                requireNotNull(owner.get()).registry.currentState = Lifecycle.State.STARTED
            }
            composeRule.waitUntil(timeoutMillis = 5_000) { observed.get()?.resumed == false }
            assertFalse(requireNotNull(observed.get()).isActive(true))
            composeRule.runOnIdle {
                requireNotNull(owner.get()).registry.currentState = Lifecycle.State.RESUMED
            }
            composeRule.waitUntil(timeoutMillis = 5_000) { observed.get()?.isActive(true) == true }
            assertFalse(requireNotNull(observed.get()).isActive(false))
        }
    }

    @Test fun hostActivityCanReturnFromBackgroundWithResumedEnvironment() {
        val observed = AtomicReference<PreviewMotionEnvironment?>()
        val resumes = java.util.concurrent.atomic.AtomicInteger()
        composeRule.setContent {
            val environment = rememberPreviewMotionEnvironment()
            androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
                resumes.incrementAndGet()
                onPauseOrDispose { }
            }
            SideEffect { observed.set(environment) }
        }
        composeRule.waitUntil(timeoutMillis = 10_000) { observed.get()?.isActive(true) == true && resumes.get() > 0 }
        val before = resumes.get()
        val scenario = composeRule.activityRule.scenario
        try {
            scenario.moveToState(Lifecycle.State.CREATED)
            org.junit.Assert.assertEquals(Lifecycle.State.CREATED, scenario.state)
            org.junit.Assert.assertEquals(before, resumes.get())
        } finally {
            scenario.moveToState(Lifecycle.State.RESUMED)
        }
        composeRule.waitUntil(timeoutMillis = 10_000) { resumes.get() > before && observed.get()?.isActive(true) == true }
        org.junit.Assert.assertEquals(Lifecycle.State.RESUMED, scenario.state)
    }
}
