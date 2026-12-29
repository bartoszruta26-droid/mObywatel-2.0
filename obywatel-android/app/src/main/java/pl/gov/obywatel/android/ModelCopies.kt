// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import kotlinx.coroutines.*

internal object ModelCopies {
    // Git blob identifiers of tokenizer and Git LFS pointers, revision 452d3f43.
    private val pinned = mapOf(
        "language_model_fp16.onnx" to "714575c514f87f4ca136e522636f8b08872db132",
        "language_model_fp16.onnx_data" to "46bd66efeb7b23a170760f7201b0395a307b95d9",
        "language_model_q4f16.onnx" to "c2b6d6dc9bf60745484b88e319c44de733d9fd0f",
        "language_model_q4f16.onnx_data" to "eb50a53c638a6b04abf722ba3c4087ecdf566c9a",
        "tokenizer.json" to "218295610a7dc7e4092d7132852b1e0bf2eb9981",
        "language_model.onnx" to "d406727ec65067982b5a644f338fbc6d625b35e7",
        "language_model.onnx_data" to "60fda16520e8d19f4c8e3a2796484956522923dc",
        "language_model_q4.onnx" to "ef8df25b13d2f42e278db95d88c3ea5a74bb39da",
        "language_model_q4.onnx_data" to "950136839d67c82f17599938c331a6ed020c2307",
        "embed_tokens.onnx" to "8d275d493fdbdf24f892615e7e540a87c1070f5c",
        "embed_tokens.onnx_data" to "6a0c7afa3eb1bd9fe30299736ec0c5995887402f",
        "conditional_decoder.onnx" to "cbed412cbc388b1bfc7f5d387e304ab7e8246ff0",
        "conditional_decoder.onnx_data" to "e07b222f1c36eee3d597f9664d2062ab03a238f2",
        "speech_encoder.onnx" to "6a038357a9224993ff399934a29400b0c5e49514",
        "speech_encoder.onnx_data" to "130bc07719033eeb422d8e5dd5c382a3f28f962b"
    )

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    internal fun pointerId(sha: String, size: Long): String {
        val pointer = "version https://git-lfs.github.com/spec/v1\noid sha256:$sha\nsize $size\n"
        return MessageDigest.getInstance("SHA-1").digest(("blob ${pointer.length}\u0000" + pointer).toByteArray()).hex()
    }

    internal suspend fun copyChecked(input: InputStream, output: OutputStream?, size: Long,
                                    name: String, sha: String? = null, progress: (String) -> Unit = {}) {
        val tokenizer = name == "tokenizer.json"
        val digest = MessageDigest.getInstance(if (tokenizer) "SHA-1" else "SHA-256")
        if (tokenizer) digest.update("blob $size\u0000".toByteArray())
        val bytes = ByteArray(256 * 1024)
        var total = 0L
        var next = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = input.read(bytes)
            if (n < 0) break
            total += n
            check(total <= size) { "Plik przekracza rozmiar modelu" }
            digest.update(bytes, 0, n)
            output?.write(bytes, 0, n)
            if (total >= next) {
                progress("$name • ${total / 1000000} / ${size / 1000000} MB")
                next = total + 16000000L
            }
        }
        check(total == size) { "Niepełny plik • $name" }
        val sum = digest.digest().hex()
        val ok = if (sha != null) sum.equals(sha, true)
            else pinned[name] == (if (tokenizer) sum else pointerId(sum, size))
        check(ok) { "Niezgodna suma kontrolna • $name" }
    }

    fun folder(context: Context, tree: Uri) = checkNotNull(DocumentFile.fromTreeUri(context, tree)) {
        "Wybierz folder w Dokumentach"
    }

    fun read(context: Context, doc: DocumentFile) =
        checkNotNull(context.contentResolver.openInputStream(doc.uri)) { "Brak dostępu do pliku" }

    suspend fun export(context: Context, dir: DocumentFile, file: File, name: String, size: Long,
                       sha: String?, progress: (String) -> Unit) {
        val existing = dir.findFile(name)
        if (existing != null) {
            read(context, existing).use { copyChecked(it, null, size, file.name, sha, progress) }
            return
        }
        val doc = checkNotNull(dir.createFile("application/octet-stream", name)) { "Nie można zapisać kopii" }
        try {
            check(doc.name == name) { "Folder zmienia nazwy plików. Wybierz inny folder lokalny." }
            checkNotNull(context.contentResolver.openOutputStream(doc.uri, "w")).use { out ->
                file.inputStream().use { copyChecked(it, out, size, file.name, sha, progress) }
            }
            read(context, doc).use { copyChecked(it, null, size, file.name, sha, progress) }
        } catch (e: Exception) {
            doc.delete()
            throw e
        }
    }
}
