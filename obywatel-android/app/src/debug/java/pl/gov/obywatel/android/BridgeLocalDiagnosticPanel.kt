// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.content.Context
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Debug-source-only view for an exclusively owned synthetic local session model.
 * No activity, exported entry point, network, identifiers, document data or consent button.
 * The clock is provided by the trusted local diagnostic harness.
 */
internal class BridgeLocalDiagnosticPanel(
    context: Context,
    private val model: BridgeLocalSessionModel,
    private val clock: () -> Long
) : LinearLayout(context) {
    private var ready = false
    private var terminal = false
    internal val summary = TextView(context)
    internal val refreshButton = Button(context).apply { text = "Odśwież stan lokalny" }
    internal val stopButton = Button(context).apply { text = "Zamknij model lokalny" }

    init {
        orientation = VERTICAL
        addView(TextView(context).apply {
            text = "Diagnostyka testowa AutoPilot — brak połączenia z urządzeniem"
        })
        addView(summary)
        addView(refreshButton)
        addView(stopButton)
        refreshButton.setOnClickListener { refreshStatus() }
        stopButton.setOnClickListener { stopLocalModel() }
        ready = true
        refreshStatus()
    }

    private fun refreshStatus() {
        if (terminal) return
        val status = try { model.status(clock()) } catch (_: Exception) {
            model.close()
            BridgeLocalStatus.closed()
        }
        showStatus(status)
    }

    private fun showStatus(status: BridgeLocalStatus) {
        val phase = if (status.phase == BridgeLocalPhase.OPEN) "otwarty" else "zamknięty"
        summary.text = "Model: $phase\nTransport: brak\n" +
            "Aktywne potwierdzenia: ${status.activeConfirmations}\n" +
            "Zajęte miejsca rejestru: ${status.occupiedSlots}\n" +
            "Nieaktywne miejsca: ${status.inactiveSlots}"
        terminal = status.phase == BridgeLocalPhase.CLOSED
        stopButton.isEnabled = !terminal
        refreshButton.isEnabled = !terminal
    }

    private fun stopLocalModel() {
        model.close()
        showStatus(BridgeLocalStatus.closed())
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        // Debug model is exclusively owned by this panel. Visibility loss is terminal.
        if (ready && !isVisible) stopLocalModel()
    }

    override fun onDetachedFromWindow() {
        if (ready) stopLocalModel()
        super.onDetachedFromWindow()
    }
}
