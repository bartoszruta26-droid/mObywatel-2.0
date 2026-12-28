// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import org.json.JSONObject

internal data class DashboardLayout(val order: String, val stacks: String) {
    fun encode(): String = JSONObject().put("version", 1)
        .put("document_order", order).put("document_stacks", stacks).toString()

    fun restore(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        check(prefs.edit().putString("document_order", order)
            .putString("document_stacks", stacks).commit()) { "Nie zapisano układu kart." }
        check(read(context) == this) { "Nie potwierdzono układu kart." }
    }

    companion object {
        const val FIELD = "dashboardLayoutArchive"
        const val PREFS = "dashboard_document_preferences"

        fun read(context: Context): DashboardLayout {
            val values = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
            return DashboardLayout(values["document_order"] as? String ?: "",
                values["document_stacks"] as? String ?: "")
        }

        fun fromArchive(fields: Map<String, String>, known: Set<String>): DashboardLayout? {
            val raw = fields[FIELD] ?: return null
            require(raw.length <= 524288)
            val data = JSONObject(raw)
            require(data.get("version") == 1)
            val order = data.get("document_order") as String
            val stacks = data.get("document_stacks") as String
            val ids = known + "vat_group"
            val restored = order.split('|').filter { it in ids }.distinct().joinToString("|")
            val groups = DocumentTileStackState.decode(stacks, ids)
            return DashboardLayout(restored, DocumentTileStackState.encode(groups))
        }
    }
}
