// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import ai.onnxruntime.*
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.text.Normalizer
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.*

import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

// Fit a convex combination of normalized speaker vectors with a small L2 penalty.
// Frank-Wolfe keeps every iterate inside the eight-speaker simplex.
internal fun multi8Fit(voices: List<FloatArray>, target: FloatArray): DoubleArray {
    require(voices.size == 8)
    fun unit(v: FloatArray): DoubleArray {
        val n = sqrt(v.sumOf { it.toDouble() * it })
        require(n.isFinite() && n > 0 && v.size == target.size)
        return DoubleArray(v.size) { v[it] / n }
    }
    val rows = voices.map { unit(it) }
    val goal = unit(target)
    val w = DoubleArray(8) { 0.125 }
    repeat(200) { step ->
        val residual = DoubleArray(goal.size) { k -> w.indices.sumOf { w[it] * rows[it][k] } - goal[k] }
        val best = w.indices.minByOrNull { i ->
            goal.indices.sumOf { k -> residual[k] * rows[i][k] } + 0.005 * w[i]
        }!!
        val rate = 2.0 / (step + 2.0)
        for (i in w.indices) w[i] *= 1.0 - rate
        w[best] += rate
    }
    return w
}

internal fun multi8Mix(rows: FloatArray, sid: Int, weights: DoubleArray): FloatArray {
    require(rows.isNotEmpty() && rows.size % 8 == 0 && sid in 0..7 && weights.size == 8)
    require(weights.all { it in 0.0..1.0 } && abs(weights.sum() - 1.0) < 0.00001)
    val width = rows.size / 8
    val result = rows.copyOf()
    for (j in 0 until width) {
        result[sid * width + j] = weights.indices.sumOf { rows[it * width + j] * weights[it] }.toFloat()
    }
    require(result.all { it.isFinite() })
    return result
}

// Read only the pinned VITS speaker initializer. Skip other protobuf fields on disk.
internal object Multi8Table {
    private fun RandomAccessFile.number(): Long {
        var value = 0L
        for (i in 0..9) {
            val b = readUnsignedByte()
            value = value or ((b.toLong() and 127L) shl (7 * i))
            if (b < 128) return value
        }
        error("Błędny nagłówek ONNX")
    }

    private fun RandomAccessFile.fields(end: Long, visit: (Int, Int, Long) -> Unit) {
        while (filePointer < end) {
            val tag = number().toInt()
            val wire = tag and 7
            val n = when (wire) {
                0 -> { number(); continue }
                1 -> 8L
                2 -> number()
                5 -> 4L
                else -> error("Nieznany format ONNX")
            }
            require(n >= 0 && n <= end - filePointer)
            val limit = filePointer + n
            if (wire == 2) visit(tag ushr 3, n.toInt(), limit)
            seek(limit)
        }
    }

    fun read(file: File): Pair<String, FloatArray> = RandomAccessFile(file, "r").use { f ->
        var found: Pair<String, FloatArray>? = null
        f.fields(f.length()) { root, _, graphEnd ->
            if (root == 7) f.fields(graphEnd) { field, size, end ->
                if (field == 5 && size in 256..65536) {
                    var name = ""
                    var raw = 0L
                    var count = 0
                    var type = 0
                    val dims = mutableListOf<Int>()
                    while (f.filePointer < end) {
                        val tag = f.number().toInt()
                        when (tag and 7) {
                            0 -> {
                                val v = f.number().toInt()
                                if (tag == 8) dims.add(v)
                                if (tag == 16) type = v
                            }
                            2 -> {
                                val n = f.number()
                                require(n in 0L..(end - f.filePointer))
                                val stop = f.filePointer + n
                                when (tag ushr 3) {
                                    1 -> while (f.filePointer < stop) dims.add(f.number().toInt())
                                    8 -> if (n <= 256) name = ByteArray(n.toInt()).also { f.readFully(it) }.decodeToString()
                                    9 -> { raw = f.filePointer; count = n.toInt() }
                                }
                                f.seek(stop)
                            }
                            5 -> f.seek(f.filePointer + 4)
                            1 -> f.seek(f.filePointer + 8)
                            else -> error("Nieznany typ tensora")
                        }
                    }
                    if ((name == "emb_g.weight" || name.endsWith(".emb_g.weight")) &&
                        dims.size == 2 && dims[0] == 8 && dims[1] in 8..1024 &&
                        type == 1 && count == 32 * dims[1]) {
                        check(found == null)
                        f.seek(raw)
                        val buf = ByteBuffer.wrap(ByteArray(count).also { f.readFully(it) }).order(ByteOrder.LITTLE_ENDIAN)
                        found = name to FloatArray(count / 4) { buf.float }
                    }
                }
            }
        }
        checkNotNull(found) { "Brak zgodnej tablicy mówców Multi8" }
    }
}

internal fun multi8Profile(raw: String?): DoubleArray? {
    if (raw == null || raw.length > 256) return null
    val values = raw.split(',')
    if (values.size != 8) return null
    val weights = DoubleArray(8) { values[it].toDoubleOrNull() ?: return null }
    if (weights.any { it !in 0.0..1.0 }) return null
    val total = weights.sum()
    return if (total > 0) DoubleArray(8) { weights[it] / total } else null
}
