package com.example.data.export

import com.example.data.local.TeamMemberEntity
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin, zero-dependency Office Open XML (.xlsx) generator.
 * Produces a valid Excel workbook with UTF-8 inline strings (preserving Turkish characters
 * ç, ğ, ı, İ, ö, ş, ü), styled header/total rows, frozen panes, column widths, and live SUM formulas
 * with pre-computed cached values so Excel, Google Sheets, and LibreOffice all render identically.
 */
object XlsxExporter {

    fun writeWorkbook(
        outputStream: OutputStream,
        year: Int,
        month: Int,
        daysInMonth: Int,
        members: List<TeamMemberEntity>,
        countsByKey: Map<Pair<Int, Int>, Int> // (memberId, day) -> count
    ) {
        val monthTitle = DateUtils.monthYearTitle(year, month)
        val safeSheetName = sanitizeSheetName(monthTitle)

        ZipOutputStream(outputStream).use { zip ->
            zip.putUtf8("[Content_Types].xml", contentTypesXml())
            zip.putUtf8("_rels/.rels", rootRelsXml())
            zip.putUtf8("xl/workbook.xml", workbookXml(safeSheetName))
            zip.putUtf8("xl/_rels/workbook.xml.rels", workbookRelsXml())
            zip.putUtf8("xl/styles.xml", stylesXml())
            zip.putUtf8(
                "xl/worksheets/sheet1.xml",
                sheetXml(
                    monthTitle = monthTitle,
                    year = year,
                    month = month,
                    daysInMonth = daysInMonth,
                    members = members,
                    countsByKey = countsByKey
                )
            )
        }
    }

    fun writeSummaryWorkbook(
        outputStream: OutputStream,
        rangeLabel: String,
        rows: List<com.example.ui.state.MemberSummaryRow>
    ) {
        val safeSheetName = sanitizeSheetName("Toplam Özet")
        ZipOutputStream(outputStream).use { zip ->
            zip.putUtf8("[Content_Types].xml", contentTypesXml())
            zip.putUtf8("_rels/.rels", rootRelsXml())
            zip.putUtf8("xl/workbook.xml", workbookXml(safeSheetName))
            zip.putUtf8("xl/_rels/workbook.xml.rels", workbookRelsXml())
            zip.putUtf8("xl/styles.xml", stylesXml())
            zip.putUtf8(
                "xl/worksheets/sheet1.xml",
                summarySheetXml(rangeLabel = rangeLabel, rows = rows)
            )
        }
    }

