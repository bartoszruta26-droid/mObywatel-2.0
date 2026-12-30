// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.*
import java.io.File
import kotlin.math.pow
import org.jsoup.Jsoup
import org.jsoup.parser.Parser

internal data class VoiceMastering(
    val bass: Float = 0f, val body: Float = 0f, val boxiness: Float = 0f,
    val mid: Float = 0f, val presence: Float = 0f, val air: Float = 0f,
    val highpass: Int = 0, val compression: Float = 0f, val deess: Float = 0f,
    val limiter: Boolean = false
) {
    companion object {
        val narration = VoiceMastering(bass = 1f, body = 1.5f, boxiness = -2f,
            mid = -.5f, presence = 2f, air = 1f, highpass = 65, compression = .3f,
            deess = .2f, limiter = true)
        val clarity = VoiceMastering(bass = -1f, body = -1f, boxiness = -3f,
            mid = 1f, presence = 3f, air = 1f, highpass = 80, compression = .25f,
            deess = .25f, limiter = true)
        val warm = VoiceMastering(bass = 2f, body = 2f, boxiness = -1.5f,
            mid = -.5f, presence = 1f, air = -.5f, highpass = 45,
            compression = .2f, deess = .15f, limiter = true)

        fun load(p: android.content.SharedPreferences) = VoiceMastering(
            bass = p.getFloat("eqBass", 0f), body = p.getFloat("eqBody", 0f),
            boxiness = p.getFloat("eqBox", 0f), mid = p.getFloat("eqMid", 0f),
            presence = p.getFloat("eqPresence", 0f), air = p.getFloat("eqAir", 0f),
            highpass = p.getInt("eqHighpass", 0), compression = p.getFloat("eqCompress", 0f),
            deess = p.getFloat("eqDeess", 0f), limiter = p.getBoolean("eqLimiter", false))
    }
    fun save(e: android.content.SharedPreferences.Editor) = e.putFloat("eqBass", bass)
        .putFloat("eqBody", body).putFloat("eqBox", boxiness).putFloat("eqMid", mid)
        .putFloat("eqPresence", presence).putFloat("eqAir", air)
        .putInt("eqHighpass", highpass).putFloat("eqCompress", compression)
        .putFloat("eqDeess", deess).putBoolean("eqLimiter", limiter)
}

// Neutral controls produce no filters. Shelves and peaking filters operate on dry speech;
// dynamics are applied after EQ so boosts do not defeat compression.
internal fun masteringFilters(m: VoiceMastering): List<String> = buildList {
    fun gain(v: Float) = if (v.isFinite()) v.coerceIn(-9f, 9f) else 0f
    fun number(v: Float) = String.format(java.util.Locale.ROOT, "%.3f", v)
    fun band(v: Float, filter: String) {
        val g = gain(v)
        if (g != 0f) add("$filter:g=${number(g)}")
    }
    if (m.highpass > 0) add("highpass=f=${m.highpass.coerceIn(35, 150)}")
    band(m.bass, "bass=f=100:t=q:w=0.707")
    band(m.body, "equalizer=f=220:t=q:w=1.1")
    band(m.boxiness, "equalizer=f=500:t=q:w=1.2")
    band(m.mid, "equalizer=f=1200:t=q:w=1.0")
    band(m.presence, "equalizer=f=3200:t=q:w=0.9")
    band(m.air, "treble=f=7800:t=q:w=0.707")
    if (m.deess.isFinite() && m.deess > 0f) {
        val d = m.deess.coerceIn(0f, 1f)
        add("deesser=i=${number(d)}:m=${number(.2f + .5f*d)}:f=0.5")
    }
    if (m.compression.isFinite() && m.compression > 0f) {
        val d = m.compression.coerceIn(0f, 1f)
        val threshold = 10.0.pow((-12.0 - 12.0*d) / 20.0).toFloat()
        add("acompressor=threshold=${number(threshold)}:ratio=${number(1f+3f*d)}:attack=12:release=150:makeup=1:knee=2.8:detection=rms")
    }
}

internal const val MULTI8_HQ_RATE = 92000
internal val readerRates = listOf(24000,32000,44100,48000,88200,92000,96000)
internal fun readerMasteringRateFilter(rate: Int, precision: Int = if (rate == MULTI8_HQ_RATE) 20 else 28) =
    "aresample=$rate:resampler=soxr:precision=${precision.coerceIn(16, 28)}"
