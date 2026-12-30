package com.example.meinstundenzhler.utils

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.meinstundenzhler.data.MonthlyList
import com.example.meinstundenzhler.data.MonthlyListRepository
import com.example.meinstundenzhler.data.Shift
import com.example.meinstundenzhler.data.ShiftRepository
import kotlinx.coroutines.flow.first
import java.io.File
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/* ---------- Open (Cache) ---------- */

suspend fun cacheMonthPdf(
    context: Context,
    listId: Long,
    monthlyRepo: MonthlyListRepository,
    shiftRepo: ShiftRepository
): Uri {
    val monthly = monthlyRepo.getById(listId).first() ?: error("List not found")
    val shifts = shiftRepo.getByMonthlyList(listId).first().sortedBy { it.startEpochMillis }

    val pdf = PdfDocument()
    drawMonthReport(pdf, monthly, shifts, context)

    val fileName = "Statement_${monthNameFromContext(context, monthly.monthIndex)}_${monthly.year}.pdf"
    val outFile = File(context.cacheDir, fileName)
    outFile.outputStream().use { pdf.writeTo(it) }
    pdf.close()

    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        outFile
    )
}

/* -------------------- Drawing -------------------- */

private fun drawMonthReport(
    pdf: PdfDocument,
    monthly: MonthlyList,
    shifts: List<Shift>,
    context: Context
) {
    // A4 @ 72dpi
    val pageW = 595
    val pageH = 842
    val margin = 36f
    val line = 16f
    val bottom = pageH - margin

    // Are there any breaks?
    val totalBreakMin = shifts.sumOf { it.breakMinutes.toLong() }
    val hasBreaks = totalBreakMin > 0

    // Column positions
    val colDate = margin
    val colFrom = margin + 110
    val colTo   = colFrom + 60
    val colDur  = colTo + 60
    val colBreak = if (hasBreaks) colDur + 60 else null
    val colAmtRight = pageW - margin   // right-aligned

    // Paints
    val text = Paint().apply { isAntiAlias = true; textSize = 12f }
    val bold = Paint(text).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }

    // Tabular figures
    val num = Paint(text).apply { fontFeatureSettings = "tnum" }
    val numBold = Paint(bold).apply { fontFeatureSettings = "tnum" }

    val section = Paint(bold).apply { textSize = 14f }
    val divider = Paint(text).apply { color = Color.LTGRAY; strokeWidth = 0.7f }

    // Formatters
    val fmtCurr = NumberFormat.getCurrencyInstance(Locale.GERMANY)
    val zone = ZoneId.systemDefault()
    val dfDate = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    // Sums (break is taken into account, but NOT printed separately in the duration)
    val minutes = shifts.sumOf { s -> computeDurationMinutes(s.startEpochMillis, s.endEpochMillis, s.breakMinutes) }
    val earned = minutes / 60.0 * monthly.hourlyWage
    val totalWithCarry = earned + monthly.previousDebt
    val carryThisMonth = monthly.monthlyIncome?.let { totalWithCarry - it }

    // Local page counter
    var pageIndex = 0
    fun newPage(): PdfDocument.Page {
        pageIndex += 1
        val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex).create()
        return pdf.startPage(info)
    }
    fun Paint.drawRight(textStr: String, xRight: Float, y: Float, canvas: android.graphics.Canvas) {
        canvas.drawText(textStr, xRight - measureText(textStr), y, this)
    }

    var page = newPage()
    var c = page.canvas
    var y = margin

    // --- Header ---
    fun drawHeader() {
        c.drawText(
            "Statement – ${monthNameFromContext(context, monthly.monthIndex)} ${monthly.year}",
            margin, y, bold.apply { textSize = 18f }
        )
        bold.textSize = 12f
        y += line * 1.2f
    }

    // --- Table header ---
    fun drawTableHeader() {
        c.drawText("Date", colDate, y, bold)
        c.drawText("From",   colFrom, y, bold)
        c.drawText("To",   colTo,   y, bold)
        c.drawText("Duration", colDur,  y, bold)
        colBreak?.let { c.drawText("Break", it, y, bold) }
        bold.drawRight("Amount", colAmtRight, y, c)
        y += line * 0.8f
        c.drawLine(margin, y, pageW - margin, y, text)
        y += line
    }

    // — Helper for table wrapping
    fun checkPageForTable(lines: Float = 1f) {
        if (y > bottom - line * lines) {
            pdf.finishPage(page)
            page = newPage()
            c = page.canvas
            y = margin
            drawHeader()
            drawTableHeader()
        }
    }

    // — Helper for summary lines
    fun drawKV(
        label: String,
        value: String,
        emphasize: Boolean = false,
        valueColor: Int? = null,
        numeric: Boolean = true
    ) {
        val lp = if (emphasize) bold else text
        val baseValuePaint = when {
            numeric && emphasize -> numBold
            numeric && !emphasize -> num
            !numeric && emphasize -> bold
            else -> text
        }
        val vp = Paint(baseValuePaint).apply { valueColor?.let { color = it } }

        c.drawText(label, margin, y, lp)
        vp.drawRight(value, colAmtRight, y, c)
        y += line
    }

    // Start page
    drawHeader()
    drawTableHeader()

    // --- Table rows ---
    shifts.forEach { s ->
        val start = Instant.ofEpochMilli(s.startEpochMillis).atZone(zone)
        val end   = Instant.ofEpochMilli(s.endEpochMillis).atZone(zone)
        val dMin  = computeDurationMinutes(s.startEpochMillis, s.endEpochMillis, s.breakMinutes)
        val amount = dMin / 60.0 * monthly.hourlyWage

        checkPageForTable()
        c.drawText(dfDate.format(start), colDate, y, text)
        c.drawText("%02d:%02d".format(start.hour, start.minute), colFrom, y, text)
        c.drawText("%02d:%02d".format(end.hour,   end.minute),   colTo,   y, text)
        c.drawText(formatHours(dMin), colDur, y, num)

        // The column is only shown if there are breaks somewhere
        colBreak?.let { x ->
            if (s.breakMinutes > 0) {
                c.drawText("${s.breakMinutes} min", x, y, num)
            } else {
                c.drawText("—", x, y, text)
            }
        }

        num.drawRight(fmtCurr.format(amount), colAmtRight, y, c)
        y += line
    }

    // --- Summary ---
    fun ensureSpace(linesNeeded: Float) {
        if (y > bottom - line * linesNeeded) {
            pdf.finishPage(page)
            page = newPage()
            c = page.canvas
            y = margin
            drawHeader()
        } else {
            y += line * 0.6f
        }
    }

    fun drawSummary() {
        ensureSpace(7f)
        c.drawLine(margin, y, pageW - margin, y, divider)
        y += line * 0.8f
        c.drawText("Summary", margin, y, section)
        y += line

        drawKV("Carry-over previous month", "%+.2f €".format(monthly.previousDebt))
        drawKV("Working time", "${formatHours(minutes)} h")
        drawKV("Earnings", fmtCurr.format(earned))
        drawKV("Total incl. carry-over", fmtCurr.format(totalWithCarry), emphasize = true)

        monthly.monthlyIncome?.let { inc ->
            drawKV("Monthly earnings", fmtCurr.format(inc))
            val carry = carryThisMonth ?: 0.0
            val color = if (carry < 0) Color.RED else Color.rgb(0, 120, 0)
            drawKV("Carry-over (this month)", "%+.2f €".format(carry), emphasize = true, valueColor = color)
        }
    }

    drawSummary()
    pdf.finishPage(page)
}
