// SPDX-FileCopyrightText: 2026 bartoszruta26-droid
// SPDX-License-Identifier: CC0-1.0
package pl.gov.obywatel.android

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

internal data class MedicalCertificatePdfField(
    val sourceLabel: String,
    val sourceValue: String,
    val targetLabel: String,
    val targetValue: String
)

/** Creates a printable bilingual PDF with aligned source/translation columns when requested. */
internal fun createBilingualMedicalCertificatePdf(
    sourceLanguage: String,
    targetLanguage: String,
    fields: List<MedicalCertificatePdfField>,
    doctorName: String = "",
    doctorPractice: String = "",
    doctorAddress: String = "",
    doctorRegister: String = "",
    doctorContact: String = "",
    doctorQualifications: String = "",
    doctorSpecialty: String = "",
    sideBySideFields: Boolean = false,
    documentTitle: String = "INTERNATIONAL MEDICAL CERTIFICATE",
    issuerHeading: String = "ATTENDING PHYSICIAN",
    signatureCaption: String = "Physician's handwritten signature (sign after printing)",
    stampCaption: String = "Physician identification / stamp details",
    patientSignatureCaption: String = "Patient's handwritten signature (if required)",
    dateAndPlaceCaption: String = "Date and place"
): ByteArray {
    val document = PdfDocument()
    val output = ByteArrayOutputStream()
    val pageWidth = 595
    val pageHeight = 842
    val compact = sideBySideFields && documentTitle == "FOREIGN PRESCRIPTION / RECEPTA ZAGRANICZNA"
    val margin = if (compact) 28f else 36f
    val rowPadding = if (compact) 6f else 10f
    val rowSpacing = if (compact) 0f else 5f
    val lineHeight = if (compact) 11f else 11.5f
    val contentWidth = pageWidth - margin * 2
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textSize = 16f
    }
    val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textSize = 9.2f
    }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 8.5f }
    val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 7.4f }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.7f
    }
    var pageNumber = 0
    var page: PdfDocument.Page? = null
    var canvas: android.graphics.Canvas? = null
    var y = 0f

    fun finishPage() {
        page?.let { current ->
            val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 8f
                textAlign = Paint.Align.CENTER
            }
            current.canvas.drawText(pageNumber.toString(), pageWidth / 2f, pageHeight - 16f, footer)
            document.finishPage(current)
        }
        page = null
        canvas = null
    }

    fun startPage() {
        pageNumber++
        page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        canvas = page!!.canvas
        y = margin
        canvas!!.drawText(documentTitle, margin, y, titlePaint)
        y += 19f
        canvas!!.drawText("ORIGINAL / ${sourceLanguage.uppercase()}     |     TRANSLATION / ${targetLanguage.uppercase()}", margin, y, mutedPaint)
        y += 17f
        // Practice identity and contact information belong in the document header, not in the stamp panel.
        val headerLines = listOf(
            doctorPractice,
            doctorAddress,
            doctorContact
        ).filter { it.isNotBlank() }
        if (headerLines.isNotEmpty()) {
            headerLines.forEach { line ->
                var remaining = line
                while (remaining.isNotEmpty()) {
                    val count = mutedPaint.breakText(remaining, true, contentWidth, null).coerceAtLeast(1)
                    var end = count
                    if (count < remaining.length) {
                        val space = remaining.lastIndexOf(' ', count - 1)
                        if (space > 0) end = space
                    }
                    canvas!!.drawText(remaining.substring(0, end).trimEnd(), margin, y, mutedPaint)
                    remaining = remaining.substring(end).trimStart()
                    y += 10f
                }
            }
            y += 4f
            canvas!!.drawLine(margin, y, margin + contentWidth, y, borderPaint)
            y += 12f
        }
    }

    fun wrapLines(text: String, paint: Paint, width: Float): List<String> {
        val value = text.ifBlank { "—" }
        val lines = mutableListOf<String>()
        var remaining = value
        while (remaining.isNotEmpty()) {
            val count = paint.breakText(remaining, true, width, null).coerceAtLeast(1)
            var end = count
            if (count < remaining.length) {
                val space = remaining.lastIndexOf(' ', count - 1)
                if (space > 0) end = space
            }
            lines += remaining.substring(0, end).trimEnd()
            remaining = remaining.substring(end).trimStart()
        }
        return lines
    }

    fun drawWrapped(text: String, paint: Paint, indent: Float = 0f) {
        wrapLines(text, paint, contentWidth - indent).forEach { line ->
            if (y > pageHeight - margin - 22f) {
                finishPage()
                startPage()
            }
            canvas!!.drawText(line, margin + indent, y, paint)
            y += paint.textSize + 3f
        }
    }

    fun drawSideBySideField(field: MedicalCertificatePdfField) {
        val gap = 14f
        val columnWidth = (contentWidth - gap) / 2f
        val leftLabels = wrapLines(field.sourceLabel, headingPaint, columnWidth)
        val rightLabels = wrapLines(field.targetLabel, headingPaint, columnWidth)
        val left = leftLabels + wrapLines(field.sourceValue, bodyPaint, columnWidth)
        val right = rightLabels + wrapLines(field.targetValue, bodyPaint, columnWidth)
        val bottom = pageHeight - margin - 24f
        val total = maxOf(left.size, right.size)
        var offset = 0
        while (offset < total) {
            var capacity = ((bottom - y - rowPadding) / lineHeight).toInt()
            if (capacity < 1 || (offset == 0 && capacity < total && total * lineHeight + rowPadding <= bottom - margin - 36f)) {
                finishPage()
                startPage()
                capacity = ((bottom - y - rowPadding) / lineHeight).toInt()
            }
            check(capacity > 0) { "PDF header leaves no space for document fields" }
            val count = minOf(capacity, total - offset)
            val rowHeight = count * lineHeight + rowPadding
            // Compact rows use y as the upper edge, never as the first text baseline.
            val rowTop = if (compact) y else y - 7f
            val rowBottom = y + rowHeight - (if (compact) 0f else 3f)
            val firstBaseline = if (compact) rowTop + 11.5f else y
            val divider = margin + columnWidth + gap / 2f
            canvas!!.drawLine(divider, rowTop, divider, if (compact) rowBottom else rowBottom - 1f, borderPaint)
            for (index in offset until offset + count) {
                val lineY = firstBaseline + (index - offset) * lineHeight
                left.getOrNull(index)?.let { line ->
                    canvas!!.drawText(line, margin, lineY, if (index < leftLabels.size) headingPaint else bodyPaint)
                }
                right.getOrNull(index)?.let { line ->
                    canvas!!.drawText(line, margin + columnWidth + gap, lineY, if (index < rightLabels.size) headingPaint else bodyPaint)
                }
            }
            y += rowHeight
            canvas!!.drawLine(margin, rowBottom, margin + contentWidth, rowBottom, borderPaint)
            y += rowSpacing
            offset += count
        }
    }

    try {
        startPage()
        if (sideBySideFields) {
            fields.forEach(::drawSideBySideField)
        } else {
            fields.forEach { field ->
                val sourceLabelLines = wrapLines(field.sourceLabel, headingPaint, contentWidth)
                drawWrapped(field.sourceLabel, headingPaint)
                drawWrapped(field.sourceValue, bodyPaint, 8f)
                drawWrapped(field.targetLabel, headingPaint)
                drawWrapped(field.targetValue, bodyPaint, 8f)
                y += 7f
            }
        }
        if (fields.isEmpty()) drawWrapped("No document fields have been completed.", bodyPaint)

        val stampLines = listOf(
            "Name: " + doctorName.ifBlank { "not provided" },
            "Professional title: " + doctorQualifications.ifBlank { "not provided" },
            "Specialty: " + doctorSpecialty.ifBlank { "not provided" },
            "Professional licence / register number: " + doctorRegister.ifBlank { "not provided" }
        )
        val panelWidthForMeasure = contentWidth - 220f
        val panelHeight = maxOf(78f, 29f + stampLines.sumOf { wrapLines(it, mutedPaint, panelWidthForMeasure - 12f).size } * 9f)
        val signatureSpace = if (compact) 50f else 85f
        if (y + panelHeight + signatureSpace > pageHeight - margin) {
            finishPage()
            startPage()
        }
        y += 12f
        drawWrapped(issuerHeading, headingPaint)
        y += 4f
        val panelTop = y
        val panelLeft = margin + 220f
        val panelWidth = contentWidth - 220f
        canvas!!.drawRect(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, borderPaint)
        var panelY = panelTop + 12f
        canvas!!.drawText(stampCaption, panelLeft + 6f, panelY, headingPaint)
        panelY += 13f
        stampLines.forEach { line ->
            wrapLines(line, mutedPaint, panelWidth - 12f).forEach { wrapped ->
                canvas!!.drawText(wrapped, panelLeft + 6f, panelY, mutedPaint)
                panelY += 9f
            }
        }
        val signatureY = panelTop + panelHeight - 8f
        canvas!!.drawLine(margin, signatureY, margin + 195f, signatureY, bodyPaint)
        y = panelTop + panelHeight + 14f
        canvas!!.drawText(signatureCaption, margin, y, mutedPaint)
        if (!compact) {
            y += 23f
            canvas!!.drawLine(margin, y, margin + 195f, y, bodyPaint)
            canvas!!.drawLine(panelLeft, y, panelLeft + panelWidth, y, bodyPaint)
            y += 12f
            canvas!!.drawText(patientSignatureCaption, margin, y, mutedPaint)
            canvas!!.drawText(dateAndPlaceCaption, panelLeft, y, mutedPaint)
        }
        finishPage()
        document.writeTo(output)
        return output.toByteArray()
    } finally {
        page?.let { runCatching { document.finishPage(it) } }
        document.close()
        output.close()
    }
}