internal const val READER_PEAK_LIMIT = "alimiter=limit=0.891:attack=5:release=70:level=0:latency=1"

internal data class ReaderStyle(
    val emotion: Float = 0.5f, val pitch: Float = 0f, val warmth: Float = 0f,
    val pause: Int = 0, val breath: Int = 0, val neural: Boolean = false,
    val dialogue: Int = -1, val timer: Int = 0, val resume: Boolean = false,
    val medicine: Boolean = false, val backend: String = "AUTO", val threads: Int = 4,
    val slot: Int = 0, val intonation: Boolean = true,
    val cast: Map<String, Int> = emptyMap(), val rate: Float = 1f, val gain: Int = 0,
    val piperNoise: Float = .3f, val piperRhythm: Float = .3f, val piperBlend: Float = 1f,
    val sentenceGap: Int = 0, val ssmlMode: String = "AUTO", val readMode: String = "AUTO", val bufferSec: Int = 3, val lastRtf: Float = 1f,
    val pitchMatch: Float = 1f, val dspStrength: Float = .36f, val mastering: VoiceMastering = VoiceMastering(), val stockSid: Int? = null, val soxrRate: Int = MULTI8_HQ_RATE, val soxrBits: Int = 20, val soxrEnabled: Boolean = true
)

internal fun Context.readerStyle() = readerStyle("reader_voice")

internal fun Context.readerStyle(store: String): ReaderStyle {
    val p = getSharedPreferences(store, 0)
    return ReaderStyle(sentenceGap=p.getInt("sentenceGap",0).coerceIn(0,1200),ssmlMode=p.getString("ssmlMode","AUTO") ?: "AUTO",readMode=p.getString("readingMode","AUTO") ?: "AUTO", bufferSec=p.getInt("bufferSec",3).coerceIn(2,10),
        pitchMatch=p.getFloat("pitchMatch",1f).coerceIn(0f,1f), lastRtf=p.getFloat("readerRtf",1f), dspStrength=p.getFloat("dspStrength",.36f), resume = p.getBoolean("resume", false), emotion = p.getFloat("emotion", .5f), pitch = p.getFloat("pitch", 0f),
        warmth = p.getFloat("warmth", 0f), pause = p.getInt("pause", 0), breath = p.getInt("breath", 0),
        neural = p.getBoolean("neural", false), medicine = p.getBoolean("medicine", false),
        backend = p.getString("backend", "AUTO") ?: "AUTO", threads = p.getInt("threads", if (store == "piper_multi8_simple") 7 else 4).coerceIn(1, 7),
        intonation = p.getBoolean("intonation", true), slot = p.getInt("slot", 0),
        rate = p.getFloat("piperRate", 1f).coerceIn(.5f, 2f), gain = p.getInt("piperGain", 0).coerceIn(-18, 6),
        piperNoise = p.getFloat("piperNoise", .3f).coerceIn(0f, 1.2f),
        piperRhythm = p.getFloat("piperRhythm", .3f).coerceIn(0f, 1.2f),
        piperBlend = p.getFloat("piperBlend", 1f).coerceIn(0f, 1f), mastering = VoiceMastering.load(p),
        soxrRate=p.getInt("soxrRate",92000).takeIf { it in readerRates } ?: 92000,
        soxrBits=p.getInt("soxrBits",20).coerceIn(16,28),
        soxrEnabled=p.getBoolean("soxrEnabled",store!=STOCK))
}

internal fun Context.saveStyle(s: ReaderStyle) = saveStyle(s, "reader_voice")

