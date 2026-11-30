// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.catalog

import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * Decodes bounded UTF-8 JSON objects without accepting duplicate member names.
 *
 * Duplicate names are compared after JSON escape decoding, so "key" and
 * "\u006bey" are treated as the same member. The exact original bytes remain
 * the signed material; this helper only establishes one unambiguous parse.
 */
internal object StrictJsonObjectDecoder {
    fun decodeObject(bytes: ByteArray, maxBytes: Int, description: String): JSONObject {
        if (bytes.isEmpty() || bytes.size > maxBytes) {
            throw ModelManifestException("Pusty albo zbyt duży JSON: $description.")
        }
        val text = try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (failure: Exception) {
            throw ModelManifestException("Nieprawidłowy UTF-8 w JSON: $description.", failure)
        }

        DuplicateMemberScanner(text).validateObject()
        return try {
            JSONObject(text)
        } catch (failure: Exception) {
            throw ModelManifestException("Nieprawidłowy JSON: $description.", failure)
        }
    }

    private class DuplicateMemberScanner(private val source: String) {
        private var offset = 0

        fun validateObject() {
            skipWhitespace()
            if (peek() != '{') fail("Główną wartością JSON musi być obiekt.")
            parseObject(0)
            skipWhitespace()
            if (offset != source.length) fail("Dodatkowe dane po obiekcie JSON.")
        }

        private fun parseValue(depth: Int) {
            if (depth > MAX_NESTING_DEPTH) fail("Przekroczono limit zagnieżdżenia JSON.")
            skipWhitespace()
            when (peek()) {
                '{' -> parseObject(depth)
                '[' -> parseArray(depth)
                '"' -> parseString()
                else -> parsePrimitive()
            }
        }

        private fun parseObject(depth: Int) {
            if (depth > MAX_NESTING_DEPTH) fail("Przekroczono limit zagnieżdżenia JSON.")
            expect('{')
            skipWhitespace()
            if (consume('}')) return

            val names = HashSet<String>()
            while (true) {
                skipWhitespace()
                if (peek() != '"') fail("Nazwa pola obiektu JSON musi być tekstem.")
                val name = parseString()
                if (!names.add(name)) fail("Powtórzona nazwa pola obiektu JSON.")
                skipWhitespace()
                expect(':')
                parseValue(depth + 1)
                skipWhitespace()
                if (consume('}')) return
                expect(',')
            }
        }

        private fun parseArray(depth: Int) {
            if (depth > MAX_NESTING_DEPTH) fail("Przekroczono limit zagnieżdżenia JSON.")
            expect('[')
            skipWhitespace()
            if (consume(']')) return
            while (true) {
                parseValue(depth + 1)
                skipWhitespace()
                if (consume(']')) return
                expect(',')
            }
        }

        private fun parseString(): String {
            expect('"')
            val decoded = StringBuilder()
            while (offset < source.length) {
                val current = source[offset++]
                when {
                    current == '"' -> return decoded.toString()
                    current == '\\' -> {
                        if (offset >= source.length) fail("Niepełna sekwencja ucieczki JSON.")
                        when (val escaped = source[offset++]) {
                            '"' -> decoded.append('"')
                            '\\' -> decoded.append('\\')
                            '/' -> decoded.append('/')
                            'b' -> decoded.append('\b')
                            'f' -> decoded.append('\u000c')
                            'n' -> decoded.append('\n')
                            'r' -> decoded.append('\r')
                            't' -> decoded.append('\t')
                            'u' -> {
                                if (offset + 4 > source.length) fail("Niepełna sekwencja Unicode JSON.")
                                val hex = source.substring(offset, offset + 4)
                                if (!HEX.matches(hex)) fail("Nieprawidłowa sekwencja Unicode JSON.")
                                decoded.append(hex.toInt(16).toChar())
                                offset += 4
                            }
                            else -> fail("Nieznana sekwencja ucieczki JSON: $escaped.")
                        }
                    }
                    current.code < 0x20 -> fail("Niedozwolony znak sterujący w tekście JSON.")
                    else -> decoded.append(current)
                }
            }
            fail("Niezamknięty tekst JSON.")
        }

        private fun parsePrimitive() {
            val start = offset
            while (offset < source.length) {
                val current = source[offset]
                if (isWhitespace(current) || current == ',' || current == ']' ||
                    current == '}' || current == '{' || current == '[' ||
                    current == ':' || current == '"'
                ) break
                offset++
            }
            if (offset == start) fail("Brak wartości JSON.")
            val token = source.substring(start, offset)
            if (token != "true" && token != "false" && token != "null" &&
                !JSON_NUMBER.matches(token)
            ) {
                fail("Nieprawidłowa wartość pierwotna JSON.")
            }
        }

        private fun skipWhitespace() {
            while (offset < source.length && isWhitespace(source[offset])) offset++
        }

        private fun isWhitespace(value: Char): Boolean =
            value == ' ' || value == '\t' || value == '\r' || value == '\n'

        private fun peek(): Char? = source.getOrNull(offset)

        private fun consume(expected: Char): Boolean {
            if (peek() != expected) return false
            offset++
            return true
        }

        private fun expect(expected: Char) {
            if (!consume(expected)) fail("Nieprawidłowa składnia JSON; oczekiwano '$expected'.")
        }

        private fun fail(message: String): Nothing =
            throw ModelManifestException(message)

        companion object {
            private const val MAX_NESTING_DEPTH = 32
            private val HEX = Regex("^[0-9a-fA-F]{4}$")
            private val JSON_NUMBER =
                Regex("^-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?$")
        }
    }
}
