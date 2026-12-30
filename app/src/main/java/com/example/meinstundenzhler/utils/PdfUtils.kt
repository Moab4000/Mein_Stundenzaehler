package com.example.meinstundenzhler.utils

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.meinstundenzhler.data.Note
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun cacheNotesPdf(context: Context, notes: List<Note>): Uri {
    val pdfDocument = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
    val page = pdfDocument.startPage(pageInfo)
    val canvas = page.canvas
    val paint = Paint()

    var y = 40f

    notes.forEach { note ->
        // Title
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 16f
        canvas.drawText(note.title, 10f, y, paint)
        y += 20

        // Content
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 12f
        canvas.drawText(note.content, 10f, y, paint)
        y += 20

        // Date
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        paint.textSize = 10f
        val formatter = DateTimeFormatter.ofPattern("dd. MMMM yyyy").withZone(ZoneId.systemDefault())
        val dateString = formatter.format(Instant.ofEpochMilli(note.dateMillis))
        val dateWidth = paint.measureText(dateString)
        canvas.drawText(dateString, 585f - dateWidth, y, paint)
        y += 20

        // Separator line
        canvas.drawLine(10f, y, 585f, y, paint)
        y += 20
    }

    pdfDocument.finishPage(page)

    val file = File(context.cacheDir, "notes.pdf")
    pdfDocument.writeTo(FileOutputStream(file))
    pdfDocument.close()

    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