internal fun Context.saveStyle(s: ReaderStyle, store: String) {
    val edit = getSharedPreferences(store, 0).edit()
    edit.putBoolean("soxrEnabled",s.soxrEnabled).putInt("soxrRate",s.soxrRate).putInt("soxrBits",s.soxrBits)
    s.mastering.save(edit)
    edit.putFloat("pitchMatch",s.pitchMatch).putInt("sentenceGap",s.sentenceGap).putString("ssmlMode",s.ssmlMode).putString("readingMode",s.readMode).putInt("bufferSec",s.bufferSec).putFloat("dspStrength",s.dspStrength)
    edit.putFloat("emotion", s.emotion)
        .putFloat("pitch", s.pitch).putFloat("warmth", s.warmth).putInt("pause", s.pause)
        .putInt("breath", s.breath).putBoolean("neural", s.neural).putBoolean("medicine", s.medicine)
        .putFloat("piperRate", s.rate).putInt("piperGain", s.gain)
        .putFloat("piperNoise", s.piperNoise).putFloat("piperRhythm", s.piperRhythm).putFloat("piperBlend", s.piperBlend)
        .putBoolean("intonation", s.intonation).putString("backend", s.backend).putInt("threads", s.threads).apply()
}

internal fun ReaderStyle.forPhrase(part: String): ReaderStyle {
    val stress = if ('\uE002' in part) .20f else 0f
    val accent = if (!intonation) 0f else when (ReaderScript.plain(part).trimEnd('”', '»', '"').lastOrNull()) {
        '!' -> .18f
        '?' -> .10f
        '…' -> -.12f
        else -> 0f
    }
    val mood = if (intonation) ReaderScene.emotion(ReaderScript.plain(part)) else 0f
    return ReaderScene.style(this, part).copy(emotion = (emotion + stress + accent + mood).coerceIn(.1f, 1f))
}

