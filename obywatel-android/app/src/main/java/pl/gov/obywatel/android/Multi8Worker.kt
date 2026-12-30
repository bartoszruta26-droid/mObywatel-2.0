// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.Service
import android.content.*
import android.os.*
import kotlinx.coroutines.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val SYNTH = IBinder.FIRST_CALL_TRANSACTION
private const val TOKEN = "pl.gov.obywatel.android.Multi8Worker"

// Driver aborts cannot be caught by Kotlin. Never load the GGUF engine in the UI process.
class Multi8CpuWorker : Multi8Worker()

open class Multi8Worker : Service() {
    // Keep JNI off Binder pool stacks and use one thread for the engine's lifetime.
    private val synthesis = java.util.concurrent.Executors.newSingleThreadExecutor { task ->
        Thread(null, task, "Multi8-synthesis", 8L * 1024 * 1024)
    }
    private var engine: Multi8Native? = null
    private val binder = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code != SYNTH || reply == null) return super.onTransact(code,data,reply,flags)
            data.enforceInterface(TOKEN)
            check(Binder.getCallingUid()==android.os.Process.myUid())
            try {
                checkNotNull(data.readFileDescriptor()).use { fd ->
                    val cpu = data.readInt()!=0
                    val sid = data.readInt()
                    val ids = checkNotNull(data.createLongArray())
                    val scales = checkNotNull(data.createFloatArray())
                    val mix = data.createDoubleArray()
                    check(cpu == (this@Multi8Worker is Multi8CpuWorker))
                    val pcm = synthesis.submit<FloatArray> {
                        val model = engine ?: Multi8Native(File(noBackupFilesDir,"multi8-pl-v1/"+Multi8Native.NAME))
                            .also { engine=it }
                        model.speak(ids,sid,scales,mix,cpu)
                    }.get()
                    check(pcm.size in 1..262144 && pcm.all { it.isFinite() })
                    val block=ByteBuffer.allocate(pcm.size*4).order(ByteOrder.LITTLE_ENDIAN)
                    block.asFloatBuffer().put(pcm)
                    ParcelFileDescriptor.AutoCloseOutputStream(fd).use { it.write(block.array()) }
                    reply.writeNoException()
                    reply.writeInt(pcm.size)
                }
            } catch (e: Throwable) {
                android.util.Log.e("Multi8Worker","Synteza GGUF",e)
                val failure = (e as? java.util.concurrent.ExecutionException)?.cause ?: e
                reply.writeException(IllegalStateException(failure.message?.take(200) ?: failure.javaClass.simpleName))
            }
            return true
        }
    }
    override fun onBind(intent: Intent): IBinder = binder
    override fun onDestroy() {
        synthesis.execute { engine?.close(); engine=null }
        synthesis.shutdown()
        super.onDestroy()
    }
}

internal class Multi8Client(private val app: Context) : AutoCloseable {
    private class Link(val cpu: Boolean) : ServiceConnection {
        @Volatile var disconnected = false
        val ready=CompletableDeferred<IBinder>()
        override fun onServiceConnected(name: ComponentName, binder: IBinder) { ready.complete(binder) }
        override fun onServiceDisconnected(name: ComponentName) { disconnected=true; ready.completeExceptionally(DeadObjectException()) }
        override fun onBindingDied(name: ComponentName) { onServiceDisconnected(name) }
        override fun onNullBinding(name: ComponentName) { onServiceDisconnected(name) }
    }
    private var link: Link?=null
    private suspend fun call(cpu:Boolean, ids:LongArray, sid:Int, scales:FloatArray, mix:DoubleArray?): FloatArray {
        if (link?.let { it.disconnected || it.cpu != cpu } == true) close()
        val service = if (cpu) Multi8CpuWorker::class.java else Multi8Worker::class.java
        val connection=link ?: Link(cpu).also {
            check(app.bindService(Intent(app,service),it,Context.BIND_AUTO_CREATE))
            link=it
        }
        val binder=withTimeoutOrNull(15000){connection.ready.await()} ?: error("Brak połączenia z procesem GGUF")
        if (connection.disconnected || !binder.isBinderAlive) throw DeadObjectException()
        val temp=File.createTempFile("multi8-", ".pcm",app.cacheDir)
        val data=Parcel.obtain()
        val reply=Parcel.obtain()
        try {
            ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_WRITE_ONLY).use {
                data.writeInterfaceToken(TOKEN)
                data.writeFileDescriptor(it.fileDescriptor)
                data.writeInt(if(cpu)1 else 0)
                data.writeInt(sid)
                data.writeLongArray(ids)
                data.writeFloatArray(scales)
                data.writeDoubleArray(mix)
                check(binder.transact(SYNTH,data,reply,0))
                reply.readException()
            }
            val n=reply.readInt()
            check(n in 1..262144 && temp.length()==n*4L)
            val samples=ByteBuffer.wrap(temp.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            return FloatArray(n).also { samples.get(it); check(it.hasReaderSignal()) }
        } finally { data.recycle();reply.recycle();temp.delete() }
    }
    private fun exitInfo(cpu: Boolean, since: Long): String {
        if (Build.VERSION.SDK_INT < 30) return ""
        val process = app.packageName + if (cpu) ":multi8cpu" else ":multi8"
        return runCatching {
            val manager = app.getSystemService(android.app.ActivityManager::class.java)
            val exit = manager?.getHistoricalProcessExitReasons(app.packageName,0,16)
                ?.firstOrNull { it.processName == process && it.timestamp >= since } ?: return@runCatching ""
            " • Android reason=${exit.reason}, status=${exit.status}, PSS=${exit.pss} KiB"
        }.getOrDefault("")
    }

    suspend fun speak(ids:LongArray,sid:Int,scales:FloatArray,mix:DoubleArray?) = withContext(Dispatchers.IO) {
        val p=app.getSharedPreferences(STOCK,0)
        suspend fun attempt(cpu:Boolean):FloatArray {
            val started = System.currentTimeMillis()
            try {
                ensureActive()
                return call(cpu,ids,sid,scales,mix)
            }
            catch(e:CancellationException){throw e}
            catch(e:Exception){
                close()
                ensureActive()
                if (e is DeadObjectException) delay(300)
                val detail = if (e is DeadObjectException)
                    "utracono proces syntezy" + exitInfo(cpu,started)
                else e.message.orEmpty().take(120)
                val reason="GGUF "+(if(cpu)"CPU" else "Vulkan")+" • "+e.javaClass.simpleName+
                    " • "+detail
                android.util.Log.e("Multi8",reason,e)
                p.edit().putString("ggufDebug",reason)
                    .putString(if(cpu) "ggufCpuError" else "ggufVulkanError",reason).apply()
                throw IllegalStateException(reason,e)
            }
        }
        if(!p.getBoolean("ggufCpu",false)) {
            try { return@withContext attempt(false) to "GGUF • Vulkan" }
            catch(e:CancellationException){throw e}
            catch(e:IllegalStateException){p.edit().putBoolean("ggufCpu",true).apply()}
        }
        val pcm = try { attempt(true) } catch (e: IllegalStateException) {
            if (e.cause !is DeadObjectException) throw e
            // One fresh CPU binding after worker death. Never loop on a crashing model.
            attempt(true)
        }
        pcm to "GGUF • CPU po błędzie Vulkan"
    }
    override fun close() {
        link?.let { runCatching { app.unbindService(it) } }
        link=null
    }
}
