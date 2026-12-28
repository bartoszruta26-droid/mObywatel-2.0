// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.*
import android.content.*
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.*

internal object ReaderControl {
    var pending: ReadingJob? = null
    val status = mutableStateOf("")
    fun send(context: Context, action: String, data: ReadingJob? = null) {
        val intent = Intent(context, ReaderPlaybackService::class.java).setAction(action)
        if (data != null) {
            pending = data
            try { context.startForegroundService(intent) }
            catch (e: Exception) { pending = null; throw e }
        } else if (status.value.isNotEmpty()) context.startService(intent)
    }
}

class ReaderPlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var running: Job? = null
    private var request: ReadingJob? = null
    private var prepared: Pair<String, List<String>>? = null
    private var index = 0
    private var paused = false
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private var focus: AudioFocusRequest? = null
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && !paused && request != null) {
                pauseReading("Pauza • odłączono słuchawki lub urządzenie audio")
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ContextCompat.registerReceiver(this, noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private fun acquireFocus(): Boolean {
        if (focus != null) return true
        lateinit var candidate: AudioFocusRequest
        candidate = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener { change ->
                // Ignore delayed callbacks from a previous reading.
                if (focus === candidate && change < 0) pauseReading("Pauza • przerwa w odtwarzaniu")
            }.build()
        if (audio.requestAudioFocus(candidate) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        focus = candidate
        return true
    }

    private fun releaseAudio() {
        val previous = focus
        focus = null
        if (previous != null) audio.abandonAudioFocusRequest(previous)
        if (wake.isHeld) wake.release()
    }

    private fun pauseReading(label: String) {
        paused = true
        running?.cancel()
        releaseAudio()
        if (request != null) show(label) else stopSelf()
    }

    private val wake by lazy {
        getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
            "obywatel:reader").apply { setReferenceCounted(false) }
    }
    override fun onBind(intent: Intent?) = null

    private fun show(label: String) {
        ReaderControl.status.value = label
        fun button(action: String) = PendingIntent.getService(this, 0,
            Intent(this, ReaderPlaybackService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE)
        val channel = "reader_playback"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, "Lektor AI", NotificationManager.IMPORTANCE_LOW))
        startForeground(7812, Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Lektor AI")
            .setContentText(label).setOnlyAlertOnce(true).setOngoing(true)
            .addAction(0, if (paused) "Wznów" else "Pauza", button(if (paused) "resume" else "pause"))
            .addAction(0, "Zatrzymaj", button("stop")).build())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "play" -> {
                val next = ReaderControl.pending ?: return START_NOT_STICKY
                ReaderControl.pending = null
                request = next
                prepared = null
                index = 0
            }
            "pause" -> {
                pauseReading("Pauza")
                return START_NOT_STICKY
            }
            "next" -> index = minOf(index + 1, prepared?.second?.lastIndex ?: 0)
            "previous" -> index = maxOf(0, index - 1)
            "resume" -> if (!paused && request != null) return START_NOT_STICKY
            else -> { running?.cancel(); request = null; releaseAudio(); stopSelf(); return START_NOT_STICKY }
        }
        val data = request ?: run { stopSelf(); return START_NOT_STICKY }
        if (paused && intent?.action in listOf("next", "previous")) {
            show("Pauza • fragment ${index + 1}")
            return START_NOT_STICKY
        }
        running?.cancel()
        releaseAudio()
        paused = false
        show("Przygotowanie odczytu")
        wake.acquire(600000L)
        running = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val parts = prepared ?: data.prepare()
                ensureActive()
                prepared = parts
                renderSpeech(data, prepared = parts, start = index) { i, total, lang ->
                    ensureActive()
                    index = i
                    if (!acquireFocus()) {
                        pauseReading("Pauza • dźwięk niedostępny")
                        throw CancellationException("Audio focus denied")
                    }
                    wake.acquire(600000L)
                    show("Odczyt $lang • ${i+1}/$total")
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                android.widget.Toast.makeText(this@ReaderPlaybackService,
                    e.message ?: "Błąd odczytu", android.widget.Toast.LENGTH_LONG).show()
            } finally { if (isActive && !paused) { releaseAudio(); stopSelf() } }
        }
        running?.start()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(noisyReceiver)
        scope.cancel()
        releaseAudio()
        ReaderControl.status.value = ""
        super.onDestroy()
    }
}
