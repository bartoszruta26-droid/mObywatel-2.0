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
    external fun vulkanBuilt(): Boolean
    external fun configureMemory(handle: Long, map: Boolean, bits: Int, layers: Int, distill: Boolean, chatML: Boolean, qwenMode: Int, adaptiveOutput: Boolean)
    external fun configurePaging(handle: Long, batch: Int, attempt: Boolean)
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

internal class ConfiguredGgufBridge(private val map: Boolean, private val bits: Int,
    private val layers: Int, private val distill: Boolean, private val chatML: Boolean,
    private val report: (String) -> Unit, private val qwenMode: Int = 0,
    val adaptiveOutput: Boolean = false, private val pagedBatch: Int = 0,
    private val onWindow: ((Int) -> Unit)? = null,
    private val fixedWindow: Boolean = false, private val reducePrompt: Boolean = false,
    private val onPrepared: (() -> Unit)? = null) :
    LlamaBridge by LlamaJniBridge {
    override fun activeContext(handle: Long, requested: Int): Int =
        LlamaJniBridge.activeContext(handle, requested).also {
            check(!fixedWindow || it == requested) { "Unexpected context change" }
            onWindow?.invoke(it)
        }

    override fun load(handle: Long, path: ByteArray) {
        try {
            LlamaJniBridge.configureMemory(handle, map, bits, layers, distill, chatML, qwenMode, adaptiveOutput)
            if (pagedBatch > 0 || fixedWindow) LlamaJniBridge.configurePaging(handle, pagedBatch, fixedWindow)
            LlamaJniBridge.load(handle, path)
        } catch (e: java.util.concurrent.CancellationException) { throw e }
        catch (e: Exception) {
            report("Błąd ładowania wag lub tworzenia kontekstu GGUF. Sprawdź RAM i zgodność modelu.")
            throw e
        }
    }

    override fun prepare(handle: Long, roles: Array<String>, contents: Array<ByteArray>,
        maxOutputTokens: Int, temperature: Float, topP: Float): Int {
        try {
            val result = if (reducePrompt) prepareLongPrompt(roles, contents, maxOutputTokens,
                { r, c, limit -> LlamaJniBridge.prepare(handle, r, c, limit, temperature, topP) },
                {
                    val bytes = java.io.ByteArrayOutputStream()
                    for (i in 0 until 128) {
                        val piece = LlamaJniBridge.next(handle) ?: break
                        bytes.write(piece)
                    }
                    bytes.toByteArray().decodeToString()
                })
            else LlamaJniBridge.prepare(handle, roles, contents, maxOutputTokens, temperature, topP)
            onPrepared?.invoke()
            return result
        } catch (e: java.util.concurrent.CancellationException) { throw e }
        catch (e: Exception) {
            report("Wagi załadowano. Błąd przygotowania rozmowy lub przetwarzania pytania.")
            throw e
        }
    }
}
