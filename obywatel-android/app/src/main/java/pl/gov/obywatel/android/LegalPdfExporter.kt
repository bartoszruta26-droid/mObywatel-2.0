// SPDX-FileCopyrightText: 2026 mObywatel-2.0 contributors
// SPDX-License-Identifier: EUPL-1.2
package pl.gov.obywatel.android

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream

internal object LegalPdfExporter {
    private const val WIDTH = 595
    private const val HEIGHT = 842
    private const val MARGIN = 42
    private const val TOP = 76
    private const val BOTTOM = 784

    fun write(title: String, text: String, output: OutputStream) {
        require(title.isNotBlank() && text.isNotBlank())
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 11f; typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        // Android's text layout handles Polish glyphs, long URLs, and line wrapping.
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, WIDTH - 2 * MARGIN)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
            .setLineSpacing(3f, 1f).setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE).build()
        val header = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = 10f; typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val pdf = PdfDocument()
        try {
            var start = 0
            var pageNo = 1
            while (start < layout.lineCount) {
                val offset = layout.getLineTop(start)
                var end = start + 1
                while (end < layout.lineCount && layout.getLineBottom(end) - offset <= BOTTOM - TOP) end++
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, pageNo).create())
                val canvas = page.canvas
                val heading = TextPaint(header).apply { textSize = 12f; typeface = Typeface.create("sans-serif", Typeface.BOLD) }
                val headerLayout = StaticLayout.Builder.obtain(title, 0, title.length, heading, WIDTH - 2 * MARGIN)
                    .setMaxLines(2).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
                canvas.save(); canvas.translate(MARGIN.toFloat(), 24f); headerLayout.draw(canvas); canvas.restore()
                canvas.drawLine(MARGIN.toFloat(), 66f, (WIDTH - MARGIN).toFloat(), 66f, header)
                canvas.save()
                canvas.clipRect(MARGIN.toFloat(), TOP.toFloat(), (WIDTH - MARGIN).toFloat(),
                    (TOP + layout.getLineBottom(end - 1) - offset).toFloat())
                canvas.translate(MARGIN.toFloat(), (TOP - offset).toFloat())
                layout.draw(canvas)
                canvas.restore()
                canvas.drawLine(MARGIN.toFloat(), 800f, (WIDTH - MARGIN).toFloat(), 800f, header)
                canvas.drawText("Informacje prawne • eksport z aplikacji", MARGIN.toFloat(), 817f, header)
                header.textAlign = Paint.Align.RIGHT
                canvas.drawText("Strona $pageNo", (WIDTH - MARGIN).toFloat(), 817f, header)
                header.textAlign = Paint.Align.LEFT
                pdf.finishPage(page)
                start = end; pageNo++
            }
            pdf.writeTo(output)
        } finally { pdf.close() }
    }
}

@Composable
internal fun LegalPdfExportButton(entry: LegalInformationEntry, displayedText: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri, "wt") ?: error("Brak strumienia zapisu.")
                        output.use { LegalPdfExporter.write(entry.pageTitle, displayedText, it) }
                    }
                    status = "Zapisano opracowanie PDF."
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { status = "Nie udało się zapisać opracowania PDF." }
                finally { busy = false }
            }
        }
    }
    OutlinedButton(enabled = !busy && displayedText.isNotBlank(),
        onClick = { save.launch(entry.id + ".pdf") }, modifier = Modifier.fillMaxWidth()) {
        Text(if (busy) "Zapisywanie PDF…" else "Eksportuj to opracowanie do PDF")
    }
    if (displayedText.isNotBlank()) PrintPdfButton("Drukuj opracowanie") {
        java.io.ByteArrayOutputStream().use { out ->
            LegalPdfExporter.write(entry.pageTitle, displayedText, out)
            out.toByteArray()
        }
    }
    if (status.isNotBlank()) Text(status)
}
