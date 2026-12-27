// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

/** Small byte-oriented boundary: a token is not necessarily a complete UTF-8 character. */
internal interface LlamaBridge {
    fun create(contextTokens: Int, threads: Int): Long
    fun load(handle: Long, path: ByteArray)
    fun activeContext(handle: Long, requested: Int): Int = requested
    fun prepare(
        handle: Long, roles: Array<String>, contents: Array<ByteArray>,
        maxOutputTokens: Int, temperature: Float, topP: Float
    ): Int
    fun next(handle: Long): ByteArray?
    /** Nonblocking; it must also interrupt loading and prompt evaluation. */
    fun cancel(handle: Long)
    fun close(handle: Long)
}

/** Loaded lazily by the provider; unsupported ABIs fail without starting a network request. */
internal object LlamaJniBridge : LlamaBridge {
    init { System.loadLibrary("obywatel_llama") }
    external fun configureMemory(handle: Long, map: Boolean, bits: Int)
    external fun vocabularyOnly(handle: Long)
    external fun inputIds(handle: Long): IntArray
    external fun piece(handle: Long, token: Int): ByteArray?
    override external fun create(contextTokens: Int, threads: Int): Long
    override external fun load(handle: Long, path: ByteArray)
    override external fun activeContext(handle: Long, requested: Int): Int
    override external fun prepare(
        handle: Long, roles: Array<String>, contents: Array<ByteArray>,
        maxOutputTokens: Int, temperature: Float, topP: Float
    ): Int
    override external fun next(handle: Long): ByteArray?
    override external fun cancel(handle: Long)
    override external fun close(handle: Long)
}

internal class ConfiguredGgufBridge(private val map: Boolean, private val bits: Int) :
    LlamaBridge by LlamaJniBridge {
    override fun load(handle: Long, path: ByteArray) {
        LlamaJniBridge.configureMemory(handle, map, bits)
        LlamaJniBridge.load(handle, path)
    }
}