internal object ReaderScript {
    private val medical = mapOf(
        "ECG" to "e ce gie", "EKG" to "e ka gie", "USG" to "u es gie",
        "ALT" to "a el te", "AST" to "a es te", "GGT" to "gie gie te",
        "LDL" to "el de el", "HDL" to "ha de el", "eGFR" to "e gie ef er",
        "POChP" to "pe o ce ha pe", "FEV1" to "ef e fał jeden", "FVC" to "ef fał ce",
        "SpO₂" to "es pe o dwa", "CO₂" to "ce o dwa", "O₂" to "o dwa",
        "costa" to "kosta", "vena" to "wena", "nervus" to "nerwus",
        "cortex" to "korteks", "cor" to "kor", "vesica" to "wezika",
        "clavicula" to "klawikula", "scapula" to "skapula", "cranium" to "kranium",
        "columna vertebralis" to "kolumna wertebralis", "cavitas" to "kawitas",
        "carcinoma" to "karcinoma", "cavum" to "kawum",
        "MRI" to "em er i", "TK" to "te ka", "RTG" to "er te gie", "EMG" to "e em gie",
        "EEG" to "e e gie", "CRP" to "ce er pe", "TSH" to "te es ha", "mmHg" to "milimetrów słupa rtęci",
        "ROM" to "zakres ruchu", "MRC" to "em er ce", "VAS" to "fał a es",
        "ACL" to "więzadło krzyżowe przednie", "PCL" to "więzadło krzyżowe tylne",
        "m. biceps brachii" to "mięsień dwugłowy ramienia", "m. deltoideus" to "mięsień naramienny",
        "musculus" to "muskulus", "articulatio" to "artikulacjo", "cervicalis" to "cerwikalis",
        "vertebra" to "wertebra", "thoracica" to "toracika", "femur" to "femur",
        "SpO2" to "es pe o dwa", "HbA1c" to "ha be a jeden ce"
    )
    private val terms = Pronunciation.parse(medical.entries.joinToString("\n") { it.key + "=" + it.value })
    private val extraTerms = Pronunciation.parse("""
        RR=er er
        HR=ha er
        BMI=be em i
        NRS=en er es
        ODI=o de i
        DASH=dasz
        TENS=tens
        NMES=en em e es
        OB=o be
        RBC=er be ce
        WBC=wu be ce
        HGB=ha gie be
        PLT=pe el te
        INR=i en er
        APTT=a pe te te
        DVT=de fał te
        RKO=er ka o
        AED=a e de
        OUN=o u en
        RZS=er zet es
        ZZSK=zet zet es ka
        m. trapezius=mięsień czworoboczny
        m. supraspinatus=mięsień nadgrzebieniowy
        m. infraspinatus=mięsień podgrzebieniowy
        m. gluteus maximus=mięsień pośladkowy wielki
        m. gluteus medius=mięsień pośladkowy średni
        m. quadriceps femoris=mięsień czworogłowy uda
        m. rectus femoris=mięsień prosty uda
        m. triceps brachii=mięsień trójgłowy ramienia
        articulatio genus=staw kolanowy
        articulatio coxae=staw biodrowy
        ligamentum cruciatum anterius=więzadło krzyżowe przednie
        ligamentum cruciatum posterius=więzadło krzyżowe tylne
        os sacrum=kość krzyżowa
        medulla spinalis=rdzeń kręgowy
        plexus brachialis=splot ramienny
        nervus medianus=nerw pośrodkowy
        nervus ulnaris=nerw łokciowy
        nervus radialis=nerw promieniowy
        nervus ischiadicus=nerw kulszowy
    """.trimIndent())
    private val pressure = Regex("""(?<![\d/])(\d{2,3})\s*/\s*(\d{2,3})\s*mmHg\b""")
    private val shortRange = Regex("""(?<![\p{L}\d_.,/:\-])([1-9]\d?)\s*[-–—]\s*([1-9]\d?)\s*(kg|mg|g|ml|mm|cm|km|m|l|min|s|dni|godz)\b""")
    private val labUnits = Regex("""(?<![\p{L}\d_./])([−-]?\d{1,9}(?:[.,]\d+)?)[ \t]*(µmol|μmol|mmol|mg|µg|μg|g|ml|kg|km|m)/(dl|dL|ml|mL|l|L|kg|min|h|s|m²|m2)(?![\p{L}\d_])""")
    private fun laboratory(text: String) = labUnits.replace(text) { hit ->
        val (value, numerator, denominator) = hit.destructured
        val per = when (denominator.lowercase()) {
            "dl" -> "decylitr"
            "ml" -> "mililitr"
            "l" -> "litr"
            "kg" -> "kilogram"
            "min" -> "minutę"
            "h" -> "godzinę"
            "s" -> "sekundę"
            else -> "metr kwadratowy"
        }
        value.replace('−', '-').replace('.', ',') + " " + numerator + " na " + per
    }
    private val range = Regex("""(?i)\b(od)\s+([1-9]\d?)\s+do\s+([1-9]\d?)\s*(kg|mg|g|ml|mm|cm|km|m|l|min|s|dni|godz)\b""")
    private val iso = Regex("""(?<![\p{L}\d_/-])(19\d\d|20\d\d)-(\d\d)-(\d\d)(?![\p{L}\d_/-])""")
    private val measure = Regex("""(?i)\b(od|do|około|poniżej|powyżej|bez|przed|z|po|o)\s+([1-9]\d?)\s*(kg|mg|g|ml|mm|cm|km|m|l|godzin(?:y|ę)?|sekund(?:y|ę)?|minut(?:y|ę)?|dniach|dnia|dniu|dzien|dzień)\b""")
    private val endings = mapOf(
        "kg" to "kilograma kilogramów kilogramem kilogramami kilogramie kilogramach",
        "mg" to "miligrama miligramów miligramem miligramami miligramie miligramach",
        "g" to "grama gramów gramem gramami gramie gramach",
        "ml" to "mililitra mililitrów mililitrem mililitrami mililitrze mililitrach",
        "l" to "litra litrów litrem litrami litrze litrach",
        "mm" to "milimetra milimetrów milimetrem milimetrami milimetrze milimetrach",
        "cm" to "centymetra centymetrów centymetrem centymetrami centymetrze centymetrach",
        "km" to "kilometra kilometrów kilometrem kilometrami kilometrze kilometrach",
        "m" to "metra metrów metrem metrami metrze metrach"
    ).mapValues { it.value.split(" ") }

