// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

/** Restricted v1 JSON decoder: two object levels, ASCII wire values, no coercion. */
internal object BridgeWireCodec {
    private val identity = setOf("protocolVersion", "requestId", "sessionId", "operationKey", "target", "command")
    private val requestFields = identity + setOf("issuedAtMs", "expiresAtMs", "arguments")
    private val receiptFields = identity + setOf("completedAtMs", "result")

    /** Static protocol metadata only: it is not discovery of an installed or connected device. */
    fun matchesLocalManifest(bytes: ByteArray): Boolean = invalidAsNull {
        decode(bytes) == mapOf(
            "protocolVersion" to "1.0", "target" to "mobywatel", "profile" to "LOCAL_MODEL",
            "transport" to "NONE", "capabilities" to mapOf(
                "health" to "MODEL_ONLY", "capabilities" to "MODEL_ONLY")
        )
    } ?: false

    fun decodeRequest(bytes: ByteArray, nowMs: Long): BridgeRequest? = invalidAsNull {
        val v = decode(bytes)
        require(v.keys == requestFields)
        require((v["arguments"] as? Map<*, *>)?.isEmpty() == true)
        BridgeRequest(v.string("protocolVersion"), v.string("requestId"), v.string("sessionId"),
            v.string("operationKey"), v.string("target"), v.string("command"),
            v.number("issuedAtMs"), v.number("expiresAtMs"), emptyMap()).also {
            require(it.isValidAt(nowMs))
        }
    }

    /** Current local-model receipt; neither correlation nor freshness authenticates the peer. */
    fun decodeLiveReceipt(bytes: ByteArray, request: BridgeRequest, nowMs: Long): BridgeReceipt? =
        decodeReceipt(bytes, request, nowMs)?.takeIf { it.matchesLive(request, nowMs) }

    /** Historical decoding for audit only. */
    fun decodeReceipt(bytes: ByteArray, request: BridgeRequest, nowMs: Long): BridgeReceipt? = invalidAsNull {
        val v = decode(bytes)
        require(v.keys == receiptFields)
        val result = v["result"] as? Map<*, *> ?: throw IllegalArgumentException()
        val typed = when (result["kind"]) {
            "health" -> BridgeResult.Health.also { require(result.keys == setOf("kind")) }
            "capabilities" -> BridgeResult.Capabilities.also { require(result.keys == setOf("kind")) }
            "error" -> {
                require(result.keys == setOf("kind", "code"))
                BridgeResult.Failure(BridgeError.valueOf(result["code"] as? String ?: throw IllegalArgumentException()))
            }
            else -> throw IllegalArgumentException()
        }
        BridgeReceipt(v.string("protocolVersion"), v.string("requestId"), v.string("sessionId"),
            v.string("operationKey"), v.string("target"), v.string("command"),
            v.number("completedAtMs"), typed).also { require(it.matches(request, nowMs)) }
    }

    private inline fun <T> invalidAsNull(block: () -> T): T? = try {
        block()
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun Map<String, Any>.string(key: String) = this[key] as? String ?: throw IllegalArgumentException()
    private fun Map<String, Any>.number(key: String) = this[key] as? Long ?: throw IllegalArgumentException()

    private fun decode(bytes: ByteArray): Map<String, Any> {
        // Every valid v1 identifier, property and enum is ASCII; non-ASCII wire values are invalid.
        require(bytes.size in 1..4096 && bytes.all { it >= 0 })
        return Parser(bytes.toString(Charsets.US_ASCII)).parse()
    }

    private class Parser(private val source: String) {
        private var position = 0
        private fun peek(): Char? = source.getOrNull(position)
        private fun next(): Char = peek()?.also { position++ } ?: throw IllegalArgumentException()
        private fun ws() { while (peek() in listOf(' ', '\t', '\r', '\n')) position++ }
        private fun take(c: Char): Boolean { ws(); if (peek() != c) return false; position++; return true }
        private fun expect(c: Char) { require(take(c)) }
        fun parse(): Map<String, Any> = objectAt(1).also { ws(); require(position == source.length) }

        private fun objectAt(depth: Int): Map<String, Any> {
            require(depth <= 2)
            expect('{')
            val result = linkedMapOf<String, Any>()
            if (take('}')) return result
            do {
                ws()
                val key = string()
                require(!result.containsKey(key))
                expect(':')
                ws()
                result[key] = when (peek()) {
                    '"' -> string()
                    '{' -> objectAt(depth + 1)
                    '-', in '0'..'9' -> integer()
                    else -> throw IllegalArgumentException()
                }
            } while (take(','))
            expect('}')
            return result
        }

        private fun integer(): Long {
            val start = position
            if (peek() == '-') position++
            val first = next()
            require(first in '0'..'9')
            if (first != '0') while (peek()?.let { it in '0'..'9' } == true) position++
            return source.substring(start, position).toLongOrNull() ?: throw IllegalArgumentException()
        }

        private fun string(): String {
            require(next() == '"')
            return buildString {
                while (true) {
                    val c = next()
                    if (c == '"') break
                    if (c != '\\') {
                        require(c.code >= 0x20 && c.code < 0x7f)
                        append(c)
                    } else when (val escaped = next()) {
                        '"', '\\', '/' -> append(escaped)
                        'b' -> append('\b')
                        'f' -> append('\u000c')
                        'n' -> append('\n')
                        'r' -> append('\r')
                        't' -> append('\t')
                        'u' -> {
                            var code = 0
                            repeat(4) { code = code * 16 + (next().digitToIntOrNull(16) ?: throw IllegalArgumentException()) }
                            require(code < 0x7f)
                            append(code.toChar())
                        }
                        else -> throw IllegalArgumentException()
                    }
                }
            }
        }
    }
}
