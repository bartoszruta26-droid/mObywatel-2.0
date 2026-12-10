// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.TimeUnit

internal data class MailBackgroundPreferences(val enabled: Boolean = false, val rules: String = "")

internal fun mailNotificationMatcher(rules: String): (String) -> Boolean {
    val tokens = rules.split(',', ';', '\n').asSequence().map { it.trim().lowercase(Locale.ROOT) }
        .filter { it.isNotBlank() }.toSet()
    if (tokens.isEmpty()) return { false }
    return { sender ->
        mailAddresses(sender).any { value ->
            val address = value.lowercase(Locale.ROOT)
            address in tokens || ("@" + address.substringAfterLast('@')) in tokens
        }
    }
}

internal fun mailNotificationMatches(sender: String, rules: String): Boolean = mailNotificationMatcher(rules)(sender)

internal object MailBackgroundSettings {
    private const val WORK = "mail-inbox-periodic-v1"
    private const val CHANNEL = "mail-selected-senders"
    private val store = EncryptedFieldMapStore("owd.mail.background.v1", "mail-background.enc")

    fun load(context: Context, account: MailAccountConfig): MailBackgroundPreferences {
        val fields = store.loadStrict(context)["config"] ?: return MailBackgroundPreferences()
        if (fields["account"] != account.cacheIdentity()) return MailBackgroundPreferences()
        return MailBackgroundPreferences(fields["enabled"].toBoolean(), fields["rules"].orEmpty())
    }

    fun save(context: Context, account: MailAccountConfig, prefs: MailBackgroundPreferences) {
        require(prefs.rules.length <= 4000)
        store.save(context, mapOf("config" to mapOf("account" to account.cacheIdentity(),
            "enabled" to prefs.enabled.toString(), "rules" to prefs.rules)))
        val manager = WorkManager.getInstance(context)
        if (!prefs.enabled) {
            manager.cancelUniqueWork(WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<MailBackgroundWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf("account" to account.cacheIdentity())).build()
        manager.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun notify(context: Context, count: Int) {
        if (count <= 0) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Poczta — wybrani nadawcy", NotificationManager.IMPORTANCE_DEFAULT))
        // No sender, subject or message content on the lock screen.
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.lib_ic_document)
            .setContentTitle("Nowa poczta od wybranych nadawców")
            .setContentText("Nowe wiadomości: $count")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true).build()
        manager.notify(6421, notification)
    }
}

class MailBackgroundWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val account = MailAccountStore.load(applicationContext) ?: return@withContext Result.success()
            if (inputData.getString("account") != account.cacheIdentity()) return@withContext Result.success()
            val prefs = MailBackgroundSettings.load(applicationContext, account)
            if (!prefs.enabled) return@withContext Result.success()
            val password = MailAccountStore.password(applicationContext, account).orEmpty()
            val before = MailImapRepository.load(applicationContext, account)
            val inbox = before.folders.firstOrNull { it.role == "inbox" }
            val coroutine = currentCoroutineContext()
            val after = MailImapRepository.sync(applicationContext, account, password, inbox?.path) {
                coroutine.ensureActive()
            }
            val currentInbox = after.folders.firstOrNull { it.role == "inbox" }
            val latestPrefs = MailBackgroundSettings.load(applicationContext, account)
            if (inbox != null && inbox.syncedAt > 0L && currentInbox != null && latestPrefs.enabled) {
                val matches = mailNotificationMatcher(latestPrefs.rules)
                val known = before.headers.asSequence().filter { it.folder == inbox.path }.map { it.key }.toHashSet()
                val count = after.headers.count { it.folder == currentInbox.path && it.key !in known &&
                    !it.seen && matches(it.sender) }
                coroutine.ensureActive()
                MailBackgroundSettings.notify(applicationContext, count)
            }
            Result.success()
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            // Periodic work will try again at the next scheduled opportunity.
            Result.failure()
        }
    }
}
