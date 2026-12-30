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
class Multi8Worker : Service() {
    private val lock = Any()
    private var engine: Multi8Native? = null
    private var closed = false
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
                    val pcm = synchronized(lock) {
                        check(!closed)
                        val model = engine ?: Multi8Native(File(noBackupFilesDir,"multi8-pl-v1/"+Multi8Native.NAME))
                            .also { engine=it }
                        model.speak(ids,sid,scales,mix,cpu)
                    }
                    check(pcm.size in 1..262144 && pcm.all { it.isFinite() })
                    val block=ByteBuffer.allocate(pcm.size*4).order(ByteOrder.LITTLE_ENDIAN)
                    block.asFloatBuffer().put(pcm)
                    ParcelFileDescriptor.AutoCloseOutputStream(fd).use { it.write(block.array()) }
                    reply.writeNoException()
                    reply.writeInt(pcm.size)
                }
            } catch (e: Throwable) {
                android.util.Log.e("Multi8Worker","Synteza GGUF",e)
                reply.writeException(IllegalStateException(e.message?.take(200) ?: e.javaClass.simpleName))
            }
            return true
        }
    }
    override fun onBind(intent: Intent): IBinder = binder
    override fun onDestroy() {
        Thread { synchronized(lock) { closed=true; engine?.close(); engine=null } }.start()
        super.onDestroy()
    }
}

internal class Multi8Client(private val app: Context) : AutoCloseable {
    private class Link : ServiceConnection {
        val ready=CompletableDeferred<IBinder>()
        override fun onServiceConnected(name: ComponentName, binder: IBinder) { ready.complete(binder) }
        override fun onServiceDisconnected(name: ComponentName) { ready.completeExceptionally(DeadObjectException()) }
        override fun onBindingDied(name: ComponentName) { onServiceDisconnected(name) }
        override fun onNullBinding(name: ComponentName) { onServiceDisconnected(name) }
    }
    private var link: Link?=null
    private suspend fun call(cpu:Boolean, ids:LongArray, sid:Int, scales:FloatArray, mix:DoubleArray?): FloatArray {
        val connection=link ?: Link().also {
            check(app.bindService(Intent(app,Multi8Worker::class.java),it,Context.BIND_AUTO_CREATE))
            link=it
        }
        val binder=withTimeoutOrNull(15000){connection.ready.await()} ?: error("Brak połączenia z procesem GGUF")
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
    suspend fun speak(ids:LongArray,sid:Int,scales:FloatArray,mix:DoubleArray?) = withContext(Dispatchers.IO) {
        val p=app.getSharedPreferences(STOCK,0)
        suspend fun attempt(cpu:Boolean):FloatArray {
            try { return call(cpu,ids,sid,scales,mix) }
            catch(e:CancellationException){throw e}
            catch(e:Exception){
                close()
                ensureActive()
                val reason="GGUF "+(if(cpu)"CPU" else "Vulkan")+" • "+e.javaClass.simpleName+
                    " • "+e.message.orEmpty().take(120)
                android.util.Log.e("Multi8",reason,e)
                p.edit().putString("ggufDebug",reason).apply()
                throw IllegalStateException(reason,e)
            }
        }
        if(!p.getBoolean("ggufCpu",false)) {
            try { return@withContext attempt(false) to "GGUF • Vulkan" }
            catch(e:CancellationException){throw e}
            catch(e:IllegalStateException){p.edit().putBoolean("ggufCpu",true).apply()}
        }
        attempt(true) to "GGUF • CPU po błędzie Vulkan"
    }
    override fun close() {
        link?.let { runCatching { app.unbindService(it) } }
        link=null
    }
}
