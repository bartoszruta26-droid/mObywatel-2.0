// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.Service
import android.content.*
import android.os.*
import java.io.File
import kotlinx.coroutines.*

private const val START_TEST = 1
private const val UPDATE = 2
private const val SUCCESS = 3
private const val FAILED = 4
private const val STOP_TEST = 5

// The service owns only disposable probe sessions. Playback stays in the UI process.
class VoiceProbeService : Service() {
    private val worker = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var running = false
    private var remote = false
    private fun stopWorker() {
        if (running && remote) android.os.Process.killProcess(android.os.Process.myPid())
    }

    private val endpoint by lazy {
        Messenger(Handler(Looper.getMainLooper()) { message ->
            if (message.what == STOP_TEST) {
                stopWorker()
                return@Handler true
            }
            if (message.what != START_TEST || running) return@Handler false
            val args = message.data
            val reply = message.replyTo
            remote = args.getInt("pid") != android.os.Process.myPid()
            running = true
            val prefs = args.getBundle("prefs") ?: Bundle()
            LocalPolishVoice.probeSettings = prefs
            fun send(kind: Int, text: String) {
                val packet = Message.obtain(null, kind)
                packet.data = Bundle().apply {
                    putString("message", text.take(6000))
                    if (kind == SUCCESS) putBundle("prefs", prefs)
                }
                reply.send(packet)
            }
            worker.launch {
                try {
                    check(remote) { "Test wymaga osobnego procesu" }
                    val name = requireNotNull(args.getString("file"))
                    require(name == File(name).name && name.startsWith("test-tts-") && name.endsWith(".wav"))
                    val style = ReaderStyle(slot = args.getInt("slot"), threads = args.getInt("threads"),
                        emotion = args.getFloat("emotion"), backend = requireNotNull(args.getString("backend")))
                    LocalPolishVoice.Session().use { session ->
                        LocalPolishVoice.render(this@VoiceProbeService, requireNotNull(args.getString("text")),
                            File(cacheDir, name), session, requireNotNull(args.getString("lang")),
                            requireNotNull(args.getString("graph")), style, null) { send(UPDATE, it) }
                    }
                    withContext(Dispatchers.Main) { running = false; send(SUCCESS, LocalPolishVoice.diagnostic.value) }
                } catch (e: CancellationException) { throw e }
                catch (e: Throwable) {
                    withContext(Dispatchers.Main) {
                        running = false
                        runCatching { send(FAILED, e.javaClass.simpleName + " • " + e.message.orEmpty().take(400)) }
                    }
                }
            }
            true
        })
    }

    override fun onBind(intent: Intent): IBinder = endpoint.binder
    override fun onUnbind(intent: Intent): Boolean { stopWorker(); return false }
    override fun onDestroy() { worker.cancel(); super.onDestroy() }
}

internal suspend fun Context.externalVoiceProbe(file: File, sentence: String, language: String, graph: String,
                                               style: ReaderStyle, progress: (String) -> Unit) {
    val result = CompletableDeferred<Unit>()
    val prefs = getSharedPreferences("reader_voice", 0)
    val profile = Bundle().apply {
        putBoolean("operator_profiling", prefs.getBoolean("operator_profiling", true))
        prefs.all.forEach { (k, v) -> if (k.startsWith("race-v4-") && v is String) putString(k, v) }
    }
    var endpoint: Messenger? = null
    var accepting = true
    val callback = Messenger(Handler(Looper.getMainLooper()) { msg ->
        if (!accepting || result.isCompleted) return@Handler true
        val text = msg.data.getString("message").orEmpty()
        when (msg.what) {
            UPDATE -> progress(text)
            SUCCESS -> {
                val changes = msg.data.getBundle("prefs")
                if (changes != null) {
                    val editor = prefs.edit()
                    for (key in changes.keySet()) if (key.startsWith("race-v4-") &&
                        changes.getString(key) != profile.getString(key)) editor.putString(key, changes.getString(key))
                    editor.apply()
                }
                LocalPolishVoice.diagnostic.value = text
                result.complete(Unit)
            }
            FAILED -> result.completeExceptionally(IllegalStateException(text))
        }
        true
    })
    val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            if (!accepting || result.isCompleted) return
            val remote = Messenger(binder)
            endpoint = remote
            try {
                remote.send(Message.obtain(null, START_TEST).apply {
                    replyTo = callback
                    data = Bundle().apply {
                        putInt("pid", android.os.Process.myPid())
                        putString("file", file.name)
                        putString("text", sentence)
                        putString("lang", language)
                        putString("graph", graph)
                        putString("backend", style.backend)
                        putInt("slot", style.slot)
                        putInt("threads", style.threads)
                        putFloat("emotion", style.emotion)
                        putBundle("prefs", profile)
                    }
                })
            } catch (e: RemoteException) { result.completeExceptionally(e) }
        }
        override fun onServiceDisconnected(name: ComponentName) {
            result.completeExceptionally(IllegalStateException("Android zatrzymał proces testu. Sprawdź wolny RAM."))
        }
        override fun onBindingDied(name: ComponentName) = onServiceDisconnected(name)
        override fun onNullBinding(name: ComponentName) = onServiceDisconnected(name)
    }
    check(bindService(Intent(this, VoiceProbeService::class.java), connection, Context.BIND_AUTO_CREATE))
    try { result.await() }
    finally {
        accepting = false
        if (!result.isCompleted) runCatching { endpoint?.send(Message.obtain(null, STOP_TEST)) }
        unbindService(connection)
    }
}
