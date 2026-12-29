// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import kotlinx.coroutines.*
import kotlin.math.*
import org.json.JSONObject

internal object TtsProsody {
    // All input clips are mono 24 kHz. Estimate pitch on voiced 40 ms frames at 8 kHz.
    fun measure(x: FloatArray): DoubleArray {
        require(x.size >= 960)
        val pitch = mutableListOf<Double>()
        val bands = DoubleArray(4)
        var peak = 0.0
        var energy = 0.0
        val low = DoubleArray(3)
        val coeff = doubleArrayOf(220.0,900.0,3200.0).map { 1-exp(-2*PI*it/24000) }
        for (v in x) {
            var prev = 0.0
            for (k in 0..2) {
                low[k] += coeff[k]*(v-low[k])
                val d = low[k]-prev
                bands[k] += d*d
                prev = low[k]
            }
            bands[3] += (v-prev)*(v-prev)
            energy += v*v
            peak = max(peak,abs(v.toDouble()))
        }
        require(energy/x.size > 1e-6) { "Zbyt ciche nagranie" }
        for (i in 0..x.size-960 step 4800) {
            val a = DoubleArray(320) { j -> (x[i+j*3]+x[i+j*3+1]+x[i+j*3+2])/3.0 }
            val mean = a.average()
            for (j in a.indices) a[j] -= mean
            if (a.sumOf { it*it } < .002) continue
            var best = .65
            var lag = 0
            for (t in 23..114) {
                var xy = 0.0
                var xx = 0.0
                var yy = 0.0
                for (j in t until a.size) {
                    xy += a[j]*a[j-t]; xx += a[j]*a[j]; yy += a[j-t]*a[j-t]
                }
                val score = xy/sqrt(xx*yy+1e-16)
                if (score > best+.005) { best=score; lag=t }
            }
            if (lag>0) pitch.add(8000.0/lag)
        }
        return doubleArrayOf(pitch.sorted().getOrNull(pitch.size/2) ?: 0.0,
            *bands.map { 10*log10(it/energy+1e-9) }.toDoubleArray(),20*log10(peak/sqrt(energy/x.size)))
    }

    suspend fun fit(c: Context, slot: Int, sid: Int, progress: (String) -> Unit = {}): Int = withContext(Dispatchers.Default) {
        require(sid in -1..7)
        val bytes = LocalPolishVoice.withSource(c,slot) { it }
        val real = VoiceTakes.unpack(bytes).mapIndexed { i, wave ->
            ensureActive()
            withContext(Dispatchers.Main) { progress("Analiza nagrania ${i+1}") }
            Multi8Tone.profile(wave)
        }
        val target = Multi8Tone.median(real)
        val bases = if (sid >= 0) mapOf(sid to Multi8Tone.profile(Multi8.audio(c,Multi8.PHRASE,sid)))
            else Multi8.candidates(c) { message -> progress(message) }.mapIndexed { index, wave ->
                ensureActive()
                index to Multi8Tone.profile(wave)
            }.toMap()
        val chosen = bases.minByOrNull { Multi8Tone.distance(target,it.value) }!!.key
        val json = JSONObject().put("sid",chosen).put("version",2).put("takes",real.size)
        Multi8Tone.delta(target,bases.getValue(chosen)).forEachIndexed { k,v -> json.put("d$k",v) }
        ensureActive()
        LocalPolishVoice.withSource(c,slot) {
            check(it.contentEquals(bytes) && !SystemReader.enabled(c) && c.readerStyle().slot==slot)
            Multi8.activate(c,slot,chosen)
            c.getSharedPreferences("reader_voice",0).edit().putString("dsp-$slot",json.toString()).apply()
        }
        chosen
    }

    fun apply(c: Context, s: ReaderStyle): ReaderStyle {
        if (s.stockSid != null) return s
        val raw = c.getSharedPreferences("reader_voice",0).getString("dsp-${s.slot}",null) ?: return s
        return runCatching {
            val j = JSONObject(raw)
            if (Multi8.selected(c,s.slot).voice != j.getInt("sid").toString()) return s
            if (j.optInt("version") == 2) return Multi8Tone.adjust(s, DoubleArray(8) { j.getDouble("d$it") })
            fun d(i: Int) = j.getDouble("d$i").toFloat()*s.dspStrength.coerceIn(0f,1f)
            val m = s.mastering
            s.copy(pitch=(s.pitch+d(0)*s.pitchMatch).coerceIn(-8f,8f),mastering=m.copy(
                bass=m.bass+d(1),body=m.body+d(2),presence=m.presence+d(3),air=m.air+d(4),
                compression=(m.compression-d(5)*.035f).coerceIn(0f,1f)))
        }.getOrDefault(s)
    }
}