    private fun inflect(text: String) = measure.replace(text) { match ->
        val (original, count, raw) = match.destructured
        val prep = original.lowercase()
        val unit = raw.lowercase()
        val forms = endings[unit]
        if (forms == null) {
            val short = when {
                unit.startsWith("min") -> "min"
                unit.startsWith("sek") -> "s"
                unit.startsWith("god") -> "godz"
                else -> "dni"
            }
            if (prep in listOf("od","do","około","po","przed")) "$original $count $short" else match.value
        } else {
            val n = count.toInt()
            val mode = when (prep) {
                "z","przed" -> "przed"
                "po" -> "po"
                "o" -> return@replace match.value
                else -> "do"
            }
            val index = when (mode) { "przed" -> 2; "po" -> 4; else -> 0 }
            original + " " + durationNumber(n, mode, false) + " " + forms[index + if (n == 1) 0 else 1]
        }
    }
    private val dose = Regex("""\b(?i:(przez|po|od|do|około|przed))[ \t\u00a0]+([1-9]\d?)[ \t\u00a0]+(min|s|dni|godz)(?![\p{L}\d_])""")
    fun polish(input: String, medicine: Boolean): String {
        val expanded = if (medicine) {
            val readings = pressure.replace(laboratory(input)) { it.groupValues[1] + " na " + it.groupValues[2] + " milimetrów słupa rtęci" }
            terms.apply(extraTerms.apply(readings))
        } else input
        val dates = iso.replace(expanded) {
            val (y,m,d) = it.destructured
            if (runCatching { java.time.LocalDate.parse(it.value) }.isSuccess) "$d.$m.$y" else it.value
        }
        val ranges = shortRange.replace(dates) {
            val (first, last, unit) = it.destructured
            "od $first do $last $unit"
        }
        val text = inflect(range.replace(ranges) {
            val (prep, first, last, unit) = it.destructured
            val start = durationNumber(first.toInt(), "od", unit.lowercase() in listOf("min","s","godz"))
            "$prep $start do $last $unit"
        })
        return PolishSpeech.prepare(dose.replace(text) { match ->
            val (original, quantity, unit) = match.destructured
            val prep = original.lowercase()
            val n = quantity.toInt()
            val forms = when (unit) {
                "dni" -> "dzień dni dni dniu dniach dniem dniami dnia"
                "min" -> "minutę minuty minut minucie minutach minutą minutami minuty"
                "godz" -> "godzinę godziny godzin godzinie godzinach godziną godzinami godziny"
                else -> "sekundę sekundy sekund sekundzie sekundach sekundą sekundami sekundy"
            }.split(" ")
            val female = unit != "dni"
            val words = durationNumber(n, prep, female)
            val k = when (prep) {
                "przez" -> if (n == 1) 0 else if (n % 10 in 2..4 && n !in 12..14) 1 else 2
                "po" -> if (n == 1) 3 else 4
                "przed" -> if (n == 1) 5 else 6
                else -> if (n == 1) 7 else 2
            }
            original + " " + words + " " + forms[k]
        })
    }

    private val oblique = "_ _ dwóch trzech czterech pięciu sześciu siedmiu ośmiu dziewięciu dziesięciu jedenastu dwunastu trzynastu czternastu piętnastu szesnastu siedemnastu osiemnastu dziewiętnastu".split(" ")
    private val decades = "_ _ dwudziestu trzydziestu czterdziestu pięćdziesięciu sześćdziesięciu siedemdziesięciu osiemdziesięciu dziewięćdziesięciu".split(" ")

    private fun durationNumber(n: Int, prep: String, female: Boolean): String {
        if (prep == "przez") return if (female && n == 1) "jedną" else PolishSpeech.number(n, female)
        if (n == 1) return when (prep) {
            "przed" -> if (female) "jedną" else "jednym"
            "po" -> if (female) "jednej" else "jednym"
            else -> if (female) "jednej" else "jednego"
        }
        fun decline(word: String) = if (prep == "przed") word.dropLast(1) + "oma" else word
        fun single(v: Int) = when {
            v == 1 -> "jeden"
            prep != "przed" -> oblique[v]
            v == 2 -> if (female) "dwiema" else "dwoma"
            v == 3 -> "trzema"
            v == 4 -> "czterema"
            else -> decline(oblique[v])
        }
        if (n < 20) return single(n)
        val head = decline(decades[n / 10])
        return if (n % 10 == 0) head else head + " " + single(n % 10)
    }

