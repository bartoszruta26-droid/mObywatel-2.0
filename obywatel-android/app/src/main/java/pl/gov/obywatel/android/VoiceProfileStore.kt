// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

internal class VoiceBlock(val shape: LongArray, val data: ByteArray)

internal object VoiceProfileStore {
    private const val MAX = 8 * 1024 * 1024
    private const val VERSION = 1

    private fun digest(source: ByteArray, payload: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").apply {
            update("speech_encoder/452d3f434aa592098f1eedac9099f33642ab2da5".toByteArray())
            update(source)
        }.digest(payload)

    private fun size(shape: LongArray, index: Int): Int {
        require(shape.size in 1..5)
        var bytes = if (index == 1) 8L else 4L
        for (dim in shape) {
            require(dim in 1L..MAX.toLong())
            bytes *= dim
            require(bytes <= MAX)
        }
        return bytes.toInt()
    }

    fun save(file: File, source: ByteArray, blocks: List<VoiceBlock>) {
        require(blocks.size == 4)
        val length = 4 + blocks.mapIndexed { i, block ->
            require(size(block.shape, i) == block.data.size)
            4 + 8 * block.shape.size + block.data.size
        }.sum()
        require(length <= MAX)
        val payload = ByteBuffer.allocate(length).order(ByteOrder.LITTLE_ENDIAN).putInt(VERSION)
        for (block in blocks) {
            payload.putInt(block.shape.size)
            for (dim in block.shape) payload.putLong(dim)
            payload.put(block.data)
        }
        val tmp = File(file.path + ".tmp")
        try {
            tmp.outputStream().use {
                it.write(digest(source, payload.array()))
                it.write(payload.array())
            }
            check(tmp.renameTo(file))
        } finally { tmp.delete() }
    }

    fun load(file: File, source: ByteArray): List<VoiceBlock>? {
        if (file.length() !in 36L..(MAX + 32L)) return null
        return try {
            val bytes = file.readBytes()
            val payload = bytes.copyOfRange(32, bytes.size)
            if (!MessageDigest.isEqual(bytes.copyOf(32), digest(source, payload))) return null
            val input = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
            require(input.int == VERSION)
            List(4) { i ->
                val rank = input.int
                require(rank in 1..5)
                val shape = LongArray(rank) { input.long }
                val n = size(shape, i)
                require(n <= input.remaining())
                VoiceBlock(shape, ByteArray(n).also { input.get(it) })
            }.also { require(!input.hasRemaining()) }
        } catch (_: Exception) { null }
    }

    fun erase(file: File) {
        for (item in listOf(file, File(file.path + ".tmp"))) {
            check(!item.exists() || item.delete()) { "Nie udało się usunąć analizy głosu" }
        }
    }
}
