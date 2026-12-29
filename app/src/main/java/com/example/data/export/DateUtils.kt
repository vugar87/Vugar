package com.example.data.export

import java.text.Collator
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale

object DateUtils {
    val turkishLocale: Locale = Locale("tr", "TR")

    val turkishMonths: List<String> = listOf(
        "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
        "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
    )

    val turkishMonthsShort: List<String> = listOf(
        "Oca", "Şub", "Mar", "Nis", "May", "Haz",
        "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara"
    )

    private val fileSlugMonths: List<String> = listOf(
        "ocak", "subat", "mart", "nisan", "mayis", "haziran",
        "temmuz", "agustos", "eylul", "ekim", "kasim", "aralik"
    )

    private val shortDaysOfWeek: Map<Int, String> = mapOf(
        Calendar.MONDAY to "Pt",
        Calendar.TUESDAY to "Sa",
        Calendar.WEDNESDAY to "Ça",
        Calendar.THURSDAY to "Pe",
        Calendar.FRIDAY to "Cu",
        Calendar.SATURDAY to "Ct",
        Calendar.SUNDAY to "Pa",
    )

    fun currentYearMonthDay(): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance()
        return Triple(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun daysInMonth(year: Int, month: Int): Int {
        val cal = GregorianCalendar(year, (month - 1).coerceIn(0, 11), 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun shortDayLabel(year: Int, month: Int, day: Int): String {
        val cal = GregorianCalendar(year, (month - 1).coerceIn(0, 11), day)
        return shortDaysOfWeek[cal.get(Calendar.DAY_OF_WEEK)] ?: ""
    }

    fun isWeekend(year: Int, month: Int, day: Int): Boolean {
        val cal = GregorianCalendar(year, (month - 1).coerceIn(0, 11), day)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        return dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
    }

    fun monthName(month: Int): String = turkishMonths.getOrElse(month - 1) { "Ocak" }

    fun monthShortName(month: Int): String = turkishMonthsShort.getOrElse(month - 1) { "Oca" }

    fun monthYearTitle(year: Int, month: Int): String = "${monthName(month)} $year"

    fun dayMonthYearTitle(year: Int, month: Int, day: Int): String =
        "$day ${monthName(month)} $year"

    fun dayMonthShort(month: Int, day: Int): String =
        "$day ${monthShortName(month)}"

    fun monthYearShort(year: Int, month: Int): String =
        "${monthShortName(month)} ${year % 100}"

    fun excelFileName(year: Int, month: Int): String {
        val slug = fileSlugMonths.getOrElse(month - 1) { "ay" }
        return "kadro_sayim_${year}_${month.toString().padStart(2, '0')}_${slug}.xlsx"
    }

    fun pdfFileName(year: Int, month: Int): String {
        val slug = fileSlugMonths.getOrElse(month - 1) { "ay" }
        return "kadro_sayim_${year}_${month.toString().padStart(2, '0')}_${slug}.pdf"
    }

    fun summaryExcelFileName(year: Int, month: Int, day: Int): String =
        "kadro_ozet_toplam_${year}_${month.toString().padStart(2, '0')}_${day.toString().padStart(2, '0')}.xlsx"

    fun summaryPdfFileName(year: Int, month: Int, day: Int): String =
        "kadro_ozet_toplam_${year}_${month.toString().padStart(2, '0')}_${day.toString().padStart(2, '0')}.pdf"

    fun backupFileName(): String {
        val (y, m, d) = currentYearMonthDay()
        return "kadro_sayim_yedek_${y}_${m.toString().padStart(2, '0')}_${d.toString().padStart(2, '0')}.json"
    }

    fun turkishCollator(): Collator = Collator.getInstance(turkishLocale).apply {
        strength = Collator.PRIMARY
    }
}
