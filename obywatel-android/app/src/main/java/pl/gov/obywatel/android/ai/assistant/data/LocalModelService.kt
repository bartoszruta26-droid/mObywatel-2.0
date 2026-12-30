// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android.ai.assistant.data

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.*
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val DESCRIPTOR = "pl.gov.obywatel.android.LocalModel"
private const val CREATE = IBinder.FIRST_CALL_TRANSACTION
private const val LOAD = CREATE + 1
private const val CONTEXT = CREATE + 2
private const val PREPARE = CREATE + 3
private const val NEXT = CREATE + 4
private const val CANCEL = CREATE + 5
private const val CLOSE = CREATE + 6

/** One private session. File verification and user preferences stay in the application process. */
class LocalModelService : Service() {
    private data class Session(val engine: LlamaBridge, val id: Long)
    @Volatile private var session: Session? = null
    private val gate = Any()

    private val endpoint = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code !in CREATE..CLOSE) return super.onTransact(code, data, reply, flags)
            check(Binder.getCallingUid() == android.os.Process.myUid())
            data.enforceInterface(DESCRIPTOR)
            val id = data.readLong()
            // Cancellation cannot wait behind model loading or decoding.
            if (code == CANCEL) {
                session?.takeIf { it.id == id }?.engine?.cancel(id)
                return true
            }
            val out = requireNotNull(reply)
            synchronized(gate) {
                try {
                    execute(code, id, data, out)
                } catch (_: OutOfMemoryError) {
                    out.setDataPosition(0)
                    out.writeInt(2)
                } catch (_: LinkageError) {
                    out.setDataPosition(0)
                    out.writeInt(3)
                } catch (e: Exception) {
                    out.setDataPosition(0)
                    out.writeInt(if (code != LOAD) 1 else ggufLoadCode(e.message))
                }
            }
            return true
        }
    }

    private fun execute(code: Int, id: Long, data: Parcel, out: Parcel) {
        out.writeInt(0)
        if (code == CREATE) {
            check(session == null)
            val tokens = data.readInt()
            val workers = data.readInt()
            val vocabulary = data.readString()
            val engine = if (vocabulary != null) {
                require(File(vocabulary).name == vocabulary && vocabulary.endsWith(".gguf"))
                OnnxQwenBridge(vocabulary, data.readString() ?: "CPU", cacheDir, data.readInt() == 1)
            } else ConfiguredGgufBridge(data.readInt() != 0, data.readInt(), data.readInt(),
                data.readInt() != 0, data.readInt() != 0, {}, data.readInt(), data.readInt() != 0,
                pagedBatch = data.readInt(), fixedWindow = data.readInt() != 0, reducePrompt = data.readInt() != 0)
            val handle = engine.create(tokens, workers)
            session = Session(engine, handle)
            out.writeLong(handle)
            return
        }
        val engine = checkNotNull(session?.takeIf { it.id == id }).engine
        when (code) {
            LOAD -> {
                val path = requireNotNull(data.createByteArray())
                val file = File(String(path, Charsets.UTF_8))
                require(file.canonicalFile == file && file.parentFile?.parentFile == noBackupFilesDir.canonicalFile)
                engine.load(id, path)
            }
            CONTEXT -> out.writeInt(engine.activeContext(id, data.readInt()))
            PREPARE -> {
                val roles = requireNotNull(data.createStringArray())
                require(roles.size in 1..64)
                val contents = Array(roles.size) { requireNotNull(data.createByteArray()) }
                out.writeInt(engine.prepare(id, Array(roles.size) { requireNotNull(roles[it]) }, contents, data.readInt(), data.readFloat(), data.readFloat()))
                out.writeString(pl.gov.obywatel.android.processMemoryLabel())
            }
            NEXT -> out.writeByteArray(engine.next(id))
            CLOSE -> {
                session = null
                engine.close(id)
            }
        }
    }

    override fun onBind(intent: Intent): IBinder = endpoint

    override fun onDestroy() {
        val abandoned = session
        if (abandoned != null) {
            Thread {
                abandoned.engine.cancel(abandoned.id)
                synchronized(gate) {
                    if (session === abandoned) {
                        session = null
                        abandoned.engine.close(abandoned.id)
                    }
                }
            }.start()
        }
        super.onDestroy()
    }
}

