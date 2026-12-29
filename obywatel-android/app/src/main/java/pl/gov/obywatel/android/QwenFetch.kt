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

internal data class QwenPart(val name: String, val size: Long, val hash: String, val source: String? = null)
internal data class QwenPack(val title: String, val repo: String, val revision: String, val parts: List<QwenPart>, val compact: Boolean = false, val medical: Boolean = false,
    val reserveBytes: Long = if (parts.first().name.endsWith(".onnx")) 960_000_000L else 768_000_000L) {
    val onnx get() = parts.first().name.endsWith(".onnx")
    val key get() = "qwen-" + revision + if (compact) "-" + parts.first().hash.take(16) else ""
    val requiredRam get() = parts.sumOf { it.size } + reserveBytes
    fun fitsAvailable(available: Long, threshold: Long) =
        (parts.size == 1 || onnx) && available - threshold > requiredRam
}
internal const val PAGED_GGUF = "paged_gguf_v1"

internal fun QwenPack.canPage(total: Long, is64Bit: Boolean) =
    is64Bit && parts.size == 1 && parts.first().name.endsWith(".gguf", true) &&
        parts.first().size in 1L..(total - reserveBytes)

// Experimental working-set estimate, not a guarantee. Never count swap as physical RAM.
internal fun QwenPack.ramBudget(paged: Boolean): Long =
    if (paged) reserveBytes + maxOf(parts.first().size / 3, minOf(parts.first().size, 900_000_000L))
    else requiredRam

internal const val BIELIK_REPO = "second-state/Bielik-4.5B-v3.0-Instruct-GGUF"
internal val QwenPack.isBielik get() = repo == BIELIK_REPO ||
    (repo.substringBefore('/') in setOf("second-state", "speakleash") && repo.substringAfter('/').startsWith("Bielik-"))
internal val QwenPack.isDistill38 get() = repo in setOf(
    "piskle/Qwen3.8-0.6B-GGUF", "empero-ai/Qwen3.8-2B-Distill-GGUF", "empero-ai/Qwen3.8-4B-Distill-GGUF"
)
internal val qwenPacks get() = ModelJson.data.models

// Conservative initial filter only. File size cannot prove runtime support.
internal fun QwenPack.tabletCandidate(ramBytes: Long): Boolean =
    parts.sumOf { it.size } <= ramBytes / 2

internal fun validQwenRange(header: String?, offset: Long, size: Long) =
    offset in 0 until size && header == "bytes $offset-${size-1}/$size"

