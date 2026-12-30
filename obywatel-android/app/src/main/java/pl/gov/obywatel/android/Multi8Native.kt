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

    private external fun cpuMode(cpu: Boolean)
    private external fun speakGraph(handle: Long, path: String, ids: IntArray, sid: Int,
        scales: FloatArray, mix: FloatArray?): FloatArray?
    @Synchronized fun speak(ids: LongArray, sid: Int, scales: FloatArray, mix: DoubleArray?, cpu: Boolean): FloatArray {
        val front = File(file.parentFile,FRONT)
        if(handle==0L) check(multi8VerifiedVariant(front)==FRONT_ID)
        open()
        cpuMode(cpu)
        return checkNotNull(speakGraph(handle,front.absolutePath,IntArray(ids.size){ids[it].toInt()},
            sid,scales,mix?.let { w -> FloatArray(8){w[it].toFloat()} }))
    }
    private fun open() {
        if (handle == 0L) {
            check(multi8VerifiedVariant(file) == ID)
            System.loadLibrary("obywatel_llama")
            handle = openModel(file.absolutePath)
            check(handle != 0L) { "Nie udało się otworzyć GGUF" }
        }
    }
    @Synchronized fun render(z: FloatArray, voice: FloatArray): FloatArray {
        open()
        return checkNotNull(renderModel(handle,z,voice)) { "Błąd GGML Vulkan" }
    }
    @Synchronized override fun close() {
        if (handle != 0L) releaseModel(handle)
        handle = 0L
    }

    companion object {
        const val ID = "e01bcc1382ba6351d4a5ce686273c93fcabcf3d7b1e4c53f43a5899df613d442"
        const val CONFIG = "voice.onnx.json"
        const val CONFIG_ID = "0730f22acfd82f603a400bd0fe9953597120170c4a6e32476963ab88562e316e"
        fun ready(root: File) = File(root,NAME).isFile && File(root,FRONT).isFile &&
            File(root,CONFIG).length()==6988L
        const val FRONT = "front.gguf"
        const val FRONT_ID = "002aa5551d4fe4ff12921ab902e4180e6414b1b22ed44ec40f35dd2bd36908a5"
        const val NAME = "multi8-decoder.gguf"
        suspend fun install(c: Context, uri: Uri, expected: String) = withContext(Dispatchers.IO) {
            val root = File(c.noBackupFilesDir,"multi8-pl-v1")
            check(root.mkdirs() || root.isDirectory)
            val temp = File.createTempFile("decoder-", ".gguf",root)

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
                val id=multi8FileId(temp)
                val dest=File(root, when(id) {
                    ID -> NAME
                    FRONT_ID -> FRONT
                    CONFIG_ID -> CONFIG
                    else -> error("Nieznany plik Multi8")
                })
                require(dest.name==expected) { "Wybrano ${dest.name}. W tym polu wczytaj $expected." }
                File(dest.path+".sha256").writeText(id)
                check(temp.renameTo(dest))
            } finally { temp.delete() }
        }
    }
}
