package com.example.data.export

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.TeamMemberEntity
import java.io.OutputStream

/**
 * Native Android PdfDocument exporter generating a clean, landscape A4 ledger sheet
 * with full Turkish character fidelity (ç, ğ, ı, İ, ö, ş, ü), colored 1/2 cells,
 * weekend tinting, and per-person Total column (without bottom Genel Toplam row).
 */
object PdfExporter {

    private const val PAGE_WIDTH = 842   // A4 landscape width in PostScript points
    private const val PAGE_HEIGHT = 595  // A4 landscape height in PostScript points

    fun writePdf(
        outputStream: OutputStream,
        year: Int,
        month: Int,
        daysInMonth: Int,
        members: List<TeamMemberEntity>,
        countsByKey: Map<Pair<Int, Int>, Int>
    ) {
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val marginX = 24f
            val marginTop = 24f
            val contentWidth = PAGE_WIDTH - marginX * 2

            // Colors
            val pineColor = Color.rgb(15, 107, 92)       // #0F6B5C
            val darkPineColor = Color.rgb(10, 79, 68)    // #0A4F44
            val level1Bg = Color.rgb(213, 237, 231)      // #D5EDE7
            val level1Text = Color.rgb(10, 73, 62)       // #0A493E
            val totalBg = Color.rgb(248, 231, 221)       // #F8E7DD
            val totalText = Color.rgb(125, 52, 17)       // #7D3411
            val stripeBg = Color.rgb(248, 246, 240)      // #F8F6F0
            val weekendBg = Color.rgb(239, 235, 226)     // #EFEBE2
            val gridLineColor = Color.rgb(210, 206, 198)
            val inkColor = Color.rgb(26, 34, 32)
            val mutedColor = Color.rgb(105, 118, 115)

            // Background
            canvas.drawColor(Color.WHITE)

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.6f
                color = gridLineColor
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }

            // Header Banner
            val bannerHeight = 52f
            val bannerRect = RectF(marginX, marginTop, marginX + contentWidth, marginTop + bannerHeight)
            fillPaint.color = pineColor
            canvas.drawRoundRect(bannerRect, 8f, 8f, fillPaint)

            val monthTitle = DateUtils.monthYearTitle(year, month)
            textPaint.apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText("IDOB Sayılar — $monthTitle ($daysInMonth Gün)", marginX + 16f, marginTop + 25f, textPaint)

