// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.util.AtomicFile
import java.io.File
import org.json.JSONObject

internal fun readVisibleDocuments(file: File, ids: Set<String>): Map<String, String> {
    val root = JSONObject(AtomicFile(file).openRead().bufferedReader(Charsets.UTF_8).use { it.readText() })
    require(root.getInt("version") == 1)
    val visible = root.getJSONObject("visibleDocuments")
    return ids.associateWith { id ->
        if (!visible.has(id)) "hidden" else visible.getString(id).also {
            require(it == "dashboard" || it == "other")
        }
    }
}

internal fun writeVisibleDocuments(file: File, ids: Set<String>, placements: Map<String, String>) {
    val visible = JSONObject()
    ids.forEach { id ->
        when (val value = placements[id] ?: "hidden") {
            "dashboard", "other" -> visible.put(id, value)
            "hidden" -> Unit
            else -> error("Nieprawidłowe miejsce wyświetlania dokumentu: $id")
        }
    }
    val bytes = JSONObject().put("version", 1).put("visibleDocuments", visible)
        .toString(2).toByteArray(Charsets.UTF_8)
    val target = AtomicFile(file)
    val stream = target.startWrite()
    try {
        stream.write(bytes)
        target.finishWrite(stream)
    } catch (failure: Throwable) {
        target.failWrite(stream)
        throw failure
    }
    check(target.readFully().contentEquals(bytes)) { "Nie udało się potwierdzić zapisu widoczności." }
}