internal class RemoteModelBridge(
    private val context: Context, private val vocabulary: String?,
    private val map: Boolean, private val bits: Int, private val layers: Int,
    private val distill: Boolean, private val chatML: Boolean, private val mode: Int,
    val adaptiveOutput: Boolean, private val report: (String) -> Unit,
    private val pagedBatch: Int, private val fixedWindow: Boolean,
    private val onWindow: ((Int) -> Unit)?, private val onPrepared: ((String) -> Unit)?,
    private val onnxBackend: String = "CPU", private val benchmark: Boolean = false,
    private val retryableLoad: () -> Unit = {}
) : LlamaBridge {
    private val ready = CountDownLatch(1)
    @Volatile private var remote: IBinder? = null
    private var bound = false
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            if (ready.count != 0L) remote = service
            ready.countDown()
        }
        override fun onServiceDisconnected(name: ComponentName) {
            remote = null
            ready.countDown()
        }
        override fun onBindingDied(name: ComponentName) = onServiceDisconnected(name)
        override fun onNullBinding(name: ComponentName) = onServiceDisconnected(name)
    }

    private fun unbind() {
        if (bound) {
            bound = false
            context.unbindService(connection)
        }
        remote = null
    }

    private fun <T> call(code: Int, id: Long, write: (Parcel) -> Unit = {}, read: (Parcel) -> T): T {
        val input = Parcel.obtain()
        val output = Parcel.obtain()
        try {
            val binder = remote ?: throw DeadObjectException()
            input.writeInterfaceToken(DESCRIPTOR)
            input.writeLong(id)
            write(input)
            check(binder.transact(code, input, output, 0))
            val error = output.readInt()
            if (error != 0) {
                if (code == LOAD && vocabulary == null && retryGgufLoad(error)) retryableLoad()
                report(when {
                    error == 4 -> "Silnik nie załadował wag GGUF ($layers warstw GPU, mmap=$map)."
                    error == 5 -> "Wybrane okno przekracza limit modelu GGUF. Wybierz krótszy kontekst."
                    error == 6 -> "Wagi GGUF załadowane. Nie udało się utworzyć kontekstu ($bits bit, GPU: $layers)."
                    error == 7 -> "Silnik nie obsługuje architektury tego modelu."
                    error == 8 -> "Urządzenie Vulkan jest niedostępne."
                    error == 2 -> "Brak pamięci silnika. Wybierz mniejszy model lub krótszy kontekst."
                    error == 3 -> "Biblioteka silnika jest niedostępna na tym urządzeniu."
                    code == LOAD -> "Nie udało się załadować wag lub utworzyć kontekstu."
                    code == PREPARE -> "Błąd szablonu albo za długi kontekst."
                    else -> "Błąd lokalnego silnika modelu."
                })
                throw IllegalStateException("Model service error $error")
            }
            return read(output)
        } catch (e: RemoteException) {
            if (code != CLOSE) report("Utracono połączenie z procesem modelu. Spróbuj trybu CPU lub mniejszego modelu.")
            throw e
        } finally {
            input.recycle()
            output.recycle()
        }
    }

    override fun create(contextTokens: Int, threads: Int): Long {
        check(Looper.myLooper() != Looper.getMainLooper())
        try {
            bound = context.bindService(Intent(context, LocalModelService::class.java), connection, Context.BIND_AUTO_CREATE)
            check(bound && ready.await(12, TimeUnit.SECONDS)) { report("Nie udało się uruchomić procesu modelu."); "Service unavailable" }
            return call(CREATE, 0L, {
                it.writeInt(contextTokens)
                it.writeInt(threads)
                it.writeString(vocabulary)
                if (vocabulary != null) {
                    it.writeString(onnxBackend)
                    it.writeInt(if (benchmark) 1 else 0)
                } else {
                    it.writeInt(if (map) 1 else 0)
                    it.writeInt(bits)
                    it.writeInt(layers)
                    it.writeInt(if (distill) 1 else 0)
                    it.writeInt(if (chatML) 1 else 0)
                    it.writeInt(mode)
                    it.writeInt(if (adaptiveOutput) 1 else 0)
                    it.writeInt(pagedBatch)
                    it.writeInt(if (fixedWindow) 1 else 0)
                    it.writeInt(if (fixedWindow) 1 else 0)
                }
            }) { it.readLong().also { handle -> check(handle != 0L) } }
        } catch (e: Throwable) {
            unbind()
            throw e
        }
    }

    override fun load(handle: Long, path: ByteArray) =
        call(LOAD, handle, { it.writeByteArray(path) }) { Unit }

    override fun activeContext(handle: Long, requested: Int) =
        call(CONTEXT, handle, { it.writeInt(requested) }) { it.readInt().also { size -> onWindow?.invoke(size) } }

    override fun prepare(handle: Long, roles: Array<String>, contents: Array<ByteArray>,
        maxOutputTokens: Int, temperature: Float, topP: Float): Int =
        call(PREPARE, handle, { parcel ->
            require(roles.size == contents.size)
            parcel.writeStringArray(roles)
            contents.forEach { parcel.writeByteArray(it) }
            parcel.writeInt(maxOutputTokens)
            parcel.writeFloat(temperature)
            parcel.writeFloat(topP)
        }) { parcel -> parcel.readInt().also { onPrepared?.invoke(parcel.readString().orEmpty()) } }

    override fun next(handle: Long): ByteArray? = call(NEXT, handle) { it.createByteArray() }

    override fun cancel(handle: Long) {
        val binder = remote ?: return
        val input = Parcel.obtain()
        try {
            input.writeInterfaceToken(DESCRIPTOR)
            input.writeLong(handle)
            binder.transact(CANCEL, input, null, IBinder.FLAG_ONEWAY)
        } catch (_: RemoteException) {
            // A dead model process already stopped the operation.
        } finally { input.recycle() }
    }

    override fun close(handle: Long) {
        try {
            if (remote?.isBinderAlive == true) call(CLOSE, handle) { Unit }
        } catch (_: Exception) {
            // Always release the binding, including after a native crash.
        } finally { unbind() }
    }
}

internal fun ggufLoadCode(message: String?): Int = when (message) {
    "GGUF_WEIGHTS" -> 4
    "GGUF_WINDOW" -> 5
    "GGUF_CONTEXT" -> 6
    "GGUF_ARCH" -> 7
    "GGUF_VULKAN" -> 8
    else -> 1
}

internal fun retryGgufLoad(code: Int): Boolean = code == 4 || code == 6 || code == 8