            textPaint.apply {
                color = Color.argb(215, 255, 255, 255)
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText("Günlük çalışma / çalma sayıları (1 veya 2)", marginX + 16f, marginTop + 41f, textPaint)

            // Legend on right side of banner
            val legendY = marginTop + 26f
            val legendRight = marginX + contentWidth - 16f
            fillPaint.color = Color.WHITE
            canvas.drawRoundRect(RectF(legendRight - 108f, legendY - 10f, legendRight - 94f, legendY + 4f), 3f, 3f, fillPaint)
            textPaint.apply {
                color = pineColor
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("1", legendRight - 101f, legendY, textPaint)

            textPaint.apply {
                color = Color.WHITE
                textSize = 9f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText("= Tek", legendRight - 90f, legendY, textPaint)

            fillPaint.color = darkPineColor
            canvas.drawRoundRect(RectF(legendRight - 52f, legendY - 10f, legendRight - 38f, legendY + 4f), 3f, 3f, fillPaint)
            textPaint.apply {
                color = Color.WHITE
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("2", legendRight - 45f, legendY, textPaint)

            textPaint.apply {
                color = Color.WHITE
                textSize = 9f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText("= Çift", legendRight - 34f, legendY, textPaint)

            // Table geometry
            val tableTop = marginTop + bannerHeight + 16f
            val noColW = 24f
            val nameColW = 92f
            val totalColW = 40f
            val dayColW = (contentWidth - noColW - nameColW - totalColW) / daysInMonth.coerceAtLeast(1)

            val headerH = 34f
            val rowCount = members.size.coerceAtLeast(12)
            val availableBodyH = PAGE_HEIGHT - tableTop - headerH - 42f
            val rowH = (availableBodyH / rowCount).coerceIn(24f, 36f)

            // Table Header Row
            fillPaint.color = darkPineColor
            canvas.drawRect(marginX, tableTop, marginX + contentWidth, tableTop + headerH, fillPaint)

            textPaint.apply {
                color = Color.WHITE
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val headerCenterY = tableTop + headerH / 2f + 3f
            canvas.drawText("No", marginX + noColW / 2f, headerCenterY, textPaint)

            textPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("Kişi", marginX + noColW + 6f, headerCenterY, textPaint)

            var curX = marginX + noColW + nameColW
            for (day in 1..daysInMonth) {
                val isWeekend = DateUtils.isWeekend(year, month, day)
                if (isWeekend) {
                    fillPaint.color = Color.argb(40, 0, 0, 0)
                    canvas.drawRect(curX, tableTop, curX + dayColW, tableTop + headerH, fillPaint)
                }
                textPaint.apply {
                    color = Color.WHITE
                    textSize = 8f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(day.toString(), curX + dayColW / 2f, tableTop + 15f, textPaint)

                textPaint.apply {
                    color = Color.argb(200, 255, 255, 255)
                    textSize = 6.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                }
                val dayLabel = DateUtils.shortDayLabel(year, month, day)
                canvas.drawText(dayLabel, curX + dayColW / 2f, tableTop + 26f, textPaint)
                canvas.drawLine(curX, tableTop, curX, tableTop + headerH, strokePaint)
                curX += dayColW
            }

            // Total column header
            fillPaint.color = Color.argb(55, 0, 0, 0)
            canvas.drawRect(curX, tableTop, curX + totalColW, tableTop + headerH, fillPaint)
            textPaint.apply {
                color = Color.WHITE
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Total", curX + totalColW / 2f, headerCenterY, textPaint)

            // Body Rows (NO Genel Toplam row at bottom)
            var curY = tableTop + headerH
            members.forEachIndexed { idx, member ->
                val baseBg = if (idx % 2 == 0) Color.WHITE else stripeBg
                fillPaint.color = baseBg
                canvas.drawRect(marginX, curY, marginX + noColW + nameColW, curY + rowH, fillPaint)

                val textMidY = curY + rowH / 2f + 3f

                // Order number
                textPaint.apply {
                    color = mutedColor
                    textSize = 8.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("${idx + 1}", marginX + noColW / 2f, textMidY, textPaint)

                // Member name (Turkish-safe)
                textPaint.apply {
                    color = inkColor
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.LEFT
                }
                canvas.drawText(member.name.take(18), marginX + noColW + 6f, textMidY, textPaint)

                // Day cells
                var cellX = marginX + noColW + nameColW
                var memberTotal = 0
                for (day in 1..daysInMonth) {
                    val count = countsByKey[member.id to day] ?: 0
                    memberTotal += count
                    val isWeekend = DateUtils.isWeekend(year, month, day)

                    fillPaint.color = when {
                        count >= 2 -> pineColor
                        count == 1 -> level1Bg
                        isWeekend -> weekendBg
                        else -> baseBg
                    }
                    canvas.drawRect(cellX, curY, cellX + dayColW, curY + rowH, fillPaint)
                    canvas.drawRect(cellX, curY, cellX + dayColW, curY + rowH, strokePaint)

                    if (count > 0) {
                        textPaint.apply {
                            color = if (count >= 2) Color.WHITE else level1Text
                            textSize = 9f
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            textAlign = Paint.Align.CENTER
                        }
                        canvas.drawText(count.toString(), cellX + dayColW / 2f, textMidY, textPaint)
                    } else {
                        textPaint.apply {
                            color = Color.rgb(190, 195, 193)
                            textSize = 8f
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                            textAlign = Paint.Align.CENTER
                        }
                        canvas.drawText("·", cellX + dayColW / 2f, textMidY, textPaint)
                    }
                    cellX += dayColW
                }

                // Per-person Total cell
                fillPaint.color = if (memberTotal > 0) totalBg else baseBg
                canvas.drawRect(cellX, curY, cellX + totalColW, curY + rowH, fillPaint)
                canvas.drawRect(cellX, curY, cellX + totalColW, curY + rowH, strokePaint)
                textPaint.apply {
                    color = if (memberTotal > 0) totalText else mutedColor
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(memberTotal.toString(), cellX + totalColW / 2f, textMidY, textPaint)

                // Outer row borders for No & Name columns
                canvas.drawRect(marginX, curY, marginX + noColW, curY + rowH, strokePaint)
                canvas.drawRect(marginX + noColW, curY, marginX + noColW + nameColW, curY + rowH, strokePaint)

                curY += rowH
            }

            // Footer caption
            textPaint.apply {
                color = mutedColor
                textSize = 8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText("IDOB Sayılar • $monthTitle • ${members.size} Kişilik Çizelge", marginX, PAGE_HEIGHT - 16f, textPaint)

            document.finishPage(page)
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    /**
     * Generates a portrait A4 summary PDF containing only each person's cumulative
     * totals up to the last recorded day (no daily grid, no combined grand total row).
     */
    fun writeSummaryPdf(
        outputStream: OutputStream,
        rangeLabel: String,
        rows: List<com.example.ui.state.MemberSummaryRow>
    ) {
        val pageW = 595 // A4 portrait width
        val pageH = 842 // A4 portrait height
        val document = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val marginX = 36f
            val marginTop = 36f
            val contentW = pageW - marginX * 2

            val pineColor = Color.rgb(15, 107, 92)       // #0F6B5C
            val darkPineColor = Color.rgb(10, 79, 68)    // #0A4F44
            val totalBg = Color.rgb(248, 231, 221)       // #F8E7DD
            val totalText = Color.rgb(125, 52, 17)       // #7D3411
            val stripeBg = Color.rgb(248, 246, 240)      // #F8F6F0
            val trackBg = Color.rgb(228, 231, 229)
            val gridLineColor = Color.rgb(210, 206, 198)
            val inkColor = Color.rgb(26, 34, 32)
            val mutedColor = Color.rgb(105, 118, 115)

            canvas.drawColor(Color.WHITE)

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
                color = gridLineColor
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

            // Header Banner
            val bannerH = 68f
            fillPaint.color = pineColor
            canvas.drawRoundRect(
                RectF(marginX, marginTop, marginX + contentW, marginTop + bannerH),
                10f,
                10f,
                fillPaint
            )

            textPaint.apply {
                color = Color.WHITE
                textSize = 19f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText("IDOB Sayılar — Kişi Toplamları", marginX + 20f, marginTop + 31f, textPaint)

            textPaint.apply {
                color = Color.argb(220, 255, 255, 255)
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText("Genel • $rangeLabel", marginX + 20f, marginTop + 50f, textPaint)

            // Table geometry
            val tableTop = marginTop + bannerH + 22f
            val colNo = 34f
            val colName = 165f
            val colActive = 68f
            val colSingle = 52f
            val colDouble = 52f
            val colLast = 86f
            val colTotal = contentW - (colNo + colName + colActive + colSingle + colDouble + colLast)

            val headerH = 34f
            fillPaint.color = darkPineColor
            canvas.drawRect(marginX, tableTop, marginX + contentW, tableTop + headerH, fillPaint)

            val headerY = tableTop + headerH / 2f + 4f
            textPaint.apply {
                color = Color.WHITE
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            var hx = marginX
            canvas.drawText("No", hx + colNo / 2f, headerY, textPaint)
            hx += colNo
            textPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("Kişi", hx + 10f, headerY, textPaint)
            hx += colName
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("Aktif Gün", hx + colActive / 2f, headerY, textPaint)
            hx += colActive
            canvas.drawText("Tek (1)", hx + colSingle / 2f, headerY, textPaint)
            hx += colSingle
            canvas.drawText("Çift (2)", hx + colDouble / 2f, headerY, textPaint)
            hx += colDouble
            canvas.drawText("Son Kayıt", hx + colLast / 2f, headerY, textPaint)
            hx += colLast
            fillPaint.color = Color.argb(55, 0, 0, 0)
            canvas.drawRect(hx, tableTop, hx + colTotal, tableTop + headerH, fillPaint)
            canvas.drawText("Toplam", hx + colTotal / 2f, headerY, textPaint)

            val maxTotal = rows.maxOfOrNull { it.total } ?: 0
            val rowH = 44f
            var curY = tableTop + headerH

            rows.forEachIndexed { idx, row ->
                val baseBg = if (idx % 2 == 0) Color.WHITE else stripeBg
                fillPaint.color = baseBg
                canvas.drawRect(marginX, curY, marginX + contentW - colTotal, curY + rowH, fillPaint)

                fillPaint.color = if (row.total > 0) totalBg else baseBg
                canvas.drawRect(marginX + contentW - colTotal, curY, marginX + contentW, curY + rowH, fillPaint)

                val midY = curY + rowH / 2f + 3.5f
                var cx = marginX

                // No
                textPaint.apply {
                    color = mutedColor
                    textSize = 10f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("${idx + 1}", cx + colNo / 2f, midY, textPaint)
                canvas.drawRect(cx, curY, cx + colNo, curY + rowH, strokePaint)
                cx += colNo

                // Name + subtle progress bar
                textPaint.apply {
                    color = inkColor
                    textSize = 11.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.LEFT
                }
                canvas.drawText(row.member.name.take(20), cx + 10f, curY + 21f, textPaint)
                val barLeft = cx + 10f
                val barRight = cx + colName - 14f
                val barTop = curY + 28f
                val barBottom = curY + 32.5f
                fillPaint.color = trackBg
                canvas.drawRoundRect(RectF(barLeft, barTop, barRight, barBottom), 2.5f, 2.5f, fillPaint)
                if (maxTotal > 0 && row.total > 0) {
                    val ratio = (row.total.toFloat() / maxTotal.toFloat()).coerceIn(0.05f, 1f)
                    fillPaint.color = pineColor
                    canvas.drawRoundRect(
                        RectF(barLeft, barTop, barLeft + (barRight - barLeft) * ratio, barBottom),
                        2.5f,
                        2.5f,
                        fillPaint
                    )
                }
                canvas.drawRect(cx, curY, cx + colName, curY + rowH, strokePaint)
                cx += colName

                // Active days
                textPaint.apply {
                    color = if (row.activeDays > 0) inkColor else mutedColor
                    textSize = 10.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(row.activeDays.toString(), cx + colActive / 2f, midY, textPaint)
                canvas.drawRect(cx, curY, cx + colActive, curY + rowH, strokePaint)
                cx += colActive

                // Single days
                canvas.drawText(row.singleCountDays.toString(), cx + colSingle / 2f, midY, textPaint)
                canvas.drawRect(cx, curY, cx + colSingle, curY + rowH, strokePaint)
                cx += colSingle

                // Double days
                canvas.drawText(row.doubleCountDays.toString(), cx + colDouble / 2f, midY, textPaint)
                canvas.drawRect(cx, curY, cx + colDouble, curY + rowH, strokePaint)
                cx += colDouble

                // Last recorded date
                textPaint.apply {
                    color = mutedColor
                    textSize = 9.5f
                }
                canvas.drawText(row.lastRecordedDate?.formattedShort() ?: "—", cx + colLast / 2f, midY, textPaint)
                canvas.drawRect(cx, curY, cx + colLast, curY + rowH, strokePaint)
                cx += colLast

                // Total
                textPaint.apply {
                    color = if (row.total > 0) totalText else mutedColor
                    textSize = 13f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(row.total.toString(), cx + colTotal / 2f, midY + 1f, textPaint)
                canvas.drawRect(cx, curY, cx + colTotal, curY + rowH, strokePaint)

                curY += rowH
            }

            // Footer caption (NO Genel Toplam row)
            textPaint.apply {
                color = mutedColor
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText("IDOB Sayılar • Kişi Bazlı Toplam Özet Raporu • $rangeLabel", marginX, pageH - 26f, textPaint)

            document.finishPage(page)
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }
}