    private fun summarySheetXml(
        rangeLabel: String,
        rows: List<com.example.ui.state.MemberSummaryRow>
    ): String {
        val sb = StringBuilder(8192)
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")

        sb.append("""<sheetViews><sheetView tabSelected="1" workbookViewId="0">""")
        sb.append("""<pane ySplit="3" topLeftCell="A4" activePane="bottomLeft" state="frozen"/>""")
        sb.append("""</sheetView></sheetViews>""")

        // Columns: A=No, B=Kişi, C=Toplam, D=Aktif Gün, E=Tek (1), F=Çift (2), G=Son Kayıt
        sb.append("<cols>")
        sb.append("""<col min="1" max="1" width="6" customWidth="1"/>""")
        sb.append("""<col min="2" max="2" width="22" customWidth="1"/>""")
        sb.append("""<col min="3" max="3" width="12" customWidth="1"/>""")
        sb.append("""<col min="4" max="4" width="12" customWidth="1"/>""")
        sb.append("""<col min="5" max="5" width="10" customWidth="1"/>""")
        sb.append("""<col min="6" max="6" width="10" customWidth="1"/>""")
        sb.append("""<col min="7" max="7" width="16" customWidth="1"/>""")
        sb.append("</cols>")

        sb.append("<sheetData>")

        // Row 1: Title banner
        sb.append("""<row r="1" ht="30" customHeight="1">""")
        sb.append(inlineStrCell("A1", "IDOB Sayılar — Genel Kişi Toplamları", style = 1))
        for (c in 1..6) {
            sb.append("""<c r="${colLetter(c)}1" s="1"/>""")
        }
        sb.append("</row>")

        // Row 2: Range subtitle
        sb.append("""<row r="2" ht="19" customHeight="1">""")
        sb.append(inlineStrCell("A2", "Tarih aralığı: $rangeLabel", style = 0))
        sb.append("</row>")

        // Row 3: Headers
        sb.append("""<row r="3" ht="26" customHeight="1">""")
        sb.append(inlineStrCell("A3", "No", style = 2))
        sb.append(inlineStrCell("B3", "Kişi", style = 3))
        sb.append(inlineStrCell("C3", "Toplam", style = 2))
        sb.append(inlineStrCell("D3", "Aktif Gün", style = 2))
        sb.append(inlineStrCell("E3", "Tek (1)", style = 2))
        sb.append(inlineStrCell("F3", "Çift (2)", style = 2))
        sb.append(inlineStrCell("G3", "Son Kayıt", style = 2))
        sb.append("</row>")

        // Member rows (NO bottom Genel Toplam row)
        rows.forEachIndexed { idx, row ->
            val r = 4 + idx
            sb.append("""<row r="$r" ht="22" customHeight="1">""")
            sb.append(numCell("A$r", idx + 1, style = 4))
            sb.append(inlineStrCell("B$r", row.member.name, style = 5))
            sb.append(numCell("C$r", row.total, style = if (row.total > 0) 8 else 6))
            sb.append(numCell("D$r", row.activeDays, style = if (row.activeDays > 0) 7 else 6))
            sb.append(numCell("E$r", row.singleCountDays, style = 6))
            sb.append(numCell("F$r", row.doubleCountDays, style = 6))
            sb.append(inlineStrCell("G$r", row.lastRecordedDate?.formattedFull() ?: "—", style = 4))
            sb.append("</row>")
        }

        sb.append("</sheetData>")

        sb.append("""<mergeCells count="2">""")
        sb.append("""<mergeCell ref="A1:G1"/>""")
        sb.append("""<mergeCell ref="A2:G2"/>""")
        sb.append("""</mergeCells>""")

        sb.append("""<pageMargins left="0.4" right="0.4" top="0.4" bottom="0.4" header="0.2" footer="0.2"/>""")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun ZipOutputStream.putUtf8(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(StandardCharsets.UTF_8))
        closeEntry()
    }

    private fun sanitizeSheetName(raw: String): String {
        val forbidden = charArrayOf('\\', '/', '?', '*', '[', ']', ':')
        var result = raw
        for (ch in forbidden) {
            result = result.replace(ch, ' ')
        }
        return result.trim().take(31).ifEmpty { "Tablo" }
    }

