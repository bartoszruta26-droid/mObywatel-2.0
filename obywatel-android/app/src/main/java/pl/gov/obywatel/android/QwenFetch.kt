// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import androidx.work.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import java.io.File
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

internal data class QwenPart(val name: String, val size: Long, val hash: String)
internal data class QwenPack(val title: String, val repo: String, val revision: String, val parts: List<QwenPart>) {
    val key get() = "qwen-" + revision
}
internal const val BIELIK_REPO = "second-state/Bielik-4.5B-v3.0-Instruct-GGUF"
internal val qwenPacks = listOf(
    QwenPack("Bielik 4.5B v3.0 Instruct Q4_K_M • polski", BIELIK_REPO, "5ed9534f824c7c184c21320f4d339e75569d0987", listOf(
        QwenPart("Bielik-4.5B-v3.0-Instruct-Q4_K_M.gguf",2878886912L,"39fb78db7c5e1582d3ef5bded109cd98606aabd5acbb5c98601155174b6763e1"))),
    QwenPack("Qwen3 0.6B Q8", "Qwen/Qwen3-0.6B-GGUF", "23749fefcc72300e3a2ad315e1317431b06b590a", listOf(
        QwenPart("Qwen3-0.6B-Q8_0.gguf",639446688L,"9465e63a22add5354d9bb4b99e90117043c7124007664907259bd16d043bb031"))),
    QwenPack("Qwen2.5 0.5B Instruct Q4", "Qwen/Qwen2.5-0.5B-Instruct-GGUF", "9217f5db79a29953eb74d5343926648285ec7e67", listOf(
        QwenPart("qwen2.5-0.5b-instruct-q4_k_m.gguf",491400032L,"74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db"))),
    QwenPack("Qwen4 9B Preview • AGofficial", "AGofficial/Qwen4-9b-Preview", "d1dce3b186b28cff5f226a9dcd6fa0c3f3ee3f7a", listOf(
        QwenPart("Qwen4-9B-Preview.gguf",3270983104L,"56f1e966d69d2a57fc72c82b6246a3e7f6630d195622f639340c00d67c1baf63"))),
    QwenPack("Qwen4 35B A3B Q4", "ggml-org/Qwen4-35B-A3B-GGUF", "3491e7cd686ae33d406931faf76db98fc6cb9c06", listOf(
        QwenPart("Qwen4-35B-A3B-Q4_K_M-00001-of-00003.gguf",10948032L,"3541f3a49fa532033534566924d059f408365636fb0bb7e43743e3a1868e972c"),
        QwenPart("Qwen4-35B-A3B-Q4_K_M-00002-of-00003.gguf",27989660224L,"5adee87dac6970b651dae0221d822f8ffbe99f3dbd49b9f654c750ae091a0634"),
        QwenPart("Qwen4-35B-A3B-Q4_K_M-00003-of-00003.gguf",4897230240L,"70d8ede707bb6c36bdd91c3d728b76378e61a991177cdcc7b65bee70dde5f5e7")))
)

// Conservative initial filter only. File size cannot prove runtime support.
internal fun QwenPack.tabletCandidate(ramBytes: Long): Boolean =
    parts.sumOf { it.size } <= ramBytes / 2

internal fun validQwenRange(header: String?, offset: Long, size: Long) =
    offset in 0 until size && header == "bytes $offset-${size-1}/$size"

