// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.app.ActivityManager
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.*
import pl.gov.obywatel.android.ai.assistant.data.*
import pl.gov.obywatel.android.ai.assistant.domain.LlmModelId

internal fun selectablePack(key: String?): QwenPack? =
    qwenPacks.singleOrNull { it.key == key && it.parts.size == 1 }

internal fun activeQwen(context: Context): QwenPack? =
    selectablePack(context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE).getString("checked", null))

internal suspend fun verifyQwenFile(file: File, part: QwenPart) {
    require(file.isFile && file.length() == part.size && file.canonicalFile == file.absoluteFile)
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(262144)
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    require(digest.digest().joinToString("") { "%02x".format(it) } == part.hash)
}

internal class DownloadedQwen(private val context: Context, val pack: QwenPack) {
    private val id = LlmModelId(pack.key)
    private fun provider(tokens: Int, threads: Int, testing: Boolean): LlamaCppProvider {
        require(selectablePack(pack.key) == pack)
        val part = pack.parts.single()
        return LlamaCppProvider(models = LlamaModelSource { requested ->
            require(requested == id)
            val file = File(File(context.noBackupFilesDir, pack.key), part.name)
            val modified = file.lastModified()
            verifyQwenFile(file, part)
            val memory = ActivityManager.MemoryInfo()
            requireNotNull(context.getSystemService(ActivityManager::class.java)).getMemoryInfo(memory)
            require(!memory.lowMemory && memory.availMem > part.size + memory.threshold + 768_000_000L)
            LlamaModelFile(file) {
                check(file.length() == part.size && file.lastModified() == modified)
                check(testing || activeQwen(context) == pack)
            }
        }, contextTokens = tokens, threads = LocalInferenceResources.threads(threads))
    }

    suspend fun activate(): Boolean = LocalInferenceAdmission.shared.runOrBusy({ false }) {
        val result = LlamaGenerationCheck.check(provider(1024, 2, true), id, polishCheck = pack.repo == BIELIK_REPO)
        if (result != LlamaGenerationCheckResult.GENERATED_TEXT) false
        else withContext(Dispatchers.IO) {
            context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE)
                .edit().putString("checked", pack.key).commit()
        }
    }

    suspend fun reply(question: String, history: List<pl.gov.obywatel.android.ai.assistant.domain.LlmMessage>, preview: (String) -> Unit, metrics: (LocalReplyMetrics) -> Unit): String? =
        LocalInferenceAdmission.shared.runOrBusy({ null }) {
            val profile = AssistantPreferences.replyProfile(context)
            val engine = provider(profile.contextTokens, AssistantPreferences.effectiveInferenceThreads(context), false)
            LlamaLocalReply.generate(engine, id, question, history, onPreview = preview, onMetrics = metrics, profile = profile)
        }
}
