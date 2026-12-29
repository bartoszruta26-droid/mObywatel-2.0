// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

// A legacy single reference is raw 24 kHz mono float PCM. Multiple takes
// carry a NaN magic and the frame counts so the encoder sees exact boundaries.
internal object VoiceTakes {
    private const val MAGIC = 0x7fc05453
    fun pack(clips: List<FloatArray>): ByteArray {
        require(clips.size in 1..3 && clips.all { it.size in 72000..240000 && it.hasReaderSignal() })
        val data = ByteBuffer.allocate(clips.sumOf { it.size } * 4 + if (clips.size > 1) 16 else 0)
            .order(ByteOrder.LITTLE_ENDIAN)
        if (clips.size > 1) {
            data.putInt(MAGIC)
            repeat(3) { data.putInt(clips.getOrNull(it)?.size ?: 0) }
        }
        val samples = data.asFloatBuffer()
        clips.forEach { samples.put(it) }
        return data.array()
    }

    fun unpack(bytes: ByteArray): List<FloatArray> {
        require(bytes.size in 288000..2880016 && bytes.size % 4 == 0)
        val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val counts = if (data.getInt(0) == MAGIC) {
            data.int
            val sizes = listOf(data.int, data.int, data.int)
            if (sizes.last() == 0) sizes.take(2) else sizes
        } else listOf(bytes.size / 4)
        require(counts.all { it in 72000..240000 } && counts.sum() * 4 == data.remaining())
        val samples = data.asFloatBuffer()
        return counts.map { size ->
            FloatArray(size).also { samples.get(it); require(it.hasReaderSignal()) }
        }
    }

    fun average(vectors: List<FloatArray>): FloatArray {
        require(vectors.size in 2..3)
        val result = FloatArray(vectors.first().size)
        fun norm(v: FloatArray) = sqrt(v.sumOf { it.toDouble() * it })
        var length = 0.0
        for (v in vectors) {
            val scale = norm(v)
            require(scale.isFinite() && scale > 0 && v.size == result.size)
            length += scale
            for (i in result.indices) result[i] += (v[i] / scale).toFloat()
        }
        val n = norm(result)
        require(n > 0.000001) { "Niezgodne próbki głosu" }
        return FloatArray(result.size) { (result[it] * length / vectors.size / n).toFloat() }
    }
}