internal class QwenFetchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val pack = qwenPacks.singleOrNull { it.key == inputData.getString("pack") }
            ?: return@withContext Result.failure()
        val dir = File(applicationContext.noBackupFilesDir, pack.key)
        dir.mkdirs()
        try {
            java.io.RandomAccessFile(File(dir,"lock"),"rw").use { lock ->
                val held = try { lock.channel.tryLock() } catch (_: java.nio.channels.OverlappingFileLockException) { null }
                if (held == null) return@withContext Result.retry()
                val remaining = pack.parts.sumOf { p ->
                    p.size - maxOf(File(dir,p.name).length(), File(dir,p.name+".part").length()).coerceAtMost(p.size)
                }
                if (dir.usableSpace < remaining + 256_000_000L)
                    return@withContext Result.failure(workDataOf("error" to "Za mało miejsca"))
                for (p in pack.parts) {
                    ensureActive()
                    val file = File(dir,p.name)
                    val temp = File(dir,p.name+".part")
                    if (file.length() == p.size) continue
                    if (temp.length() > p.size) temp.delete()
                    if (temp.length() < p.size) fetch(pack,p,temp)
                    if (temp.length() != p.size) throw java.io.IOException()
                    val digest = MessageDigest.getInstance("SHA-256")
                    temp.inputStream().use { input ->
                        val buf = ByteArray(262144)
                        while (true) {
                            ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            digest.update(buf,0,n)
                        }
                    }
                    if (digest.digest().joinToString("") { "%02x".format(it) } != p.hash) {
                        temp.delete()
                        return@withContext Result.failure(workDataOf("error" to "Niezgodna suma SHA-256"))
                    }
                    check(temp.renameTo(file))
                }
            }
            Result.success()
        } catch (e: CancellationException) { throw e }
        catch (_: java.io.IOException) { if (runAttemptCount < 5) Result.retry() else Result.failure() }
        catch (_: Exception) { Result.failure() }
    }

    private suspend fun fetch(pack: QwenPack, p: QwenPart, temp: File) {
        val offset = temp.length()
        var url = URL("https://huggingface.co/${pack.repo}/resolve/${pack.revision}/${p.name}?download=true")
        repeat(6) {
            require(url.protocol == "https" && (url.host == "huggingface.co" ||
                url.host.endsWith(".huggingface.co") || url.host.endsWith(".hf.co")))
            val c = url.openConnection() as HttpsURLConnection
            try {
                c.instanceFollowRedirects = false
                c.connectTimeout = 20000
                c.readTimeout = 45000
                c.setRequestProperty("Accept-Encoding","identity")
                if (offset > 0) c.setRequestProperty("Range","bytes=$offset-")
                val code = c.responseCode
                if (code in listOf(301,302,303,307,308)) {
                    url = URL(url,c.getHeaderField("Location"))
                    return@repeat
                }
                if (code == 429 || code >= 500) throw java.io.IOException()
                require(code == 200 || code == 206 && validQwenRange(c.getHeaderField("Content-Range"),offset,p.size))
                var written = if (code == 206) offset else 0L
                c.inputStream.use { input ->
                    java.io.FileOutputStream(temp,code == 206).use { out ->
                        val buf = ByteArray(131072)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            written += n
                            require(written <= p.size)
                            out.write(buf,0,n)
                        }
                    }
                }
                return
            } finally { c.disconnect() }
        }
        error("Redirect limit")
    }
}

