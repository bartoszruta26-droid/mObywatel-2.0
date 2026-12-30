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

    fun markup(text: String, suggestion: String? = null, gap: Int = 60): String {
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
                val sentences = java.text.BreakIterator.getSentenceInstance(java.util.Locale.forLanguageTag("pl-PL"))
                sentences.setText(line)
                var previousTag = ""
                var start = sentences.first()
                var end = sentences.next()
                while (end != java.text.BreakIterator.DONE) {
                    val phrase = line.substring(start,end).trim()
                    val nextStart = end
                    val following = sentences.next()
                    val last = following == java.text.BreakIterator.DONE
                    end = following
                    if (!last && phrase.substringAfterLast(' ').lowercase() in
                        setOf("dr.","prof.","mgr.","np.","ul.","św.","inż.","im.","godz.")) continue
                    val punctuation = phrase.trimEnd('”','»','"').lastOrNull()
                    val numbers = phrase.count { it.isDigit() } > phrase.length/6
                    val rate = when {
                        heading -> 90
                        numbers -> 91
                        style=="SLOW" -> 96
                        punctuation=='…' -> 92
                        dialog && style=="DIALOG" -> 103
                        else -> 100
                    }
                    val pitch = when (punctuation) {
                        '?' -> "1.2"
                        '!' -> "0.7"
                        '…' -> "-0.8"
                        else -> if (heading) "0.5" else "0"
                    }
                    val db = if (heading || punctuation=='!') 2 else 0
                    if (!first && start==0) {
                        val ms = if (heading) 400 else gap
                        append("<break time=\"").append(ms).append("ms\"/>")
                    }
                    first=false
                    val tag = """<prosody rate="$rate%" pitch="${pitch}st" volume="${db}dB">"""
                    if (tag == previousTag) append(' ') else {
                        if (previousTag.isNotEmpty()) append("</prosody>")
                        append(tag)
                    }
                    append(escape(phrase))
                    previousTag = tag
                    if (last) append("</prosody>")
                    start = nextStart
                }
            }
            append("</speak>")
        }
    }

    internal fun plainText(text: String): String {
        if (!text.contains('<')) return text
        if (!Regex("""(?i)</?(speak|break|prosody|emphasis|say-as|sub|voice|phoneme|s|p)\b""").containsMatchIn(text)) return text
        val doc=org.jsoup.Jsoup.parse(text,"",org.jsoup.parser.Parser.xmlParser())
        doc.select("break").forEach { it.before(org.jsoup.nodes.TextNode(" ")) }
        doc.select("s,p").forEach { it.after(org.jsoup.nodes.TextNode("\n")) }
        return doc.wholeText().trim()
    }

    suspend fun prepare(c: Context?, text: String, mode: String, gap: Int = 60): String = withContext(Dispatchers.Default) {
        if (text.isBlank()) return@withContext text
        if (mode=="OFF") return@withContext plainText(text)
        if (text.trimStart().startsWith("<speak")) {
            if (Regex("""<[^>]{513}""").containsMatchIn(text)) return@withContext plainText(text)
            return@withContext text
        }
        val choice = if (mode=="AUTO" && c!=null) try {
            withTimeoutOrNull(6000L) {
                val model = activeQwen(c)?.takeIf { it.isBielik } ?: return@withTimeoutOrNull null
                val prompt = "Dobierz sposób czytania. Odpowiedz wyłącznie jednym słowem: NORMAL dla narracji, SLOW dla liczb lub terminologii, DIALOG dla rozmowy. Fragment: " + text.take(600)
                DownloadedQwen(c,model,extractOnly=true).reply(prompt,emptyList(),{}, {})
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { null } catch (_: LinkageError) { null } else null
        markup(text,choice,gap)
    }
}
