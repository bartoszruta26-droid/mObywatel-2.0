// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.documentfile.provider.DocumentFile
import androidx.work.*
import kotlinx.coroutines.*
import java.io.*
import java.security.MessageDigest

internal object ModelDisk {
    private const val TREE = "modelFolderV1"
    private const val PENDING = "restoreModelFromDisk"
    private fun prefs(c: Context) = c.getSharedPreferences("local_qwen_v1",0)
    fun tree(c: Context) = prefs(c).getString(TREE,null)?.let(Uri::parse)
    fun pending(c: Context) = prefs(c).getString(PENDING,null)
    fun postpone(c: Context, pack: QwenPack) {
        prefs(c).edit().putString(PENDING,BackupModel.snapshot(pack).getValue(BackupModel.FIELD)).apply()
    }
    fun clearPending(c: Context) = prefs(c).edit().remove(PENDING).apply()
    fun select(c: Context, uri: Uri?) {
        if (uri!=null) c.contentResolver.takePersistableUriPermission(uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        prefs(c).edit().putString(TREE,uri?.toString()).apply()
    }

    fun name(p: QwenPart) = "llm-${p.hash}.bin"

    suspend fun transfer(input: InputStream, output: OutputStream, p: QwenPart) {
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(256*1024)
        var size = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = input.read(buf)
            if (n<0) break
            size+=n
            require(size<=p.size) { "Plik jest za duży" }
            digest.update(buf,0,n)
            output.write(buf,0,n)
        }
        require(size==p.size && digest.digest().joinToString("") { "%02x".format(it) }==p.hash) {
            "Niepełny plik lub błędna suma SHA-256"
        }
    }

    private val discard = object: OutputStream() {
        override fun write(b: Int) = Unit
        override fun write(b: ByteArray, off: Int, len: Int) = Unit
    }

    private suspend fun read(c: Context, doc: DocumentFile, out: OutputStream, p: QwenPart) {
        checkNotNull(c.contentResolver.openInputStream(doc.uri)).use { transfer(it,out,p) }
    }

    fun folder(c: Context): DocumentFile? = tree(c)?.let {
        checkNotNull(DocumentFile.fromTreeUri(c,it)?.takeIf { d -> d.isDirectory && d.canRead() }) {
            "Wskaż ponownie folder modeli."
        }
    }

    suspend fun restore(c: Context, root: DocumentFile, p: QwenPart, target: File): Boolean {
        val doc = root.findFile(name(p)) ?: root.findFile(p.name) ?: return false
        val tmp = File(target.parentFile,target.name+".restore")
        try {
            tmp.outputStream().use { read(c,doc,it,p) }
            currentCoroutineContext().ensureActive()
            check(tmp.renameTo(target)) { "Nie udało się zainstalować kopii" }
            return true
        } finally { tmp.delete() }
    }

    suspend fun save(c: Context, root: DocumentFile, p: QwenPart, source: File) {
        val name = name(p)
        root.findFile(name)?.let { read(c,it,discard,p); return }
        check(root.canWrite()) { "Brak prawa zapisu w folderze" }
        val tmp = checkNotNull(root.createFile("application/octet-stream","llm-${java.util.UUID.randomUUID()}.partial"))
        var ok = false
        try {
            checkNotNull(c.contentResolver.openOutputStream(tmp.uri,"wt")).use { out ->
                source.inputStream().use { transfer(it,out,p) }
            }
            read(c,tmp,discard,p)
            currentCoroutineContext().ensureActive()
            check(tmp.renameTo(name)) { "Folder nie obsługuje zmiany nazwy" }
            ok = true
        } finally { if (!ok) runCatching { tmp.delete() } }
    }

    fun enqueue(c: Context, pack: QwenPack, save: Boolean) {
        val job = OneTimeWorkRequestBuilder<QwenFetchWorker>()
            .setInputData(workDataOf("pack" to pack.key,"disk" to if (save) "save" else "restore"))
            .build()
        WorkManager.getInstance(c).enqueueUniqueWork(pack.key,ExistingWorkPolicy.KEEP,job)
    }
}

@Composable
internal fun ModelDiskPanel(c: Context, report: (String)->Unit) {
    val scope = rememberCoroutineScope()
    var folder by remember { mutableStateOf(ModelDisk.tree(c)) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri!=null) scope.launch {
            try {
                ModelDisk.select(c,uri)
                folder=uri
                val result = withContext(Dispatchers.IO) {
                    checkNotNull(ModelDisk.folder(c))
                    val packs = ModelJson.load(c).models
                    val wanted = BackupModel.match(ModelDisk.pending(c),packs,activeQwen(c))
                    val existing = packs.filter { pack ->
                        pack.parts.all { File(File(c.noBackupFilesDir,pack.key),it.name).length()==it.size }
                    }
                    existing.filter { it!=wanted }.forEach { ModelDisk.enqueue(c,it,true) }
                    if (wanted!=null) BackupModel.enqueue(c,wanted,true)
                    else "Wybrano folder. Modele do sprawdzenia i skopiowania: ${existing.size}."
                }
                report(result)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { report("Nie można otworzyć folderu. Wybierz lokalny podfolder Dokumentów.") }
        }
    }
    Text("Kopie modeli na dysku")
    Text("Wybierz osobny lokalny folder, np. Dokumenty/Modele AI. Aplikacja skopiuje istniejące i kolejne modele. Kopie nie są szyfrowane. Potrzebne jest miejsce na drugi egzemplarz.")
    TextButton(onClick={ picker.launch(folder) }) { Text(if (folder==null) "Wybierz folder modeli" else "Zmień folder lub ponów kopię") }
    if (folder!=null) {
        Text(folder.toString().let { Uri.decode(it.substringAfterLast('/')) })
        TextButton(onClick={ ModelDisk.select(c,null); folder=null; report("Wyłączono kopie. Pliki pozostały na dysku.") }) {
            Text("Odłącz folder")
        }
    }
    Text("Po reinstalacji wskaż ten sam folder i wybierz przywracanie przy modelu. Pliki GGUF można też umieścić w folderze pod oryginalną nazwą.")
}
