// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction

/** Keeps only an incomplete UTF-8 character and the possible prefix of a stop sequence. */
internal class LlamaStreamText(private val stops: List<String>) {
    private val decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    private var bytes = ByteArray(0)
    private var pending = ""
    private var emittedUtf16 = 0
    var stopped: Boolean = false
        private set

    fun append(piece: ByteArray): String {
        check(!stopped)
        require(piece.size <= MAX_TOKEN_BYTES) { "Przekroczono limit fragmentu odpowiedzi." }
        val input = ByteBuffer.wrap(bytes + piece)
        val output = CharBuffer.allocate(input.remaining() + 2)
        decoder.decode(input, output, false).throwIfError()
        bytes = ByteArray(input.remaining()).also { input.get(it) }
        check(bytes.size <= 3) { "Nieprawidłowy fragment UTF-8." }
        output.flip()
        return accept(output.toString(), final = false)
    }

    fun finish(discardIncompleteUtf8: Boolean = false): String {
        if (stopped) return ""
        // A token budget may stop between the bytes of a valid character. Keep
        // every complete character, without consuming another model token.
        // Decoder UNDERFLOW alone is insufficient: e.g. ED A0 is buffered even
        // though no continuation can make that surrogate prefix valid UTF-8.
        if (discardIncompleteUtf8 && isValidIncompleteUtf8(bytes)) bytes = ByteArray(0)
        val input = ByteBuffer.wrap(bytes)
        val output = CharBuffer.allocate(bytes.size + 2)
        decoder.decode(input, output, true).throwIfError()
        decoder.flush(output).throwIfError()
        bytes = ByteArray(0)
        output.flip()
        return accept(output.toString(), final = true)
    }

    private fun isValidIncompleteUtf8(prefix: ByteArray): Boolean {
        if (prefix.isEmpty()) return false
        val first = prefix[0].toInt() and 0xff
        val expectedBytes = when (first) {
            in 0xc2..0xdf -> 2
            in 0xe0..0xef -> 3
            in 0xf0..0xf4 -> 4
            else -> return false
        }
        if (prefix.size >= expectedBytes) return false
        val secondRange = when (first) {
            0xe0 -> 0xa0..0xbf
            0xed -> 0x80..0x9f
            0xf0 -> 0x90..0xbf
            0xf4 -> 0x80..0x8f
            else -> 0x80..0xbf
        }
        return (1 until prefix.size).all { index ->
            (prefix[index].toInt() and 0xff) in if (index == 1) secondRange else 0x80..0xbf
        }
    }

    private fun accept(text: String, final: Boolean): String {
        pending += text
        val stopAt = stops.map { pending.indexOf(it) }.filter { it >= 0 }.minOrNull()
        if (stopAt != null) {
            val ready = checkedOutput(pending.substring(0, stopAt))
            stopped = true
            pending = ""
            return ready
        }
        var keep = if (final) 0 else stops.maxOfOrNull { stop ->
            (minOf(stop.length - 1, pending.length) downTo 1)
                .firstOrNull { pending.endsWith(stop.substring(0, it)) } ?: 0
        } ?: 0
        var end = pending.length - keep
        // A stop prefix or chunk boundary must not split a surrogate pair in a delta.
        if (end > 0 && end < pending.length && pending[end - 1].isHighSurrogate()) {
            end--
            keep++
        }
        val ready = checkedOutput(pending.substring(0, end))
        pending = if (keep == 0) "" else pending.substring(end)
        return ready
    }

    private fun checkedOutput(text: String): String {
        // Count visible text only. A possible stop prefix stays bounded by the
        // validated stop length and is counted if a mismatch or finish emits it.
        if (text.length > MAX_OUTPUT_UTF16 - emittedUtf16) throw LlamaOutputLimitException()
        emittedUtf16 += text.length
        return text
    }

    private fun java.nio.charset.CoderResult.throwIfError() {
        if (isError) throwException()
        check(!isOverflow) { "Przekroczono bufor dekodowania." }
    }

    companion object {
        /** Maximum emitted UTF-16 units, excluding matched stop text and its suffix. */
        const val MAX_OUTPUT_UTF16 = 65_536
        const val MAX_TOKEN_BYTES = 16_384
    }
}

internal class LlamaOutputLimitException : RuntimeException()