@Composable
internal fun QwenDownloads(context: Context) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = !open }) { Text("Automatyczne pobieranie modeli: Bielik i Qwen") }
    if (!open) return
    Text("Pobieranie w tle w sieci bez limitu danych. Wstrzymanie zachowuje części. Pliki prywatne po sprawdzeniu SHA-256 nie są automatycznie aktywowane w silniku.")
    val scope = rememberCoroutineScope()
    var testing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(activeQwen(context)) }
    var notice by remember { mutableStateOf("") }
    selected?.let { active ->
        Text("Aktywny w rozmowie lokalnej: " + active.title)
        TextButton(enabled = !testing, onClick = {
            context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE).edit().remove("checked").apply()
            selected = null
            notice = ""
        }) { Text("Wyłącz model lokalny") }
    }
    if (notice.isNotBlank()) Text(notice)
    val wm = remember(context) { WorkManager.getInstance(context) }
    val memory = remember(context) {
        android.app.ActivityManager.MemoryInfo().also {
            context.getSystemService(android.app.ActivityManager::class.java)?.getMemoryInfo(it)
        }
    }
    var all by remember { mutableStateOf(false) }
    Text("RAM widoczny dla Androida: " + memory.totalMem / 1000000 + " MB. Filtr pokazuje pliki do połowy RAM. To nie gwarantuje uruchomienia.")
    TextButton(onClick = { all = !all }) {
        Text(if (all) "Włącz filtr RAM" else "Pokaż też duże modele i ich pobrania")
    }
    for (pack in qwenPacks.filter { all || it.tabletCandidate(memory.totalMem) }) key(pack.key) {
        val flow = remember(wm,pack.key) { wm.getWorkInfosForUniqueWorkFlow(pack.key) }
        val jobs by flow.collectAsState(initial = emptyList())
        val running = jobs.firstOrNull { !it.state.isFinished }
        val total = pack.parts.sumOf { it.size }
        var bytes by remember { mutableStateOf(0L) }
        var complete by remember { mutableStateOf(false) }
        LaunchedEffect(jobs) {
            do {
                val sizes = withContext(Dispatchers.IO) {
                    val dir = File(context.noBackupFilesDir,pack.key)
                    pack.parts.map { p ->
                        File(dir,p.name).length() to File(dir,p.name+".part").length()
                    }
                }
                bytes = sizes.sumOf { maxOf(it.first,it.second) }
                complete = sizes.indices.all { sizes[it].first == pack.parts[it].size }
                if (running != null) delay(1500)
            } while (running != null)
        }
        Text(pack.title + " • " + bytes/1000000 + " / " + total/1000000 + " MB")
        if (pack.repo == BIELIK_REPO) {
            Text("SpeakLeash • kwantyzacja Second State. Test aktywacji wymaga poprawnej odpowiedzi na pytanie o stolicę Polski.")
        }
        if (pack.repo.startsWith("AGofficial/")) {
            Text("Nieoficjalny wariant eksperymentalny qwen4exp. Obsługa w silniku Androida niepotwierdzona. Przed aktywacją wymagany test generowania.")
        }
        if (!pack.tabletCandidate(memory.totalMem)) Text("Duży model poza limitem profilu tabletu.")
        when {
            running != null -> {
                Text(if (running.state == WorkInfo.State.RUNNING) "Pobieranie i weryfikacja" else "W kolejce")
                TextButton(onClick = { wm.cancelUniqueWork(pack.key) }) { Text("Wstrzymaj") }
            }
            complete -> {
                if (pack.parts.size != 1) Text("Pobrano części. Silnik wymaga pojedynczego pliku.")
                else Button(enabled = !testing, onClick = {
                    testing = true
                    notice = "Sprawdzam SHA-256, pamięć i generowanie: " + pack.title
                    scope.launch {
                        try {
                            val reason = java.util.concurrent.atomic.AtomicReference<String?>(null)
                            if (DownloadedQwen(context.applicationContext, pack).activate({ reason.compareAndSet(null, it) })) {
                                selected = pack
                                notice = if (pack.repo == BIELIK_REPO) "Bielik poprawnie odpowiedział na pytanie kontrolne. Aktywny w rozmowie." else "Silnik wygenerował tekst. Model aktywny w nowych rozmowach."
                            } else notice = reason.get() ?: "Nie aktywowano modelu."
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { notice = "Błąd weryfikacji lub generowania." }
                        catch (_: LinkageError) { notice = "Brak natywnego silnika dla tego urządzenia." }
                        finally { testing = false }
                    }
                }) { Text("Testuj i aktywuj") }
            }
            else -> {
                jobs.firstOrNull { it.state == WorkInfo.State.FAILED }?.let {
                    Text(it.outputData.getString("error") ?: "Nie udało się pobrać modelu")
                }
                Button(onClick = {
                    val request = OneTimeWorkRequestBuilder<QwenFetchWorker>()
                        .setInputData(workDataOf("pack" to pack.key))
                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED)
                            .setRequiresStorageNotLow(true).build()).build()
                    wm.enqueueUniqueWork(pack.key,ExistingWorkPolicy.KEEP,request)
                }) { Text(if (bytes > 0) "Wznów" else "Pobierz w tle") }
            }
        }
    }
}
