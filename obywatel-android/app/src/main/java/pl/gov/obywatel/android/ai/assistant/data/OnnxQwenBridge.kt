// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import ai.onnxruntime.*
import pl.gov.obywatel.android.QnnHtp
import pl.gov.obywatel.android.QnnProbe
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.LongBuffer
import java.util.concurrent.CancellationException

/** ONNX decoder for the pinned Qwen INT8 exports. Only the matching GGUF
 * vocabulary and chat template are loaded by llama.cpp, never its weights. */
internal class OnnxQwenBridge(private val vocabulary: String, private val backend: String,
    private val cacheDir: File, private val benchmark: Boolean) : LlamaBridge {
    private val tokenizer = LlamaJniBridge
    private val env = OrtEnvironment.getEnvironment()
    private var session: OrtSession? = null
    private var cache: OrtSession.Result? = null
    private var probe: QnnProbe? = null
    private var accelerated = false
    private lateinit var cpuSession: () -> OrtSession
    private var threads = 1
    private var position = 0
    private var input = IntArray(0)
    private var offset = 0
    private var cacheInputs = emptyMap<String, LongArray>()
    @Volatile private var stopped = false

    override fun create(contextTokens: Int, threads: Int): Long {
        this.threads = threads
        return tokenizer.create(contextTokens, threads).also {
            try { tokenizer.vocabularyOnly(it) }
            catch (e: Throwable) { tokenizer.close(it); throw e }
        }
    }

    override fun load(handle: Long, path: ByteArray) {
        val file = File(String(path, Charsets.UTF_8))
        tokenizer.load(handle, File(file.parentFile, vocabulary).absolutePath.toByteArray())
        fun open(htp: Boolean) = OrtSession.SessionOptions().use { options ->
            if (htp) {
                QnnHtp.register(options, backend)
                probe = QnnProbe(cacheDir)
                probe?.start(options)
            }
            options.setIntraOpNumThreads(threads)
            options.setInterOpNumThreads(1)
            options.setMemoryPatternOptimization(false)
            options.setCPUArenaAllocator(false)
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.NO_OPT)
            env.createSession(file.absolutePath, options)
        }
        val model = if (backend in QnnHtp.backends) {
            try {
                require(QnnHtp.available())
                open(true).also { accelerated = true }
            } catch (e: Exception) {
                probe?.close(); probe = null
                if (benchmark || !QnnHtp.retryable(e)) throw e
                open(false)
            }
        } else open(false)
        cpuSession = { open(false) }
        session = model
        cacheInputs = model.inputInfo.filterKeys { it.startsWith("past_key_values.") }.mapValues { (_, node) ->
            val info = node.info as TensorInfo
            val shape = info.shape
            require(info.type == OnnxJavaType.FLOAT && shape.size == 4)
            require(shape[1] in 1L..32L && shape[3] in 1L..256L)
            longArrayOf(1, shape[1], 0, shape[3])
        }
        require(cacheInputs.isNotEmpty() && "logits" in model.outputNames)
    }

    override fun prepare(handle: Long, roles: Array<String>, contents: Array<ByteArray>,
                         maxOutputTokens: Int, temperature: Float, topP: Float): Int {
        val count = tokenizer.prepare(handle, roles, contents, maxOutputTokens, temperature, topP)
        input = tokenizer.inputIds(handle)
        require(count == input.size && count + maxOutputTokens <= 2048)
        return count
    }

    private fun evaluate(ids: IntArray): Int {
        val model = checkNotNull(session)
        val owned = mutableListOf<OnnxTensor>()
        val inputs = mutableMapOf<String, OnnxTensor>()
        fun tensor(name: String, data: LongArray) {
            val value = OnnxTensor.createTensor(env, LongBuffer.wrap(data), longArrayOf(1, data.size.toLong()))
            owned.add(value)
            inputs[name] = value
        }
        try {
            tensor("input_ids", LongArray(ids.size) { ids[it].toLong() })
            tensor("attention_mask", LongArray(position + ids.size) { 1L })
            if ("position_ids" in model.inputNames)
                tensor("position_ids", LongArray(ids.size) { position.toLong() + it })
            val prior = cache
            for ((name, shape) in cacheInputs) {
                inputs[name] = if (prior == null) {
                    val empty = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder()).asFloatBuffer()
                    OnnxTensor.createTensor(env, empty, shape).also { owned.add(it) }
                } else prior.get(name.replaceFirst("past_key_values.", "present.")).get() as OnnxTensor
            }
            val result = try {
                val evaluated = model.run(inputs)
                try {
                    probe?.verify(model)
                    evaluated
                } catch (e: Exception) {
                    evaluated.close()
                    throw e
                } finally {
                    probe?.close()
                    probe = null
                }
            } catch (e: Exception) {
                // A failed initial prompt can be retried without replaying emitted tokens.
                if (benchmark || !accelerated || prior != null || stopped || !QnnHtp.retryable(e)) throw e
                accelerated = false
                session = null
                model.close()
                probe?.close(); probe = null
                val cpu = cpuSession()
                session = cpu
                cpu.run(inputs)
            }
            cache = result
            prior?.close()
            position += ids.size
            val logits = result.get("logits").get() as OnnxTensor
            val width = logits.info.shape.last().toInt()
            val scores = logits.floatBuffer
            require(width in 151646..160000 && scores.limit() >= width)
            val start = scores.limit() - width
            var best = -1
            var score = Float.NEGATIVE_INFINITY
            for (id in 0 until minOf(width, 151646)) {
                val value = scores.get(start + id)
                if (value > score) { score = value; best = id }
            }
            check(best >= 0)
            return best
        } finally { owned.forEach { it.close() } }
    }

    override fun next(handle: Long): ByteArray? {
        var token: Int
        do {
            if (stopped) throw CancellationException()
            // Bound temporary logits to eight rows even for long prompts.
            val end = minOf(offset + 8, input.size)
            token = evaluate(input.copyOfRange(offset, end))
            offset = end
        } while (offset < input.size)
        if (stopped) throw CancellationException()
        input = intArrayOf(token)
        offset = 0
        return tokenizer.piece(handle, token)
    }

    override fun cancel(handle: Long) {
        stopped = true
        tokenizer.cancel(handle)
    }

    override fun close(handle: Long) {
        try { cache?.close() } finally {
            try { session?.close() } finally { probe?.close(); tokenizer.close(handle) }
        }
    }
}