    private fun colLetter(zeroBasedIndex: Int): String {
        var idx = zeroBasedIndex + 1
        val sb = StringBuilder()
        while (idx > 0) {
            val rem = (idx - 1) % 26
            sb.append(('A' + rem))
            idx = (idx - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(text: String): String {
        val sb = StringBuilder(text.length + 8)
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(sheetName: String): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="${escapeXml(sheetName)}" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

    private fun workbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    /**
     * Style indices (cellXfs):
     * 0: Default
     * 1: Title banner (bold white on pine #0F6B5C, left aligned, 14pt)
     * 2: Header cell (bold white on dark pine #0A4F44, centered, bordered)
     * 3: Header name cell (bold white on dark pine #0A4F44, left aligned, bordered)
     * 4: Order number cell (centered, muted, light border)
     * 5: Member name cell (bold charcoal, left aligned, light border)
     * 6: Count cell = 0 (muted centered, light border)
     * 7: Count cell > 0 (bold dark pine centered, soft mint fill #D3ECE6, light border)
     * 8: Row Total cell (bold terracotta/charcoal centered, soft amber fill #F8EAE1, bordered)
     * 9: Footer label cell (bold pine, sand fill #EFECE5, left aligned, bordered)
     * 10: Footer day total cell (bold pine, sand fill #EFECE5, centered, bordered)
     * 11: Grand Total cell (bold white on terracotta #C86D3B, centered, bordered)
     */
    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="6">
    <font><sz val="10"/><color rgb="FF1B2120"/><name val="Calibri"/></font>
    <font><b/><sz val="14"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FF1B2120"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FF094F44"/><name val="Calibri"/></font>
    <font><sz val="10"/><color rgb="FF9AA3A1"/><name val="Calibri"/></font>
  </fonts>
  <fills count="7">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0F6B5C"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0A4F44"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFD3ECE6"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF8EAE1"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFEFECE5"/></patternFill></fill>
  </fills>
  <fillsExtra/>
</styleSheet>""".replace(
        "<fills count=\"7\">",
        "<fills count=\"8\">"
    ).replace(
        "<fillsExtra/>",
        """<borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFD2D8D6"/></left>
      <right style="thin"><color rgb="FFD2D8D6"/></right>
      <top style="thin"><color rgb="FFD2D8D6"/></top>
      <bottom style="thin"><color rgb="FFD2D8D6"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="12">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1">
      <alignment horizontal="left" vertical="center" indent="1"/>
    </xf>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center" wrapText="1"/>
    </xf>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="left" vertical="center" indent="1"/>
    </xf>
    <xf numFmtId="0" fontId="5" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="0" fontId="3" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="left" vertical="center" indent="1"/>
    </xf>
    <xf numFmtId="0" fontId="5" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="0" fontId="4" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="0" fontId="3" fillId="5" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="0" fontId="4" fillId="6" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="left" vertical="center" indent="1"/>
    </xf>
    <xf numFmtId="0" fontId="4" fillId="6" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
    <xf numFmtId="0" fontId="2" fillId="7" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1">
      <alignment horizontal="center" vertical="center"/>
    </xf>
  </cellXfs>"""
    ).replace(
        "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFEFECE5\"/></patternFill></fill>",
        """<fill><patternFill patternType="solid"><fgColor rgb="FFEFECE5"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFC86D3B"/></patternFill></fill>"""
    )

    private fun sheetXml(
        monthTitle: String,
        year: Int,
        month: Int,
        daysInMonth: Int,
        members: List<TeamMemberEntity>,
        countsByKey: Map<Pair<Int, Int>, Int>
    ): String {
        val totalColIndex = 2 + daysInMonth // 0=No, 1=İsim, 2..(2+days-1)=Days, 2+days=Total
        val lastColRef = colLetter(totalColIndex)
        val firstDayColRef = colLetter(2)
        val lastDayColRef = colLetter(2 + daysInMonth - 1)
        val totalColRef = colLetter(totalColIndex)
        val firstDataRow = 4
        val lastDataRow = firstDataRow + members.size - 1
        val footerRow = lastDataRow + 1

        val sb = StringBuilder(16384)
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")

        // Freeze header rows (1..3) and No + İsim columns (A..B)
        sb.append("""<sheetViews><sheetView tabSelected="1" workbookViewId="0">""")
        sb.append("""<pane xSplit="2" ySplit="3" topLeftCell="C4" activePane="bottomRight" state="frozen"/>""")
        sb.append("""</sheetView></sheetViews>""")

        // Column widths
        sb.append("<cols>")
        sb.append("""<col min="1" max="1" width="5.5" customWidth="1"/>""")
        sb.append("""<col min="2" max="2" width="18" customWidth="1"/>""")
        sb.append("""<col min="3" max="${2 + daysInMonth}" width="5.2" customWidth="1"/>""")
        sb.append("""<col min="${totalColIndex + 1}" max="${totalColIndex + 1}" width="10" customWidth="1"/>""")
        sb.append("</cols>")

        sb.append("<sheetData>")

        // Row 1: Title banner
        sb.append("""<row r="1" ht="30" customHeight="1">""")
        sb.append(inlineStrCell("A1", "IDOB Sayılar — $monthTitle ($daysInMonth Gün)", style = 1))
        for (c in 1..totalColIndex) {
            sb.append("""<c r="${colLetter(c)}1" s="1"/>""")
        }
        sb.append("</row>")

        // Row 2: Spacer row with info subtitle
        sb.append("""<row r="2" ht="18" customHeight="1">""")
        sb.append(inlineStrCell("A2", "Günlük çalışma / çalma sayıları", style = 0))
        sb.append("</row>")

        // Row 3: Column headers
        sb.append("""<row r="3" ht="26" customHeight="1">""")
        sb.append(inlineStrCell("A3", "No", style = 2))
        sb.append(inlineStrCell("B3", "Kişi", style = 3))
        for (day in 1..daysInMonth) {
            val colRef = colLetter(1 + day)
            sb.append(inlineStrCell("${colRef}3", day.toString(), style = 2))
        }
        sb.append(inlineStrCell("${totalColRef}3", "Total", style = 2))
        sb.append("</row>")

        // Member rows
        val dayTotals = IntArray(daysInMonth + 1)
        var grandTotal = 0

        members.forEachIndexed { idx, member ->
            val r = firstDataRow + idx
            sb.append("""<row r="$r" ht="22" customHeight="1">""")
            sb.append(numCell("A$r", idx + 1, style = 4))
            sb.append(inlineStrCell("B$r", member.name, style = 5))

            var memberTotal = 0
            for (day in 1..daysInMonth) {
                val count = countsByKey[member.id to day] ?: 0
                memberTotal += count
                dayTotals[day] += count
                val colRef = colLetter(1 + day)
                val style = if (count > 0) 7 else 6
                sb.append(numCell("$colRef$r", count, style = style))
            }

            grandTotal += memberTotal
            sb.append(
                formulaCell(
                    ref = "$totalColRef$r",
                    formula = "SUM($firstDayColRef$r:$lastDayColRef$r)",
                    cachedValue = memberTotal,
                    style = 8
                )
            )
            sb.append("</row>")
        }

        // Footer row: Genel Toplam
        sb.append("""<row r="$footerRow" ht="25" customHeight="1">""")
        sb.append(inlineStrCell("A$footerRow", "", style = 9))
        sb.append(inlineStrCell("B$footerRow", "Genel Toplam", style = 9))
        for (day in 1..daysInMonth) {
            val colRef = colLetter(1 + day)
            sb.append(
                formulaCell(
                    ref = "$colRef$footerRow",
                    formula = "SUM($colRef$firstDataRow:$colRef$lastDataRow)",
                    cachedValue = dayTotals[day],
                    style = 10
                )
            )
        }
        sb.append(
            formulaCell(
                ref = "$totalColRef$footerRow",
                formula = "SUM($totalColRef$firstDataRow:$totalColRef$lastDataRow)",
                cachedValue = grandTotal,
                style = 11
            )
        )
        sb.append("</row>")

        sb.append("</sheetData>")

        // Merge title banner across all columns
        sb.append("""<mergeCells count="2">""")
        sb.append("""<mergeCell ref="A1:${lastColRef}1"/>""")
        sb.append("""<mergeCell ref="A2:${lastColRef}2"/>""")
        sb.append("""</mergeCells>""")

        sb.append("""<pageMargins left="0.3" right="0.3" top="0.4" bottom="0.4" header="0.2" footer="0.2"/>""")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private fun inlineStrCell(ref: String, value: String, style: Int): String =
        """<c r="$ref" s="$style" t="inlineStr"><is><t>${escapeXml(value)}</t></is></c>"""

    private fun numCell(ref: String, value: Int, style: Int): String =
        """<c r="$ref" s="$style" t="n"><v>$value</v></c>"""

    private fun formulaCell(ref: String, formula: String, cachedValue: Int, style: Int): String =
        """<c r="$ref" s="$style"><f>$formula</f><v>$cachedValue</v></c>"""
}