    private val pauseCode = Regex("""\uE000([\uE100-\uF488])\uE001""")
    fun pauseMs(part: String) = pauseCode.findAll(part).sumOf { it.groupValues[1].first().code - 0xE100 }.coerceAtMost(5000)
    fun plain(part: String) = pauseCode.replace(ReaderScene.strip(part), "").replace("\uE002", "").trimStart('—','–',' ').trim()
    fun decode(raw: String): String {
        val input = raw.replace("\uE000","").replace("\uE001","")
        if (!input.trimStart().startsWith("<speak")) return input
        val doc = Jsoup.parse(input, "", Parser.xmlParser())
        doc.select("emphasis").forEach {
            it.before(org.jsoup.nodes.TextNode("\n\uE002"))
            it.after(org.jsoup.nodes.TextNode("\n"))
        }
        doc.select("sub[alias]").forEach { it.text(it.attr("alias")) }
        doc.select("say-as[interpret-as=characters]").forEach { it.text(it.text().toList().joinToString(" ")) }
        doc.select("break").forEach {
            val t = it.attr("time")
            val ms = if (t.endsWith("ms")) t.dropLast(2).toIntOrNull()
                else t.removeSuffix("s").toDoubleOrNull()?.times(1000)?.toInt()
            it.before(org.jsoup.nodes.TextNode("\uE000" + (0xE100 + (ms ?: 350).coerceIn(0,5000)).toChar() + "\uE001"))
            it.remove()
        }
        doc.select("s,p").forEach { it.after(org.jsoup.nodes.TextNode("\n")) }
        return doc.wholeText()
    }

    fun chunks(text: String, limit: Int): List<String> {
        val output = mutableListOf<String>()
        for (line in text.lines()) {
            var offset = 0
            fun addPiece(piece: String) {
                val value = piece.trim()
                val dialogue = value.startsWith("—") || value.startsWith("– ")
                val start = output.size
                val iterator = java.text.BreakIterator.getSentenceInstance(LocaleHolder.polish)
                iterator.setText(value)
                var a = iterator.first()
                var b = iterator.next()
                while (b != java.text.BreakIterator.DONE) {
                    speechParts(value.substring(a,b), limit).filter { it.isNotBlank() }.forEach {
                        if (plain(it).isNotBlank()) output.add(if (dialogue && output.size > start) "— " + it.trim() else it.trim())
                    }
                    a = b
                    b = iterator.next()
                }
            }
            for (hit in pauseCode.findAll(line)) {
                addPiece(line.substring(offset, hit.range.first))
                if (output.isNotEmpty()) output[output.lastIndex] += hit.value
                offset = hit.range.last + 1
            }
            addPiece(line.substring(offset))
        }
        check(output.isNotEmpty()) { "Brak tekstu do odczytu" }
        return output
    }
    private object LocaleHolder { val polish = java.util.Locale.forLanguageTag("pl") }
}

