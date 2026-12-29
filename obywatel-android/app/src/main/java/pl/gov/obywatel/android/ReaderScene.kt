// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser

/** Only roles explicitly enabled in the reader may select a stored recording. */
internal object ReaderScene {
    private val controls = Regex("""[\uE000-\uF8FF]""")
    private val header = Regex("""^\uE010(-?\d+):(\d+):(-?\d+):(-?\d+):(pl|en|ru)?\uE011""")
    private val label = Regex("""^([\p{L}][\p{L} .'-]{0,39}):\s*(.+)$""")
    private val subdued = Regex("""(?iu)\b(przykro mi|niestety|smutno|boję się|tęsknię|żałuję|spokojnie|szeptem|ciszej|bez pośpiechu|whispered|sadly|unfortunately|quietly|к сожалению|тихо|шёпотом)\b""")
    private val lively = Regex("""(?iu)\b(brawo|wspaniale|fantastycznie|cieszę się|hurra|udało się|świetnie|uwaga|ratunku|szybko|excellent|wonderful|hooray|fantastic|поздравляю|отлично|ура)\b""")
    private val negated = Regex("""(?iu)\b(nie|wcale nie)\s+(cieszę się|udało się|jest świetnie)\b""")

    fun emotion(text: String): Float = when {
        negated.containsMatchIn(text) -> -.08f
        subdued.containsMatchIn(text) -> -.14f
        lively.containsMatchIn(text) -> .14f
        else -> 0f
    }

    fun language(text: String, fallback: String) = header.find(text)?.groupValues?.get(5)?.ifBlank { fallback } ?: fallback
    fun strip(text: String) = header.replaceFirst(text, "")
    fun style(base: ReaderStyle, text: String): ReaderStyle {
        val fields = header.find(text)?.groupValues ?: return base
        val slot = fields[1].toInt()
        return base.copy(
            slot = slot.takeIf { it in base.cast.values } ?: base.slot,
            rate = (base.rate * fields[2].toInt().coerceIn(50,200) / 100f).coerceIn(.5f, 2f),
            pitch = (base.pitch + fields[3].toInt() / 10f).coerceIn(-8f,8f),
            gain = (base.gain + fields[4].toInt()).coerceIn(-18,6))
    }

    private data class Cue(val slot: Int = -1, val rate: Int = 100, val pitch: Int = 0,
        val gain: Int = 0, val stress: Boolean = false, val lang: String = "") {
        fun prefix() = if (this == Cue()) "" else "\uE010$slot:$rate:$pitch:$gain:$lang\uE011"
    }

