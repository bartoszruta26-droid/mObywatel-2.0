// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.*
import android.content.*
import android.os.PowerManager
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
                running?.cancel()
                paused = true
                if (wake.isHeld) wake.release()
                if (request != null) show("Pauza") else stopSelf()
                return START_NOT_STICKY
            }
            "next" -> index = minOf(index + 1, prepared?.second?.lastIndex ?: 0)
            "previous" -> index = maxOf(0, index - 1)
            "resume" -> if (!paused && request != null) return START_NOT_STICKY
            else -> { running?.cancel(); stopSelf(); return START_NOT_STICKY }
        }
        val data = request ?: run { stopSelf(); return START_NOT_STICKY }
        running?.cancel()
        paused = false
        show("Przygotowanie odczytu")
        wake.acquire(600000L)
        running = scope.launch {
            try {
                val parts = prepared ?: data.prepare()
                ensureActive()
                prepared = parts
                renderSpeech(data, prepared = parts, start = index) { i, total, lang ->
                    index = i
                    wake.acquire(600000L)
                    show("Odczyt $lang • ${i+1}/$total")
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                android.widget.Toast.makeText(this@ReaderPlaybackService,
                    e.message ?: "Błąd odczytu", android.widget.Toast.LENGTH_LONG).show()
            } finally { if (isActive) stopSelf() }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        if (wake.isHeld) wake.release()
        ReaderControl.status.value = ""
        super.onDestroy()
    }
}
