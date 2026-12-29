// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlin.math.*

internal object Multi8Tone {
    // All candidates and reference takes are 24 kHz. Keep only active 40 ms frames.
    private val hz = listOf(100, 220, 500, 1200, 3200, 7800)
    fun profile(x: FloatArray): DoubleArray {
        val stats = TtsProsody.measure(x)
        val power = DoubleArray(x.size / 960) { frame ->
            var sum = 0.0
            for (i in frame*960 until (frame+1)*960) sum += x[i]*x[i]
            sum
        }
        val floor = max(.001, power.maxOrNull()!! * .0025)
        val active = power.indices.filter { power[it] >= floor }
        require(active.isNotEmpty()) { "Brak wyraźnego sygnału mowy" }
        val total = active.sumOf { power[it] }
        val bands = hz.map { f ->
            val w = 2*PI*f/24000
            val alpha = sin(w)/2
            val b = alpha/(1+alpha)
            val a1 = 2*cos(w)/(1+alpha)
            val a2 = (1-alpha)/(1+alpha)
            var energy = 0.0
            for (frame in active) {
                var y1 = 0.0
                var y2 = 0.0
                val start = frame*960
                for (i in max(2,start-192) until start+960) {
                    val y = b*(x[i]-x[i-2]) + a1*y1 - a2*y2
                    if (i>=start) energy += y*y
                    y2=y1
                    y1=y
                }
            }
            10*log10(energy/total+1e-9)
        }
        val sorted = active.map { power[it] }.sorted()
        val spread = 10*log10(sorted[sorted.size*9/10]/sorted[sorted.size/10])
        return doubleArrayOf(stats[0], *bands.toDoubleArray(), spread)
    }

    fun median(takes: List<DoubleArray>): DoubleArray {
        require(takes.isNotEmpty())
        return DoubleArray(8) { k ->
            val a = takes.map { it[k] }.filter { k != 0 || it > 0 }.sorted()
            if (a.isEmpty()) 0.0 else (a[(a.size-1)/2]+a[a.size/2])/2
        }
    }

    fun distance(target: DoubleArray, base: DoubleArray): Double {
        val pitch = if (target[0]<=0) 0.0 else if (base[0]<=0) 12.0 else 12*log2(target[0]/base[0])
        return pitch*pitch + (1..6).sumOf { (target[it]-base[it]).pow(2) }/6
    }

    fun delta(target: DoubleArray, base: DoubleArray) = DoubleArray(8) { k ->
        if (k==0) {
            if (target[0]>0 && base[0]>0) (12*log2(target[0]/base[0])).coerceIn(-3.0,3.0) else 0.0
        } else (target[k]-base[k]).coerceIn(-5.0,5.0)
    }

    fun adjust(s: ReaderStyle, delta: DoubleArray): ReaderStyle {
        val strength = s.dspStrength.coerceIn(0f,1f)
        if (strength == 0f) return s
        fun d(i: Int) = delta[i].toFloat()*strength
        val m = s.mastering
        fun eq(v: Float, k: Int) = (v + d(k)).coerceIn(-9f,9f)
        val warmth = ((d(1)+d(2)-d(5)-d(6))*.06f).coerceIn(-1f,1f)
        return s.copy(pitch=(s.pitch+d(0)*s.pitchMatch).coerceIn(-7f,7f),
            warmth=(s.warmth+warmth).coerceIn(-5f,5f),
            mastering=m.copy(bass=eq(m.bass,1), body=eq(m.body,2), boxiness=eq(m.boxiness,3),
                mid=eq(m.mid,4), presence=eq(m.presence,5), air=eq(m.air,6),
                compression=(m.compression-d(7)*.04f).coerceIn(0f,1f),
                deess=(m.deess+max(0f,-d(6))*.04f).coerceIn(0f,1f)))
    }
}
