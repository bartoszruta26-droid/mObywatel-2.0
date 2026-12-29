// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.work.*
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

internal object BackupModel {
    const val FIELD = "activeLocalModelV1"

    fun snapshot(pack: QwenPack?): Map<String, String> {
        if (pack == null) return emptyMap()
        return mapOf(FIELD to JSONObject().put("key", pack.key)
            .put("hashes", pack.parts.joinToString(":") { it.hash }).toString())
    }

    // Never use a URL, file path or inference settings supplied by an archive.
    fun match(raw: String?, catalog: List<QwenPack>, active: QwenPack?): QwenPack? {
        if (active != null || raw == null || raw.length > 32768) return null
        return runCatching {
            val item = JSONObject(raw)
            catalog.singleOrNull { it.key == item.getString("key") &&
                (it.onnx || it.parts.size == 1) &&
                it.parts.joinToString(":") { part -> part.hash } == item.getString("hashes") }
        }.getOrNull()
    }

    fun enqueue(context: Context, pack: QwenPack, offline: Boolean = false): String {
        if (activeQwen(context) != null) return "Zachowano aktywny model. "
        if (offline && ModelDisk.tree(context)==null) {
            ModelDisk.postpone(context,pack)
            return "Wybierz folder kopii w sekcji Modele lokalne. Przywracanie ${pack.title} czeka na dostęp do dysku. "
        }
        val data = workDataOf("pack" to pack.key, "backup" to snapshot(pack).getValue(FIELD),
            "disk" to if (offline) "restore" else null)
        val download = OneTimeWorkRequestBuilder<QwenFetchWorker>()
            .setInputData(data)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(if (offline) NetworkType.NOT_REQUIRED else NetworkType.UNMETERED)
                .setRequiresStorageNotLow(true).build()).build()
        val activate = OneTimeWorkRequestBuilder<RestoreModelWorker>().setInputData(data).build()
        WorkManager.getInstance(context).beginUniqueWork(pack.key, ExistingWorkPolicy.APPEND_OR_REPLACE, download)
            .then(activate).enqueue().result.get()
        ModelDisk.clearPending(context)
        if (offline) return "Zaplanowano przywrócenie z dysku i test modelu ${pack.title}. "
        return "Zaplanowano pobranie i test modelu ${pack.title}. "
    }
}

internal class RestoreModelWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        if (activeQwen(context) != null) return Result.success()
        val pack = BackupModel.match(inputData.getString("backup"), ModelJson.load(context).models, null)
            ?: return Result.failure(workDataOf("error" to "Zmieniono katalog modeli."))
        var reason = "Nie udało się aktywować modelu. Powtórz test ręcznie."
        return try {
            val ok = DownloadedQwen(context, pack).activateIfEmpty { reason = it }
            when {
                ok || activeQwen(context) != null -> Result.success()
                runAttemptCount < 1 -> Result.retry()
                else -> Result.failure(workDataOf("error" to reason))
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { Result.failure(workDataOf("error" to reason)) }
    }
}