internal class QwenFetchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val pack = ModelJson.load(applicationContext).models.singleOrNull { it.key == inputData.getString("pack") }
            ?: return@withContext Result.failure()
        val backup = inputData.getString("backup")
        if (backup != null && (activeQwen(applicationContext) != null ||
            BackupModel.match(backup, listOf(pack), null) == null)) return@withContext Result.success()
        val disk = inputData.getString("disk")
        val dir = File(applicationContext.noBackupFilesDir, pack.key)
        dir.mkdirs()
        try {
            java.io.RandomAccessFile(File(dir,"lock"),"rw").use { lock ->
                val held = try { lock.channel.tryLock() } catch (_: java.nio.channels.OverlappingFileLockException) { null }
                if (held == null) return@withContext Result.retry()
                val root = try { ModelDisk.folder(applicationContext) } catch (_: Exception) { null }
                if (disk!=null && root==null) return@withContext Result.failure(workDataOf("error" to "Wskaż ponownie folder modeli"))
                var warning = if (root==null && ModelDisk.tree(applicationContext)!=null) "Brak dostępu do folderu kopii" else ""
                suspend fun mirror(p: QwenPart, file: File) {
                    if (root==null || disk=="restore") return
                    try { ModelDisk.save(applicationContext,root,p,file) }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { warning="Nie udało się potwierdzić kopii ${p.name}. Sprawdź miejsce, plik i uprawnienia folderu." }
                }
                val remaining = pack.parts.sumOf { p ->
                    p.size - maxOf(File(dir,p.name).length(), File(dir,p.name+".part").length()).coerceAtMost(p.size)
                }
                if (dir.usableSpace < remaining + 256_000_000L)
                    return@withContext Result.failure(workDataOf("error" to "Za mało miejsca"))
                for (p in pack.parts) {
                    ensureActive()
                    val file = File(dir,p.name)
                    val temp = File(dir,p.name+".part")
                    if (file.length() == p.size) {
                        try {
                            verifyQwenFile(file.canonicalFile, p)
                            mirror(p,file)
                            continue
                        } catch (_: IllegalArgumentException) {
                            if (disk=="save") return@withContext Result.failure(workDataOf("error" to "Uszkodzony model lokalny"))
                        }
                    }
                    if (disk=="save") return@withContext Result.failure(workDataOf("error" to "Brak kompletnego modelu"))
                    if (root!=null && temp.length()!=p.size) {
                        try {
                            if (dir.usableSpace < p.size + 256_000_000L) throw java.io.IOException()
                            if (ModelDisk.restore(applicationContext,root,p,file)) {
                                temp.delete()
                                continue
                            }
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) {
                            if (disk=="restore") return@withContext Result.failure(workDataOf("error" to "Nie przywrócono ${p.name}. Sprawdź SHA-256, wolne miejsce i dostęp do folderu."))
                        }
                    }
                    if (disk=="restore" && temp.length()!=p.size) {
                        return@withContext Result.failure(workDataOf("error" to "Brak kopii ${p.name}. Nie pobrano z sieci."))
                    }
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
                    mirror(p,file)
                }
                if (warning.isNotBlank() && disk=="save") return@withContext Result.failure(workDataOf("error" to warning))
                Result.success(workDataOf("diskReport" to when {
                    warning.isNotBlank() -> warning
                    disk=="restore" -> "Przywrócono i sprawdzono SHA-256 bez sieci"
                    root!=null -> "Kopia na dysku sprawdzona"
                    else -> ""
                }))
            }
        } catch (e: CancellationException) { throw e }
        catch (_: java.io.IOException) { if (runAttemptCount < 5) Result.retry() else Result.failure(workDataOf("error" to "Błąd połączenia lub zapisu pliku po ponowieniach")) }
        catch (_: SecurityException) { Result.failure(workDataOf("error" to "Brak uprawnień do pliku modelu")) }
        catch (_: IllegalArgumentException) { Result.failure(workDataOf("error" to "Nieprawidłowa odpowiedź serwera lub rozmiar pliku")) }
        catch (_: Exception) { Result.failure(workDataOf("error" to "Błąd weryfikacji lub zapisu modelu")) }
    }

    private suspend fun fetch(pack: QwenPack, p: QwenPart, temp: File) {
        val offset = temp.length()
        val source = p.source ?: "${pack.repo}/resolve/${pack.revision}/${p.name}"
        var url = URL("https://huggingface.co/$source?download=true")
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
    OutlinedButton(onClick = { open = !open }) { Text("Modele lokalne • GGUF i ONNX") }
    if (!open) return
    Text("Pobieranie w tle w sieci bez limitu danych. Wstrzymanie zachowuje części. Przywracanie z kopii obejmuje automatyczny test i aktywację po weryfikacji SHA-256.")
    val scope = rememberCoroutineScope()
    var testing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(activeQwen(context)) }
    DisposableEffect(context) {
        val store = context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "checked") selected = activeQwen(context)
        }
        store.registerOnSharedPreferenceChangeListener(listener)
        onDispose { store.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    var notice by remember { mutableStateOf("") }
    selected?.let { active ->
        Text("Aktywny w rozmowie lokalnej: " + active.title)
        TextButton(enabled = !testing, onClick = {
            context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE).edit().remove("checked").apply()
            selected = null
            notice = ""
        }) { Text("Wyłącz model lokalny") }
    }
    var diskEnabled by remember { mutableStateOf(ModelDisk.tree(context)!=null) }
    ModelDiskPanel(context) { notice=it; diskEnabled=ModelDisk.tree(context)!=null }
    if (notice.isNotBlank()) Text(notice)
    val wm = remember(context) { WorkManager.getInstance(context) }
    fun memoryNow() = PadSnapshot.read(context)
    var memory by remember(context) { mutableStateOf(memoryNow()) }
    var all by remember { mutableStateOf(false) }
    val prefs = remember(context) { context.getSharedPreferences("local_qwen_v1", Context.MODE_PRIVATE) }
    var paging by remember(prefs) { mutableStateOf(prefs.getBoolean(PAGED_GGUF, false)) }
    val is64 = android.os.Process.is64Bit()
    fun paged(pack: QwenPack) = paging && pack.canPage(memory.total, is64)
    selected?.let { active ->
        if (prefs.getString("last_window_model", null) == active.key)
            Text("Ostatni kontekst przydzielony w rozmowie: ${prefs.getInt("last_window", 0)} tokenów")
    }
    val manual = ggufWindow(prefs.getInt(GGUF_CONTEXT, 0), AssistantPreferences.replyProfile(context).contextTokens)
    var attempt by remember(prefs) { mutableStateOf(prefs.getBoolean(GGUF_TRY, false)) }
    var setting by remember(prefs) { mutableStateOf(prefs.getString(GGUF_PRESET, "AUTO")) }
    val options = PadOptions.read(context)
    val auto = is64 && !prefs.contains(PAGED_GGUF)
    fun mapped(pack: QwenPack) = auto && pack.admission(memory, options) == ModelAdmission.MAPPED_CPU
    Text(if (memory.swap != null && memory.free != null)
        "Wymiana systemowa • wolne ${(memory.free ?: 0L) / 1048576} z ${(memory.swap ?: 0L) / 1048576} MiB."
        else "Android nie udostępnia danych o wymianie.")
    Text("RAM fizyczny widoczny dla Androida: ${memory.total / 1000000} MB. Rozszerzeniem pamięci zarządza system.")
    if (is64) {
        TextButton(enabled = !testing, onClick = {
            paging = !paging
            prefs.edit().putBoolean(PAGED_GGUF, paging).apply()
            memory = memoryNow()
        }) { Text(if (paging) "Wyłącz oszczędzanie RAM dla GGUF" else "Włącz oszczędzanie RAM dla GGUF") }
        if (paging) {
            Text("CPU • mmap • do 4 wątków. Duży model może działać wolno lub spowodować zamknięcie aplikacji. Po zmianie powtórz test.")
            val choices = listOf("AUTO") + GgufPreset.values().map { it.name }
            val current = GgufPreset.values().firstOrNull { it.name == setting }
            TextButton(enabled = !testing, onClick = {
                val next = choices[(choices.indexOf(setting ?: "AUTO") + 1) % choices.size]
                setting = next
                prefs.edit().putString(GGUF_PRESET, next).apply()
                notice = "Zmieniono profil. Powtórz test modelu."
            }) { Text("Zmień profil • " + (current?.label ?: "Automatyczny")) }
            Text("Profil steruje partią i pamięcią KV. Kontekst obejmuje pytanie, historię i odpowiedź.")
            Text("Kontekst: $manual tokenów. Zmień w sekcji Wydajność lokalnego LLM.")
            TextButton(enabled = !testing, onClick = {
                attempt = !attempt
                prefs.edit().putBoolean(GGUF_TRY, attempt).apply()
            }) { Text("Próba ponad szacunek RAM • " + if (attempt) "włączona" else "wyłączona") }
            Text("Próba może spowodować zamknięcie aplikacji. Pozostaje rezerwa systemu i silnika. Długie teksty i starsze wiadomości mogą zostać streszczone z utratą szczegółów.")
        }
    }
    Text("Wolne RAM: ${memory.available / 1000000} MB. Filtr uwzględnia rezerwę systemu i silnika. Test na urządzeniu jest konieczny.")
    Text("Przy około 2 GB wolnego RAM zacznij od profilu Standardowego. ONNX używa dodatkowego pliku GGUF wyłącznie do tokenizacji.")
    TextButton(onClick = { memory = memoryNow() }) { Text("Odśwież dostępny RAM") }
    TextButton(onClick = { all = !all }) { Text(if (all) "Filtruj według wolnego RAM" else "Pokaż wszystkie modele") }
    var medicalOnly by remember { mutableStateOf(false) }
    var distillOnly by remember { mutableStateOf(false) }
    TextButton(onClick = { medicalOnly = !medicalOnly; distillOnly = false }) {
        Text(if (medicalOnly) "Wróć do wszystkich modeli" else "Medycyna • nauka i badania")
    }
    if (medicalOnly) Text("Modele tekstowe, głównie anglojęzyczne. Test aktywacji sprawdza generowanie, nie poprawność kliniczną.")
    TextButton(onClick = { distillOnly = !distillOnly; medicalOnly = false }) {
        Text(if (distillOnly) "Wróć do pełnej listy" else "Tylko Qwen3.8 Distill")
    }
    if (distillOnly) Text("Distill 0.6B, 2B i 4B. Na początek wybierz 2B Q4_K_M. W razie problemu użyj ponownej weryfikacji pliku i testu CPU.")
    for (pack in qwenPacks.filter { !medicalOnly || it.medical }.filter { !distillOnly || it.isDistill38 }.filter {
        all || it == selected || mapped(it) || it.fitsAvailable(memory.available, memory.threshold) ||
            (paged(it) && !memory.low && memory.available - memory.threshold > it.admissionBytes(true, attempt))
    }) key(pack.key) {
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
        Text("${qwenPacks.indexOf(pack) + 1}. " + pack.title + " • " + bytes/1000000 + " / " + total/1000000 + " MB")
        if (pack.parts.first().name == "Qwen3-4B-Q4_K_M.gguf") Text("Xiaomi Pad 6 • zalecany do pierwszej próby")
        if (pack.requiredRam >= memory.total && memory.total > 0) Text("Przekracza fizyczny RAM • nie zalecamy pobierania na tym urządzeniu.")
        if (pack.medical) Text("Wyłącznie edukacja i badania. Bez oceny obrazów, diagnozy i leczenia.")
        if (pack.isBielik) {
            Text("Bielik • ${pack.repo.substringBefore('/')}. Test aktywacji wymaga poprawnej odpowiedzi na pytanie o stolicę Polski.")
        }
        if (pack.repo.startsWith("AGofficial/")) {
            Text("Nieoficjalny wariant eksperymentalny qwen4exp. Obsługa w silniku Androida niepotwierdzona. Przed aktywacją wymagany test generowania.")
        }
        if (paged(pack)) Text(pack.preset(setting).describe(manual) + "\nPróg próby z mmap: ${(pack.admissionBytes(true, attempt) + memory.threshold) / 1000000} MB wolnego RAM.")
        else if (mapped(pack)) Text("Automatycznie CPU i mmap • " + pack.ramInfo(memory))
        else if (!pack.fitsAvailable(memory.available, memory.threshold)) Text("Poza aktualnym budżetem pamięci lub model wieloczęściowy.")
        if (pack.onnx) Text("Eksperymentalny ONNX • maksymalnie 2048 tokenów kontekstu.")
        if (running==null) {
            jobs.firstOrNull { it.outputData.getString("diskReport")?.isNotEmpty()==true }?.outputData?.getString("diskReport")?.let { Text(it) }
            if (diskEnabled) {
                TextButton(enabled=!testing, onClick={ ModelDisk.enqueue(context,pack,complete) }) {
                    Text(if (complete) "Zapisz lub sprawdź kopię na dysku" else "Przywróć z dysku bez internetu")
                }
            }
        }
        if (running == null && complete) {
            jobs.firstOrNull { it.state == WorkInfo.State.FAILED }?.outputData?.getString("error")?.let { Text(it) }
        }
        when {
            running != null -> {
                Text(if (running.state == WorkInfo.State.RUNNING) "Przetwarzanie plików i weryfikacja" else "W kolejce")
                TextButton(onClick = { wm.cancelUniqueWork(pack.key) }) { Text("Wstrzymaj") }
            }
            complete -> {
                if (selected != pack) TextButton(enabled = !testing, onClick = {
                    val request = OneTimeWorkRequestBuilder<QwenFetchWorker>()
                        .setInputData(workDataOf("pack" to pack.key))
                        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED)
                            .setRequiresStorageNotLow(true).build()).build()
                    wm.enqueueUniqueWork(pack.key, ExistingWorkPolicy.KEEP, request)
                }) { Text("Ponownie sprawdź lub napraw pobranie") }
                if (pack.parts.size != 1 && !pack.onnx) Text("Pobrano części. Silnik wymaga pojedynczego pliku.")
                else Button(enabled = !testing, onClick = {
                    memory = memoryNow()
                    testing = true
                    notice = "Sprawdzam SHA-256, pamięć i generowanie: " + pack.title
                    scope.launch {
                        try {
                            val reason = java.util.concurrent.atomic.AtomicReference<String?>(null)
                            val model = DownloadedQwen(context.applicationContext, pack)
                            if (model.activate({ reason.set(it) })) {
                                selected = pack
                                notice = if (pack.isBielik) "Bielik poprawnie odpowiedział na pytanie kontrolne. Aktywny w rozmowie. " + model.activationMode else "Silnik wygenerował tekst. Model aktywny. " + model.activationMode
                            } else notice = reason.get() ?: "Nie aktywowano modelu."
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { notice = "Błąd weryfikacji lub generowania." }
                        catch (_: LinkageError) { notice = "Brak natywnego silnika dla tego urządzenia." }
                        finally { testing = false; memory = memoryNow() }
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
