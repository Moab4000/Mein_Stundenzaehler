package com.example.meinstundenzhler.utils

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.meinstundenzhler.data.Note
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val PAGE_WIDTH = 595
private const val PAGE_HEIGHT = 842
private const val MARGIN_HORIZONTAL = 32f
private const val MARGIN_TOP = 40f
private const val MARGIN_BOTTOM = 40f
private const val CONTENT_WIDTH = (PAGE_WIDTH - 2 * MARGIN_HORIZONTAL).toInt()

private val PDF_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd. MMMM yyyy")
    .withZone(ZoneId.systemDefault())

fun cacheNotesPdf(
    context: Context,
    notes: List<Note>,
    attachmentNamesByNoteId: Map<Long, List<String>> = emptyMap()
): Uri {
    val pdfDocument = PdfDocument()

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = 15f
    }
    val contentPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textSize = 12f
    }
    val attachmentPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(70, 90, 120)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        textSize = 10f
    }
    val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.GRAY
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        textSize = 10f
    }
    val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.LTGRAY
        strokeWidth = 1f
    }

    var pageNumber = 1
    var page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
    var canvas = page.canvas
    var y = MARGIN_TOP

    fun startNewPage() {
        pdfDocument.finishPage(page)
        pageNumber++
        page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        canvas = page.canvas
        y = MARGIN_TOP
    }

    try {
        notes.forEach { note ->
            val titleLayout = StaticLayout.Builder
                .obtain(note.title, 0, note.title.length, titlePaint, CONTENT_WIDTH)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()

            val contentLayout = if (note.content.isNotBlank()) {
                StaticLayout.Builder
                    .obtain(note.content, 0, note.content.length, contentPaint, CONTENT_WIDTH)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .build()
            } else {
                null
            }

            val attachments = attachmentNamesByNoteId[note.id].orEmpty()
            val attachmentLayout = if (attachments.isNotEmpty()) {
                val text = "Attachments: ${attachments.joinToString(", ")}"
                StaticLayout.Builder
                    .obtain(text, 0, text.length, attachmentPaint, CONTENT_WIDTH)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .build()
            } else {
                null
            }

            val dateHeight = 16f
            val blockHeight = titleLayout.height +
                (contentLayout?.let { 6f + it.height } ?: 0f) +
                (attachmentLayout?.let { 6f + it.height } ?: 0f) +
                6f + dateHeight + 18f

            if (y > MARGIN_TOP && y + blockHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                startNewPage()
            }

            // Title
            canvas.save()
            canvas.translate(MARGIN_HORIZONTAL, y)
            titleLayout.draw(canvas)
            canvas.restore()
            y += titleLayout.height

            // Content (wrapped & multi-line)
            if (contentLayout != null) {
                y += 6f
                canvas.save()
                canvas.translate(MARGIN_HORIZONTAL, y)
                contentLayout.draw(canvas)
                canvas.restore()
                y += contentLayout.height
            }

            // Attachment filenames
            if (attachmentLayout != null) {
                y += 6f
                canvas.save()
                canvas.translate(MARGIN_HORIZONTAL, y)
                attachmentLayout.draw(canvas)
                canvas.restore()
                y += attachmentLayout.height
            }

            // Date
            y += 14f
            val dateString = PDF_DATE_FORMATTER.format(Instant.ofEpochMilli(note.dateMillis))
            val dateWidth = datePaint.measureText(dateString)
            canvas.drawText(dateString, PAGE_WIDTH - MARGIN_HORIZONTAL - dateWidth, y, datePaint)
            y += 10f

            // Separator line
            canvas.drawLine(MARGIN_HORIZONTAL, y, PAGE_WIDTH - MARGIN_HORIZONTAL, y, dividerPaint)
            y += 16f
        }

        pdfDocument.finishPage(page)

        val file = File(context.cacheDir, "notes.pdf")
        FileOutputStream(file).use { outputStream ->
            pdfDocument.writeTo(outputStream)
        }

        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } finally {
        pdfDocument.close()
    }
}
