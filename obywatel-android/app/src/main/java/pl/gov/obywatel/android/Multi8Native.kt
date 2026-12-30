// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.*

internal class Multi8Native(private val file: File) : AutoCloseable {
    private external fun speakerVector(table: FloatArray, mix: FloatArray): FloatArray?
    fun withSpeaker(rows: FloatArray, sid: Int, weights: DoubleArray): FloatArray {
        require(rows.size==4096 && sid in 0..7 && weights.size==8)
        System.loadLibrary("obywatel_llama")
        val embedding=checkNotNull(speakerVector(rows, FloatArray(8) { weights[it].toFloat() }))
        check(embedding.size==512 && embedding.all { it.isFinite() })
        return rows.copyOf().also { embedding.copyInto(it,sid*512) }
    }
    private external fun openModel(path: String): Long
    private external fun renderModel(handle: Long, z: FloatArray, voice: FloatArray): FloatArray?
    private external fun releaseModel(handle: Long)
    private var handle = 0L

    @Synchronized fun render(z: FloatArray, voice: FloatArray): FloatArray {
        if (handle == 0L) {
            check(multi8VerifiedVariant(file) == ID)
            System.loadLibrary("obywatel_llama")
            handle = openModel(file.absolutePath)
            check(handle != 0L) { "Nie udało się otworzyć GGUF" }
        }
        return checkNotNull(renderModel(handle,z,voice)) { "Błąd GGML Vulkan" }
    }
    @Synchronized override fun close() {
        if (handle != 0L) releaseModel(handle)
        handle = 0L
    }

    companion object {
        const val ID = "e01bcc1382ba6351d4a5ce686273c93fcabcf3d7b1e4c53f43a5899df613d442"
        const val NAME = "multi8-decoder.gguf"
        suspend fun install(c: Context, uri: Uri) = withContext(Dispatchers.IO) {
            val root = File(c.noBackupFilesDir,"multi8-pl-v1")
            check(root.isDirectory)
            val temp = File.createTempFile("decoder-", ".gguf",root)
            val manifest = File(temp.path+".sha256")
            try {
                checkNotNull(c.contentResolver.openInputStream(uri)).use { input ->
                    temp.outputStream().use { out ->
                        val block = ByteArray(65536)
                        var total = 0L
                        while (true) {
                            ensureActive()
                            val n = input.read(block)
                            if (n < 0) break
                            total += n
                            require(total <= 128000000L)
                            out.write(block,0,n)
                        }
                    }
                }
                manifest.writeText(ID)
                require(multi8VerifiedVariant(temp)==ID) { "Niezgodna wersja Multi8 GGUF" }
                val dest = File(root,NAME)
                File(dest.path+".sha256").writeText(ID)
                check(temp.renameTo(dest))
            } finally { temp.delete(); manifest.delete() }
        }
    }
}
