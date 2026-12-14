// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.json.JSONArray
import org.json.JSONObject

/** User-mediated, read-only snapshot. No raw event, identifier, timestamp, URL or secret. */
internal object MobywatelCommunicationSnapshot {
    const val KIND = "mobywatel.communication.snapshot"
    private val components = listOf(DiagnosticComponent.MAIL, DiagnosticComponent.NEXTCLOUD,
        DiagnosticComponent.CARDDAV, DiagnosticComponent.TOR, DiagnosticComponent.AI,
        DiagnosticComponent.MOODLE, DiagnosticComponent.JOOMLA, DiagnosticComponent.CHATGPT)

    fun encode(state: DiagnosticState): String {
        val groups = JSONArray()
        for (component in components) {
            val events = state.events.filter { it.component == component }.takeLast(1000)
            val errors = events.filter { it.outcome == DiagnosticOutcome.ERROR }
            groups.put(JSONObject().put("component", component.name)
                .put("eventCount", events.size)
                .put("errorCount", errors.size)
                .put("lastError", errors.lastOrNull()?.error?.name ?: JSONObject.NULL))
        }
        return JSONObject().put("schemaVersion", 1)
            .put("kind", KIND).put("source", "ANDROID_LOCAL_UNVERIFIED")
            .put("level", state.level.name)
            .put("components", groups).toString()
    }
}
