// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.*
import android.print.*
import android.print.pdf.PrintedPdfDocument
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.*


internal class HubPrint(private val context: Context, private val pdf: Uri?, private val text: String) :
    PrintDocumentAdapter() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var settings: PrintAttributes? = null
    private var count = 0

    private inline fun <T> PrintedPdfDocument.withDocument(block: (PrintedPdfDocument) -> T): T {
        try { return block(this) } finally { close() }
    }

    private fun renderer() = PdfRenderer(requireNotNull(context.contentResolver.openFileDescriptor(requireNotNull(pdf), "r")))
    private fun layout(width: Int) = StaticLayout.Builder.obtain(text, 0, text.length,
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f }, width).build()

    override fun onLayout(old: PrintAttributes?, attributes: PrintAttributes, signal: CancellationSignal,
        callback: LayoutResultCallback, extras: Bundle?) {
        scope.launch {
            try {
                count = withContext(Dispatchers.IO) {
                    if (pdf != null) renderer().use { it.pageCount }
                    else PrintedPdfDocument(context, attributes).withDocument {
                        val area = it.pageContentRect
                        val block = layout(area.width())
                        val step = linesPerPage(block, area.height())
                        (block.lineCount + step - 1) / step
                    }
                }
                check(count > 0)
                settings = attributes
                if (signal.isCanceled) callback.onLayoutCancelled()
                else callback.onLayoutFinished(PrintDocumentInfo.Builder("Dokument.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(count).build(), true)
            } catch (_: Exception) { callback.onLayoutFailed("Nie można przygotować dokumentu.") }
        }
    }

    private fun linesPerPage(block: StaticLayout, height: Int): Int {
        val maxHeight = (0 until block.lineCount).maxOf { block.getLineBottom(it) - block.getLineTop(it) }
        return maxOf(1, height / maxOf(1, maxHeight))
    }

    override fun onWrite(ranges: Array<out PageRange>, destination: ParcelFileDescriptor,
        signal: CancellationSignal, callback: WriteResultCallback) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    ParcelFileDescriptor.AutoCloseOutputStream(destination).use { output ->
                        PrintedPdfDocument(context, requireNotNull(settings)).withDocument { doc ->
                            val area = doc.pageContentRect
                            val w = area.width()
                            val h = area.height()
                            val block = if (pdf == null) layout(w) else null
                            val lines = block?.let { linesPerPage(it, h) } ?: 0
                            (if (pdf != null) renderer() else null).use { input ->
                                for (i in 0 until count) {
                                    signal.throwIfCanceled()
                                    if (ranges.none { i in it.start..it.end }) continue
                                    val page = doc.startPage(i)
                                    try {
                                        if (block != null) {
                                            val start = i * lines
                                            val y = block.getLineTop(start)
                                            val bottom = block.getLineTop(minOf(start + lines, block.lineCount))
                                            page.canvas.clipRect(0, 0, w, bottom - y)
                                            page.canvas.translate(0f, -y.toFloat())
                                            block.draw(page.canvas)
                                        } else requireNotNull(input).openPage(i).use { source ->
                                            val scale = minOf(w.toFloat() / source.width, h.toFloat() / source.height)
                                            val factor = minOf(scale * 2, 2200f / maxOf(source.width, source.height))
                                            val bitmap = Bitmap.createBitmap(maxOf(1, (source.width * factor).toInt()),
                                                maxOf(1, (source.height * factor).toInt()), Bitmap.Config.ARGB_8888)
                                            try {
                                                bitmap.eraseColor(Color.WHITE)
                                                source.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                                page.canvas.drawBitmap(bitmap, null, RectF(0f, 0f, source.width * scale, source.height * scale), null)
                                            } finally { bitmap.recycle() }
                                        }
                                    } finally { doc.finishPage(page) }
                                }
                            }
                            signal.throwIfCanceled()
                            doc.writeTo(output)
                        }
                    }
                }
                if (signal.isCanceled) callback.onWriteCancelled()
                else callback.onWriteFinished(ranges.map { it }.toTypedArray())
            } catch (_: Exception) {
                if (signal.isCanceled) callback.onWriteCancelled() else callback.onWriteFailed("Błąd wydruku.")
            }
        }
    }
    override fun onFinish() { scope.cancel() }
}
