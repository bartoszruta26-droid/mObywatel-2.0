// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.*
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.io.File
import java.util.zip.ZipFile
import java.net.URI
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry

internal object ReaderBooks {
    private fun html(value: String): String {
        val page = Jsoup.parse(value)
        page.select("script,style,nav,footer,aside,noscript,form").remove()
        return (page.selectFirst("article,main") ?: page.body()).wholeText().trim()
    }
    suspend fun web(address: String) = withContext(Dispatchers.IO) {
        val uri = URI(address.trim())
        require(uri.scheme == "https" && uri.host != null && uri.userInfo == null) { "Podaj adres HTTPS" }
        val response = Jsoup.connect(uri.toASCIIString()).followRedirects(false)
            .timeout(15000).maxBodySize(3000000).execute()
        check(response.statusCode() == 200) { "Podaj końcowy adres strony" }
        html(response.body()).take(400000).also { check(it.isNotBlank()) { "Brak tekstu na stronie" } }
    }

    suspend fun read(c: Context, uri: Uri) = withContext(Dispatchers.IO) {
        val name = c.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }.orEmpty()
        val tmp = File.createTempFile("reading-", ".tmp", c.cacheDir)
        try {
            checkNotNull(c.contentResolver.openInputStream(uri)).use { input ->
                tmp.outputStream().use { out ->
                    val bytes = ByteArray(32768)
                    while (true) {
                        ensureActive()
                        val n = input.read(bytes)
                        if (n < 0) break
                        require(tmp.length() + n <= 64000000L) { "Maksymalny rozmiar to 64 MB" }
                        out.write(bytes, 0, n)
                    }
                }
            }
            val value = when (name.substringAfterLast('.').lowercase()) {
                "pdf" -> {
                    PDFBoxResourceLoader.init(c.applicationContext)
                    PDDocument.load(tmp).use { doc ->
                        check(doc.currentAccessPermission.canExtractContent())
                        PDFTextStripper().getText(doc)
                    }
                }
                "docx", "epub" -> ZipFile(tmp).use { zip ->
                    var remaining = 24000000
                    fun entry(path: String): String {
                        val item = requireNotNull(zip.getEntry(path)) { "Brak elementu książki" }
                        require(item.size in 0L..remaining.toLong())
                        remaining -= item.size.toInt()
                        return zip.getInputStream(item).bufferedReader().use { it.readText() }
                    }
                    fun xml(path: String) = Jsoup.parse(entry(path), "", Parser.xmlParser())
                    if (zip.getEntry("word/document.xml") != null) {
                        xml("word/document.xml").getElementsByTag("w:p").joinToString("\n") { p ->
                            p.getElementsByTag("w:t").joinToString("") { it.wholeText() }
                        }
                    } else {
                        val path = xml("META-INF/container.xml").selectFirst("rootfile")!!.attr("full-path")
                        val packageDoc = xml(path)
                        val files = packageDoc.select("manifest item").associate { it.id() to it.attr("href") }
                        packageDoc.select("spine itemref").joinToString("\n\n") {
                            val href = files.getValue(it.attr("idref"))
                            val target = URI(null, null, "/"+path, null).resolve(href).path.removePrefix("/")
                            html(entry(target))
                        }
                    }
                }
                "doc" -> {
                    require(tmp.length() <= 16000000L) { "Limit DOC to 16 MB" }
                    val bytes=tmp.readBytes()
                    if (bytes.take(5).toByteArray().decodeToString()=="{\\rtf")
                        readerRtf(String(bytes,Charsets.ISO_8859_1)) else readerDoc(bytes)
                }
                "rtf" -> {
                    require(tmp.length()<=8000000L) { "Limit RTF to 8 MB" }
                    readerRtf(tmp.readText(Charsets.ISO_8859_1))
                }
                "md","markdown","txt" -> {
                    require(tmp.length()<=2000000L)
                    val data=tmp.readBytes()
                    val decoded=runCatching { data.decodeToString(throwOnInvalidSequence=true) }
                        .getOrElse { String(data,charset("windows-1250")) }.removePrefix("\uFEFF")
                    if(name.endsWith(".txt",true)) decoded else decoded
                        .replace(Regex("""!?\[([^\]]+)]\([^)]+\)"""),"$1")
                        .replace("**","").replace("__","").replace("`","")
                }
                "html", "htm" -> html(tmp.readText())
                else -> error("Wybierz PDF, TXT, MD, DOC, DOCX, RTF, EPUB lub HTML")
            }
            check(value.isNotBlank()) { "Brak warstwy tekstowej. Dla skanu użyj OCR." }
            require(value.length <= 400000) { "Podziel dokument na części do 400 000 znaków" }
            value
        } finally { tmp.delete() }
    }

    suspend fun audiobook(c: Context, uri: Uri, job: ReadingJob, status: (String) -> Unit) {
        val chapters = job.text.split(Regex("""(?im)(?=^(?:rozdział|chapter|część)\s+|^#{1,2}\s+)"""))
            .map { it.trim() }.filter { it.isNotEmpty() }
        require(chapters.size in 1..250) { "Audiobook wymaga od 1 do 250 rozdziałów" }
        val tmp = File.createTempFile("chapter-", ".mp3", c.cacheDir)
        try {
            withContext(Dispatchers.IO) {
                ZipOutputStream(checkNotNull(c.contentResolver.openOutputStream(uri, "wt"))).use { zip ->
                    chapters.forEachIndexed { i, chapter ->
                        withContext(Dispatchers.Main) {
                            c.exportSpeech(job.copy(text = chapter), AudioExport.MP3, Uri.fromFile(tmp)) {
                                status("Rozdział "+(i+1)+"/"+chapters.size+" • "+it)
                            }
                        }
                        zip.putNextEntry(ZipEntry((i+1).toString().padStart(3,'0')+".mp3"))
                        tmp.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        } finally { tmp.delete() }
    }
}
