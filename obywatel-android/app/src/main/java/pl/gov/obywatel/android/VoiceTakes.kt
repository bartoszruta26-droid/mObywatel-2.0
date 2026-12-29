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
    private const val EXTENDED = 0x7fc05454
    const val LIMIT = 20
    const val FRAMES = 480000
    const val MAX_BYTES = LIMIT * FRAMES * 4 + 8 + LIMIT * 4
    fun extend(previous: List<FloatArray>, added: List<FloatArray>): ByteArray {
        require(added.isNotEmpty() && previous.size + added.size <= LIMIT)
        if (previous.isEmpty()) return pack(added)
        // Keep old PCM lazy. Do not weight repeated recordings twice.
        for (old in previous) require(added.none { old.contentEquals(it) }) {
            "To nagranie jest już w profilu. Wybierz inne."
        }
        added.forEachIndexed { index, clip ->
            require((0 until index).none { added[it].contentEquals(clip) }) { "Powtórzone nagranie" }
        }
        return pack(object : AbstractList<FloatArray>() {
            override val size = previous.size + added.size
            override fun get(index: Int) = if (index < previous.size) previous[index] else added[index - previous.size]
        })
    }

    fun pack(clips: List<FloatArray>): ByteArray {
        require(clips.size in 1..LIMIT && clips.all { it.size in 72000..FRAMES && it.hasReaderSignal() })
        val header = when (clips.size) {
            1 -> 0
            2, 3 -> 16
            else -> 8 + clips.size * 4
        }
        val data = ByteBuffer.allocate(clips.sumOf { it.size } * 4 + header).order(ByteOrder.LITTLE_ENDIAN)
        if (clips.size > 3) {
            data.putInt(EXTENDED).putInt(clips.size)
            clips.forEach { data.putInt(it.size) }
        } else if (clips.size > 1) {
            data.putInt(MAGIC)
            repeat(3) { data.putInt(clips.getOrNull(it)?.size ?: 0) }
        }
        val samples = data.asFloatBuffer()
        clips.forEach { samples.put(it) }
        return data.array()
    }

    // Decode one take on demand instead of retaining a second 38 MB PCM copy.
    fun unpack(bytes: ByteArray): List<FloatArray> {
        require(bytes.size in 288000..MAX_BYTES && bytes.size % 4 == 0)
        val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val counts = when (data.getInt(0)) {
            EXTENDED -> {
                data.int
                val count = data.int
                require(count in 4..LIMIT)
                List(count) { data.int }
            }
            MAGIC -> {
                data.int
                val sizes = listOf(data.int, data.int, data.int)
                if (sizes.last() == 0) sizes.take(2) else sizes
            }
            else -> listOf(bytes.size / 4)
        }
        require(counts.all { it in 72000..FRAMES } && counts.sum() * 4 == data.remaining())
        val samples = data.asFloatBuffer()
        return object : AbstractList<FloatArray>() {
            override val size = counts.size
            override fun get(index: Int): FloatArray {
                val clip = FloatArray(counts[index])
                val cursor = samples.duplicate()
                cursor.position(counts.take(index).sum())
                cursor.get(clip)
                require(clip.hasReaderSignal()) { "Nagranie ${index+1} zawiera ciszę" }
                return clip
            }
        }
    }

    // Split overlong inputs in half so even a 10.1 s take has no tiny tail.
    fun windows(clip: FloatArray): List<FloatArray> {
        require(clip.size in 72000..FRAMES)
        if (clip.size <= 240000) return listOf(clip)
        val mid = clip.size / 2
        return listOf(clip.copyOfRange(0, mid), clip.copyOfRange(mid, clip.size))
    }

    fun average(vectors: List<FloatArray>): FloatArray {
        require(vectors.size in 2..LIMIT)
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