internal suspend fun Context.shapeVoice(file: File, style: ReaderStyle, part: String, outputRate: Int = 24000, forceRate: Boolean = false, outputBits: Int = 16, tone: Pair<DoubleArray,Int>? = null,
    onTiming: ((Long, Long) -> Unit)? = null) = withContext(Dispatchers.IO) {
    val filters = mutableListOf<String>()
    if (tone != null) filters.addAll(PiperTone.filters(file,tone))
    if (part.contains('\uE002')) filters.add("volume=1.25")
    if (style.rate != 1f) filters.add("atempo=${style.rate}")

    if (style.neural) {
        // GregorR/rnnoise-models, beguiling-drafter-2018-08-30/bd.rnnn
        val model = File(filesDir, "reader-bd.rnnn")
        synchronized(ReaderScript) {
            if (model.length() != 299693L) assets.open("reader-bd.rnnn").use { input ->
                model.outputStream().use { input.copyTo(it) }
            }
        }
        filters.add(if(style.soxrEnabled) "aresample=48000:resampler=soxr:precision=28" else "aresample=48000")
        filters.add("arnndn=m="+model.path+":mix=0.65")
    }
    if (style.pitch != 0f) {
        val ratio = 2.0.pow(style.pitch / 12.0)
        filters.add(if(style.soxrEnabled) "aresample=24000:resampler=soxr:precision=28" else "aresample=24000")
        filters.add("asetrate="+(24000*ratio).toInt())
        filters.add("atempo="+(1.0/ratio))
    }
    if (style.warmth != 0f) {
        filters.add("bass=g="+style.warmth)
        filters.add("treble=g="+(-style.warmth/2))
    }
    filters.addAll(masteringFilters(style.mastering))
    if (style.gain != 0) filters.add("volume=${style.gain}dB")
    val pause = readerGap(style,part)
    if (pause > 0) filters.add("apad=pad_dur="+pause/1000.0)
    if (filters.isNotEmpty() || style.mastering.limiter || (forceRate && (ReaderWave.read(file).rate != outputRate || ReaderWave.read(file).bits != outputBits))) {
        val out = File(file.path + ".fx.wav")
        try {
            val rateFilter = if (style.soxrEnabled) readerMasteringRateFilter(outputRate,style.soxrBits) else "aresample=$outputRate"
            val limiter = if (style.mastering.limiter) listOf(READER_PEAK_LIMIT) else emptyList()
            val codec = if (outputBits == 24) "pcm_s24le" else "pcm_s16le"
            fun process(input: File, target: File, chain: List<String>, format: String): Long {
                val start = android.os.SystemClock.elapsedRealtime()
                val result = FFmpegKit.executeWithArguments(arrayOf("-nostdin","-y","-i",input.path,
                    "-af",chain.joinToString(","),"-ac","1","-c:a",format,target.path))
                check(ReturnCode.isSuccess(result.returnCode) && target.length() > 44) {
                    "Błąd filtrów lektora. Wyłącz filtr neuronowy i ponów próbę."
                }
                return android.os.SystemClock.elapsedRealtime()-start
            }
            if (onTiming == null) {
                process(file,out,filters + rateFilter + limiter,codec)
            } else {
                // Sample only the first block. Keep float precision between timed passes.
                val fx = File(file.path + ".timing.wav")
                val converted = File(file.path + ".rate.wav")
                try {
                    var effects = if (filters.isEmpty()) 0L else process(file,fx,filters,"pcm_f32le")
                    val resample = process(if (filters.isEmpty()) file else fx,
                        if (limiter.isEmpty()) out else converted, listOf(rateFilter),
                        if (limiter.isEmpty()) codec else "pcm_f32le")
                    if (limiter.isNotEmpty()) effects += process(converted,out,limiter,codec)
                    onTiming(effects,resample)
                } finally {
                    fx.delete()
                    converted.delete()
                }
            }
            check(out.renameTo(file)) { "Nie udało się zapisać dźwięku" }
        } finally { out.delete() }
    } else onTiming?.invoke(0L,0L)
    Unit
}

internal fun readerGap(style: ReaderStyle, part: String): Int {
    if ('\uE000' in part) return when {
        style.ssmlMode=="OFF" -> 0
        style.stockSid!=null -> ReaderScript.pauseMs(part).coerceAtMost(maxOf(350,style.sentenceGap))
        else -> ReaderScript.pauseMs(part)
    }
    val end = ReaderScript.plain(part).trimEnd('”','»','"').lastOrNull()
    return if (end in listOf('.', '!', '?', '…')) maxOf(style.sentenceGap,style.breath,style.pause)
        else style.pause
}

// Trim only sustained near-silence. Keep a margin around speech to protect quiet consonants.
internal fun trimPiperSilence(pcm: FloatArray, rate: Int, gap: Int): FloatArray {
    val margin = rate*12/1000
    val first = pcm.indexOfFirst { kotlin.math.abs(it) > .0008f }
    if (first < 0) return pcm
    val start = maxOf(0,first-margin)
    val end = minOf(pcm.size,pcm.indexOfLast { kotlin.math.abs(it) > .0008f }+margin+1)
    val keep = maxOf(rate*80/1000,rate*gap/1000)
    var write = 0
    var i = start
    while (i<end) {
        if (kotlin.math.abs(pcm[i]) > .0008f) {
            pcm[write++] = pcm[i++]
            continue
        }
        val from = i
        while (i<end && kotlin.math.abs(pcm[i]) <= .0008f) i++
        val n = i-from
        if (n>maxOf(keep,rate/4)) {
            val half = keep/2
            pcm.copyInto(pcm,write,from,from+half)
            pcm.copyInto(pcm,write+half,i-(keep-half),i)
            write+=keep
        } else {
            if (from!=write) pcm.copyInto(pcm,write,from,i)
            write+=n
        }
    }
    return if (write==pcm.size) pcm else pcm.copyOf(write)
}
