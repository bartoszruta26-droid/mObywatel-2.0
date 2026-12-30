// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import java.io.File
import java.security.MessageDigest
import java.util.UUID

internal fun multi8ContextDigest(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val bytes = ByteArray(131072)
        while (true) {
            val count = input.read(bytes)
            if (count < 0) break
            digest.update(bytes,0,count)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

// Called under the Multi8 gate. A single embedded ONNX file keeps each entry self-contained.
internal class Multi8Context(private val root: File, identity: String) {
    private val key = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray())
        .joinToString("") { "%02x".format(it) }
    private val entry = File(root,key)
    private val stage = File(root,"tmp-" + UUID.randomUUID())
    val output = File(stage,"context.onnx")
    fun lookup(): File? {
        val model = File(entry,output.name)
        if (!entry.exists()) return null
        if (model.length() in 1L..128000000L &&
            File(entry,"sha").let { it.length()==64L && it.readText()==multi8ContextDigest(model) }) {
            entry.setLastModified(System.currentTimeMillis())
            return model
        }
        invalidate()
        return null
    }
    fun begin(): Boolean {
        if (!root.mkdirs() && !root.isDirectory) return false
        root.listFiles()?.filter { it.name.startsWith("tmp-") && it.lastModified() < System.currentTimeMillis() - 86400000L }?.forEach { it.deleteRecursively() }
        return root.usableSpace > 256000000L && stage.mkdir()
    }
    fun publish(): Boolean {
        if (output.length() !in 1L..128000000L || stage.listFiles()?.size != 1) return false
        File(stage,"sha").writeText(multi8ContextDigest(output))
        if (!stage.renameTo(entry)) return false
        root.listFiles()?.filter { it != entry && it.isDirectory && it.name.length == 64 }
            ?.sortedByDescending { it.lastModified() }?.let { older ->
                var remaining = 256L * 1024 * 1024 - File(entry,output.name).length()
                older.forEachIndexed { index, dir ->
                    remaining -= File(dir,output.name).length()
                    if (index >= 2 || remaining < 0) dir.deleteRecursively()
                }
            }
        return true
    }
    fun discard() { stage.deleteRecursively() }
    fun invalidate() { entry.deleteRecursively() }
}