    fun plan(raw: String, language: String, limit: Int, base: ReaderStyle, normalize: Boolean,
        dictionary: String, multilingual: Boolean = false): List<String> {
        val output = mutableListOf<String>()
        val dict = Pronunciation.parse(dictionary)
        val roles = base.cast.mapKeys { it.key.lowercase() }
        var turn = 0
        val attributed = Regex("""(?iu)^(?:[—–-]\s*|[„«“"])(.+?)\s*[”»"]?\s*[—–-]\s*((?:powiedział[ao]?|odparł[ao]?|spytał[ao]?|zapytał[ao]?|szepn[ąę]ł[ao]?|dodał[ao]?|krzykn[ąę]ł[ao]?|odpowiedział[ao]?|said|asked|сказал[а]?|спросил[а]?)\s+([\p{L} .'-]+?)[.!?]?)$""")
        fun emit(input: String, cue: Cue) {
            for (row in input.lineSequence()) {
                var value = controls.replace(row.trim(), "")
                if (value.isBlank()) continue
                var selected = cue
                var attribution = ""
                val lang = cue.lang.ifBlank { language }
                if (cue.slot == -1 && roles.isNotEmpty()) {
                    val tail = attributed.matchEntire(value)
                    val attributedSlot = tail?.let { roles[it.groupValues[3].trim().lowercase()] }
                    val named = label.matchEntire(value)
                    val role = named?.let { roles[it.groupValues[1].trim().lowercase()] }
                    if (attributedSlot != null && tail != null) {
                        selected = cue.copy(slot = attributedSlot)
                        value = tail.groupValues[1].trimEnd('”','»','"')
                        attribution = tail.groupValues[2]
                    } else if (role != null) {
                        selected = cue.copy(slot = role)
                        value = requireNotNull(named).groupValues[2]
                    } else if (value.startsWith("—") || value.startsWith("– ") || value.startsWith("- ")) {
                        selected = cue.copy(slot = roles.values.elementAt(turn++ % roles.size))
                        value = value.drop(1).trim()
                    }
                }
                fun append(line: String, delivery: Cue) {
                    val spoken = if (normalize && lang == "pl")
                        ReaderScript.polish(dict.apply(line), base.medicine) else line
                    if (ReaderScript.plain(spoken).isBlank()) return
                    for (chunk in TtsReadingPlanner.group(ReaderScript.chunks(controls.replace(spoken, ""), limit), base, limit)) {
                        output.add(delivery.prefix() + (if (delivery.stress) "\uE002" else "") + chunk)
                    }
                }
                append(value, selected)
                if (attribution.isNotEmpty()) append(attribution, cue)
            }
        }
        fun visit(node: Node, cue: Cue, depth: Int) {
            require(depth <= 32) { "Zbyt głębokie zagnieżdżenie SSML" }
            if (node is TextNode) { emit(node.wholeText, cue); return }
            if (node !is Element) return
            val requested = node.attr("xml:lang").substringBefore('-').lowercase()
            val inherited = if (multilingual && requested in setOf("pl","en","ru")) cue.copy(lang = requested) else cue
            var next = inherited
            when (node.normalName()) {
                "voice" -> next = inherited.copy(slot = roles[node.attr("name").trim().lowercase()] ?: -1)
                "sub" -> { emit(node.attr("alias").ifBlank { node.text() }, inherited); return }
                "say-as" -> {
                    val text = node.text()
                    emit(when (node.attr("interpret-as")) {
                        "characters", "spell-out", "digits" -> text.toList().joinToString(" ")
                        "date" -> if (node.attr("format") == "ymd" && text.matches(Regex("[0-9]{8}")))
                            text.take(4)+"-"+text.substring(4,6)+"-"+text.takeLast(2) else text
                        "telephone" -> text.filter { it.isDigit() || it == '+' }.map {
                            if (it == '+') "plus" else it.toString()
                        }.joinToString(" ")
                        else -> text
                    }, inherited)
                    return
                }
                "break" -> {
                    val time = node.attr("time")
                    val delay = when {
                        time.endsWith("ms") -> time.dropLast(2).toIntOrNull()
                        time.endsWith("s") -> time.dropLast(1).toDoubleOrNull()?.times(1000)?.toInt()
                        else -> mapOf("none" to 0,"x-weak" to 80,"weak" to 180,"strong" to 600,"x-strong" to 900)[node.attr("strength")]
                    } ?: 350
                    if (output.isNotEmpty()) output[output.lastIndex] += "\uE000" + (0xE100 + delay.coerceIn(0,5000)).toChar() + "\uE001"
                    return
                }
                "emphasis" -> next = when (node.attr("level")) {
                    "none" -> inherited.copy(stress = false)
                    "reduced" -> inherited.copy(gain = -3, stress = false)
                    else -> cue.copy(stress = true)
                }
                "prosody" -> {
                    val rate = node.attr("rate")
                    val pitch = node.attr("pitch")
                    val gain = node.attr("volume")
                    val percent = rate.removeSuffix("%").toIntOrNull() ?: when (rate) {
                        "slow" -> 80; "fast" -> 125; "x-slow" -> 60; "x-fast" -> 160; else -> 100
                    }
                    val semitones = (if (pitch.endsWith("%")) pitch.dropLast(1).toFloatOrNull()?.let {
                        (12.0*kotlin.math.log2((1.0+it/100.0).coerceIn(.5,2.0))).toFloat()
                    } else pitch.removeSuffix("st").toFloatOrNull()) ?: when (pitch) {
                        "low" -> -2f; "high" -> 2f; else -> 0f
                    }
                    val db = gain.removeSuffix("dB").toFloatOrNull()?.toInt() ?: when (gain) {
                        "soft" -> -5; "loud" -> 3; else -> 0
                    }
                    next = inherited.copy(rate = (cue.rate * percent.coerceIn(50,200) / 100).coerceIn(50,200),
                        pitch = (cue.pitch + (semitones.coerceIn(-8f,8f)*10).toInt()).coerceIn(-80,80),
                        gain = (cue.gain + db.coerceIn(-18,6)).coerceIn(-18,6))
                }
                "mark", "metadata", "lexicon", "script", "style" -> return
            }
            val initialSize = output.size
            val inline = StringBuilder()
            fun flush() {
                if (inline.isNotEmpty()) emit(inline.toString(), next)
                inline.setLength(0)
            }
            for (child in node.childNodes()) {
                if (child is TextNode) inline.append(child.wholeText)
                else {
                    flush()
                    visit(child, next, depth+1)
                }
            }
            flush()
            if (output.size>initialSize && node.normalName() in setOf("p","s") &&
                ReaderScript.pauseMs(output.last())==0) {
                val delay = if (node.normalName()=="p") 350 else 150
                output[output.lastIndex] += "\uE000" + (0xE100+delay).toChar() + "\uE001"
            }
        }
        if (raw.trimStart().startsWith("<speak")) {
            val root = Jsoup.parse(raw, "", Parser.xmlParser()).selectFirst("speak")
            requireNotNull(root) { "Nieprawidłowy SSML" }
            // Keep substitutions inside the sentence to preserve coarticulation.
            root.select("sub[alias]").forEach { sub -> sub.replaceWith(TextNode(sub.attr("alias").ifBlank { sub.text() })) }
            visit(root, Cue(), 0)
        } else emit(raw, Cue())
        require(output.isNotEmpty()) { "Brak tekstu do syntezy" }
        return output
    }
}
