// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import kotlinx.coroutines.*
import pl.gov.obywatel.android.ai.assistant.data.*

internal object ReaderSsml {
    val modes = linkedMapOf("AUTO" to "Bielik lub reguły", "LOCAL" to "Tylko reguły", "OFF" to "Wyłączone")
    private val allowed = setOf("NORMAL","SLOW","DIALOG")
    private fun escape(s: String) = s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")

    fun markup(text: String, suggestion: String? = null): String {
        if (text.isBlank() || text.trimStart().startsWith("<speak")) return text
        val style = suggestion?.trim()?.uppercase()?.takeIf { it in allowed }
        return buildString {
            append("<speak>")
            var first = true
            for (row in text.lineSequence()) {
                val line = row.trim()
                if (line.isEmpty()) continue
                val heading = line.startsWith("#") || line.startsWith("Rozdział ",true) ||
                    line.startsWith("Część ",true) || (line.length < 90 && line.endsWith(':'))
                val dialog = line.startsWith("—") || line.startsWith("– ")
                val rate = when {
                    heading -> 94
                    style=="SLOW" || (style==null && line.count { it.isDigit() } > line.length/6) -> 96
                    dialog && style=="DIALOG" -> 102
                    else -> 100
                }
                if (!first) {
                    val ms = if (heading) 400 else if (dialog || style=="DIALOG") 120 else if (style=="SLOW") 330 else 200
                    append("<break time=\"").append(ms).append("ms\"/>")
                }
                first=false
                append("<prosody rate=\"").append(rate).append("%\">")
                append(escape(line))
                append("</prosody>")
            }
            append("</speak>")
        }
    }

    suspend fun prepare(c: Context?, text: String, mode: String): String = withContext(Dispatchers.Default) {
        if (mode=="OFF" || text.isBlank() || text.trimStart().startsWith("<speak")) return@withContext text
        val choice = if (mode=="AUTO" && c!=null) try {
            withTimeoutOrNull(6000L) {
                val model = activeQwen(c)?.takeIf { it.isBielik } ?: return@withTimeoutOrNull null
                val prompt = "Dobierz sposób czytania. Odpowiedz wyłącznie jednym słowem: NORMAL dla narracji, SLOW dla liczb lub terminologii, DIALOG dla rozmowy. Fragment: " + text.take(600)
                DownloadedQwen(c,model,extractOnly=true).reply(prompt,emptyList(),{}, {})
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { null } catch (_: LinkageError) { null } else null
        markup(text,choice)
    }
}
