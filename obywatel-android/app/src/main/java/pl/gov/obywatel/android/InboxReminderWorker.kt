// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object InboxReminderScheduler {
    fun schedule(context: Context, id: String, dueAt: Long) {
        val delay = (dueAt - System.currentTimeMillis()).coerceAtLeast(0)
        val work = OneTimeWorkRequestBuilder<InboxReminderWorker>()
            .setInputData(workDataOf("id" to id))
            .setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork("inbox-reminder-$id", ExistingWorkPolicy.REPLACE, work)
    }
    fun cancel(context: Context, id: String) {
        WorkManager.getInstance(context).cancelUniqueWork("inbox-reminder-$id")
    }

    @SuppressLint("MissingPermission")
    fun notifyGeneric(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val compat = NotificationManagerCompat.from(context)
        if (!compat.areNotificationsEnabled()) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel("app-inbox", "Powiadomienia aplikacji", NotificationManager.IMPORTANCE_DEFAULT)
        channel.lockscreenVisibility = Notification.VISIBILITY_SECRET
        manager.createNotificationChannel(channel)
        val pending = PendingIntent.getActivity(context, 60401,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        compat.notify(60401, NotificationCompat.Builder(context, "app-inbox")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Nowe powiadomienie")
            .setContentText("Otwórz aplikację i sprawdź skrzynkę powiadomień.")
            .setVisibility(NotificationCompat.VISIBILITY_SECRET).setAutoCancel(true)
            .setContentIntent(pending).build())
    }
}

class InboxReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val id = inputData.getString("id") ?: return@withContext Result.failure()
        try {
            if (AppNotificationInbox.markDue(applicationContext, id, System.currentTimeMillis())) {
                runCatching { InboxReminderScheduler.notifyGeneric(applicationContext) }
            }
            Result.success()
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { if (runAttemptCount < 3) Result.retry() else Result.failure() }
    }
}
