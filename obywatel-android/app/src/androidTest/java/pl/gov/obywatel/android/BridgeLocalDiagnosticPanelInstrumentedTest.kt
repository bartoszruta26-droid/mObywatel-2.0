// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BridgeLocalDiagnosticPanelInstrumentedTest {
    @Test fun panelShowsOnlyAggregateLocalStatusAndStopRevokesModel() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val model = BridgeLocalSessionModel()
            val caller = BridgeCaller("synthetic-principal", "synthetic-session")
            assertTrue(model.confirmLocally(caller, setOf("health"), 1000, 2000))
            val panel = BridgeLocalDiagnosticPanel(instrumentation.targetContext, model) { 1100L }
            val text = panel.summary.text.toString()
            assertTrue(text.contains("Transport: brak"))
            assertTrue(text.contains("Aktywne potwierdzenia: 1"))
            assertFalse(text.contains(caller.principalId))
            assertFalse(text.contains(caller.sessionId))
            assertTrue(panel.stopButton.isEnabled)
            panel.stopButton.performClick()
            assertEquals(BridgeLocalPhase.CLOSED, model.status(1100).phase)
            assertFalse(panel.stopButton.isEnabled)
            assertTrue(panel.summary.text.toString().contains("Aktywne potwierdzenia: 0"))
            assertFalse(model.confirmLocally(caller, setOf("health"), 1100, 2000))
        }
    }

    @Test fun refreshCountsExpiredConsentAsInactive() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val model = BridgeLocalSessionModel()
            assertTrue(model.confirmLocally(BridgeCaller("fixture", "session"), setOf("health"), 1000, 2000))
            var now = 1100L
            val panel = BridgeLocalDiagnosticPanel(instrumentation.targetContext, model) { now }
            now = 2000L
            panel.refreshButton.performClick()
            val text = panel.summary.text.toString()
            assertTrue(text.contains("Aktywne potwierdzenia: 0"))
            assertTrue(text.contains("Nieaktywne miejsca: 1"))
            assertTrue(text.contains("Zajęte miejsca rejestru: 1"))
            panel.stopButton.performClick()
        }
    }

    @Test fun unavailableClockFailsClosedWithoutConnectionClaim() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val model = BridgeLocalSessionModel()
            val panel = BridgeLocalDiagnosticPanel(instrumentation.targetContext, model) { error("fixture") }
            assertEquals(BridgeLocalPhase.CLOSED, model.status(1000).phase)
            assertFalse(panel.stopButton.isEnabled)
            assertTrue(panel.summary.text.toString().contains("Transport: brak"))
        }
    }
    @Test fun visibilityLossClosesModelAndReappearanceCannotReopenIt() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val model = BridgeLocalSessionModel()
            val caller = BridgeCaller("fixture", "session")
            assertTrue(model.confirmLocally(caller, setOf("health"), 1000, 2000))
            val panel = BridgeLocalDiagnosticPanel(instrumentation.targetContext, model) { 1100L }
            // Direct lifecycle callback exercise; actual window attachment is a separate test.
            panel.onVisibilityAggregated(false)
            assertEquals(BridgeLocalPhase.CLOSED, model.status(1100).phase)
            panel.onVisibilityAggregated(true)
            assertFalse(panel.stopButton.isEnabled)
            assertFalse(panel.refreshButton.isEnabled)
            assertFalse(model.confirmLocally(caller, setOf("health"), 1100, 2000))
        }
    }

    @Test fun stoppedPanelNeverReadsClockAgainEvenWithProgrammaticClicks() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val model = BridgeLocalSessionModel()
            var reads = 0
            val panel = BridgeLocalDiagnosticPanel(instrumentation.targetContext, model) {
                reads++
                1100L
            }
            assertEquals(1, reads)
            panel.stopButton.performClick()
            assertFalse(panel.refreshButton.isEnabled)
            assertFalse(panel.stopButton.isEnabled)
            panel.refreshButton.performClick()
            panel.stopButton.performClick()
            panel.onVisibilityAggregated(false)
            assertEquals(1, reads)
            assertEquals(BridgeLocalPhase.CLOSED, model.status(1100).phase)
        }
    }

    @Test fun externalModelClosureIsObservedAndRefreshBecomesTerminal() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val model = BridgeLocalSessionModel()
            var reads = 0
            val panel = BridgeLocalDiagnosticPanel(instrumentation.targetContext, model) {
                reads++
                1100L
            }
            model.close()
            panel.refreshButton.performClick()
            assertEquals(2, reads)
            assertFalse(panel.refreshButton.isEnabled)
            assertFalse(panel.stopButton.isEnabled)
            panel.refreshButton.performClick()
            assertEquals(2, reads)
        }
    }
}
