// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import org.junit.Assert.*
import org.junit.Test

class PiperVoiceTest {
    @Test fun polishTextUsesDecomposedMarksAndPadding() {
        val map = mapOf("_" to 0L, "^" to 1L, "$" to 2L, " " to 3L, "a" to 4L, "\u0328" to 5L)
        assertArrayEquals(longArrayOf(1,0,4,0,5,0,2), piperIds("Ą", map))
        assertTrue(runCatching { piperIds("",map) }.isFailure)
    }
    @Test fun timeBaseForAllQualities() {
        for (q in PiperQuality.entries) {
            val result = piperResample(FloatArray(q.hz) { .25f },q.hz)
            assertEquals(24000, result.size)
            assertEquals(.25f, result.last(), .0001f)
        }
    }
    @Test fun cosineRejectsSilence() {
        val a = floatArrayOf(1f, 0f)
        assertEquals(1.0,voiceCosine(a,a),.00001)
        assertEquals(0.0,voiceCosine(a,floatArrayOf(0f,1f)),.00001)
        assertTrue(runCatching { voiceCosine(a,FloatArray(2)) }.isFailure)
    }
    @Test fun mobileDecoderFitsTwoBands() {
        val x = FloatArray(4096) { i ->
            (.15*kotlin.math.sin((i%2048)*(if (i<2048) .04 else 1.5))).toFloat()
        }
        val model = MobileDecoder(floatArrayOf(1f,1f))
        val y = model.render(x)
        assertEquals(kotlin.math.tanh(x[12]+x[2060]),y[12],.00001f)
        val target = model.features(MobileDecoder(floatArrayOf(1.2f,.8f)).render(x))
        val start = model.step(x,target)
        repeat(24) { model.step(x,target) }
        assertTrue(model.step(x,target) < start)
        assertTrue(model.gains.all { it in .7f..1.3f })
        assertTrue(runCatching { model.features(FloatArray(1000)) }.isFailure)
    }
    @Test fun toneStrengthAndIsolation() {
        val x = FloatArray(24000) { kotlin.math.sin(it*.1).toFloat() }
        val a = PiperTone.bands(x,24000)
        val b = PiperTone.bands(FloatArray(x.size) { x[it]*.5f },24000)
        assertArrayEquals(a,b,.001)
        val loud = DoubleArray(a.size) { a[it]+20 }
        assertTrue(PiperTone.gains(loud,a,0).all { it==0.0 })
        assertTrue(PiperTone.gains(loud,a,50).all { it==3.0 })
        assertNotEquals(PiperTone.key("e","darkman",0),PiperTone.key("e","meski_wg_glos",0))
    }
    @Test fun closerSpeakerWindowsContributeMore() {
        val rows = listOf(doubleArrayOf(0.0),doubleArrayOf(10.0))
        assertEquals(5.0,PiperTone.weighted(rows,doubleArrayOf(.5,.5))[0],.0001)
        assertTrue(PiperTone.weighted(rows,doubleArrayOf(.1,.9))[0] > 9)
        assertTrue(runCatching { PiperTone.weighted(rows,doubleArrayOf(Double.NaN,.1)) }.isFailure)
    }
    @Test fun keepOriginalOnTieAndRespectSelectedMaximum() {
        val levels = listOf(0,20,40,60)
        assertEquals(0,PiperTone.bestLevel(levels,doubleArrayOf(.5,.4,.5,.3)))
        assertEquals(40,PiperTone.bestLevel(levels,doubleArrayOf(.1,.2,.6,.4)))
    }
}
