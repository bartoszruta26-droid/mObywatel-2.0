// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.*
import android.graphics.pdf.PdfRenderer
import android.os.*
import android.print.*
import android.print.pdf.PrintedPdfDocument
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import java.io.File

internal fun printSelection(count: Int, ranges: List<IntRange>): List<Int> =
    (0 until count).filter { page -> ranges.any { page in it } }

private tailrec fun Context.printActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.printActivity()
    else -> null
}

@Composable
internal fun PrintPdfButton(label: String = "Drukuj PDF", source: () -> ByteArray) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    OutlinedButton(enabled = !busy, onClick = {
        busy = true
        error = false
        scope.launch {
            var bytes: ByteArray? = null
            try {
                withContext(Dispatchers.IO) { bytes = source() }
                val data = requireNotNull(bytes)
                val activity = requireNotNull(context.printActivity())
                val manager = requireNotNull(activity.getSystemService(PrintManager::class.java))
                val adapter = ReaderPrintAdapter(activity.applicationContext, data)
                requireNotNull(manager.print("Dokument PDF",adapter,null))
                bytes = null
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = true }
            finally { bytes?.fill(0); busy = false }
        }
    }) { Text(if (busy) "Przygotowywanie…" else label) }
    if (error) Text("Nie można otworzyć systemowego drukowania.")
}

private class ReaderPrintAdapter(val context: Context, val bytes: ByteArray) : PrintDocumentAdapter() {
    private val worker = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var attributes: PrintAttributes? = null

    // Unlink before writing any document data. Only the open descriptor remains.
    private fun renderer(): PdfRenderer {
        val temp = File.createTempFile("print-", ".pdf", context.cacheDir)
        val fd = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_WRITE)
        try {
            check(temp.delete())
            ParcelFileDescriptor.AutoCloseOutputStream(ParcelFileDescriptor.dup(fd.fileDescriptor)).use { it.write(bytes) }
            android.system.Os.lseek(fd.fileDescriptor, 0L, android.system.OsConstants.SEEK_SET)
            return PdfRenderer(fd)
        } catch (e: Exception) {
            fd.close()
            throw e
        }
    }

    override fun onLayout(old: PrintAttributes?, new: PrintAttributes, signal: CancellationSignal,
                          callback: LayoutResultCallback, extras: Bundle?) {
        worker.launch {
            try {
                signal.throwIfCanceled()
                val count = withContext(Dispatchers.IO) { renderer().use { it.pageCount } }
                signal.throwIfCanceled()
                attributes = new
                callback.onLayoutFinished(PrintDocumentInfo.Builder("dokument.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(count).build(), old != new)
            } catch (_: OperationCanceledException) { callback.onLayoutCancelled() }
            catch (_: Exception) { callback.onLayoutFailed("Nie można odczytać stron PDF.") }
        }
    }

    override fun onWrite(ranges: Array<out PageRange>, destination: ParcelFileDescriptor,
                         signal: CancellationSignal, callback: WriteResultCallback) {
        worker.launch {
            try {
                val settings = requireNotNull(attributes)
                val written = withContext(Dispatchers.IO) {
                    ParcelFileDescriptor.AutoCloseOutputStream(destination).use { output ->
                        signal.throwIfCanceled()
                        renderer().use { pdf ->
                            val pages = printSelection(pdf.pageCount, ranges.map { it.start..it.end })
                            require(pages.isNotEmpty())
                            val target = PrintedPdfDocument(context,settings)
                            try {
                                for (index in pages) {
                                    signal.throwIfCanceled()
                                    pdf.openPage(index).use { page ->
                                        val bounds = target.pageContentRect
                                        val scale = minOf(bounds.width().toFloat()/page.width, bounds.height().toFloat()/page.height)
                                        val w = page.width * scale
                                        val h = page.height * scale
                                        val left = (bounds.width()-w)/2f
                                        val top = (bounds.height()-h)/2f
                                        val factor = minOf(3f, 2400f/maxOf(w,h), kotlin.math.sqrt(24_000_000f/pages.size/(w*h)))
                                        val image = Bitmap.createBitmap((w*factor).toInt().coerceAtLeast(1),
                                            (h*factor).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                                        try {
                                            image.eraseColor(Color.WHITE)
                                            page.render(image,null,null,PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                            signal.throwIfCanceled()
                                            val out = target.startPage(index)
                                            try {
                                                out.canvas.drawBitmap(image,null,RectF(left,top,left+w,top+h),Paint(Paint.FILTER_BITMAP_FLAG))
                                            } finally { target.finishPage(out) }
                                        } finally { image.recycle() }
                                    }
                                }
                                signal.throwIfCanceled()
                                target.writeTo(output)
                            } finally { target.close() }
                            pages.map { PageRange(it,it) }.toTypedArray()
                        }
                    }
                }
                if (signal.isCanceled) callback.onWriteCancelled() else callback.onWriteFinished(written)
            } catch (_: OperationCanceledException) { callback.onWriteCancelled() }
            catch (_: Exception) { callback.onWriteFailed("Nie udało się przygotować wydruku.") }
            finally { runCatching { destination.close() } }
        }
    }

    override fun onFinish() {
        worker.cancel()
        bytes.fill(0)
        super.onFinish()
    }
}
