// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class Multi8ToneTest {
    @Test fun expressionAdjustsRhythmAndInvalidatesDryPreview() {
        val neutral = ReaderStyle()
        val vivid = neutral.copy(emotion=1f)
        assertTrue(multi8Scales(vivid)[2] > multi8Scales(neutral)[2])
        assertTrue(multi8PreviewKey(vivid) != multi8PreviewKey(neutral))
        assertEquals(1.2f,multi8Scales(vivid.copy(piperNoise=1.2f))[0],0f)
    }

    @Test fun levelIndependentAndRobust() {
        val x = FloatArray(24000) { (.4*sin(2*PI*125*it/24000)).toFloat() }
        val a = Multi8Tone.profile(x)
        val b = Multi8Tone.profile(FloatArray(x.size) { x[it]*.5f })
        assertArrayEquals(a,b,.001)
        assertEquals(125.0,a[0],3.0)
        assertArrayEquals(a,Multi8Tone.median(listOf(a,a,DoubleArray(8){999.0})),.001)
        assertTrue(Multi8Tone.distance(a,b)<Multi8Tone.distance(a,a.copyOf().apply { this[0]=250.0 }))
    }

    @Test fun respectsManualControlsAndLimits() {
        val s = ReaderStyle(pitchMatch=0f, pitch=1f, dspStrength=1f, mastering=VoiceMastering(mid=8f))
        val delta = Multi8Tone.delta(DoubleArray(8){100.0},DoubleArray(8){1.0})
        assertEquals(3.0,delta[0],0.0)
        val changed = Multi8Tone.adjust(s,delta)
        assertEquals(1f,changed.pitch,0f)
        assertEquals(9f,changed.mastering.mid,0f)
        val off = s.copy(dspStrength=0f)
        assertEquals(off,Multi8Tone.adjust(off,delta))
        assertEquals(multi8PreviewKey(s),multi8PreviewKey(changed))
        assertTrue(multi8PreviewKey(s)!=multi8PreviewKey(s.copy(rate=1.2f)))
    }
}
