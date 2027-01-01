package com.example.ui.state

import com.example.data.export.DateUtils
import com.example.data.local.CellTapMode
import com.example.data.local.TeamMemberEntity
import com.example.data.local.ThemeMode

enum class AppTab(val label: String) {
    MATRIX("Tablo"),
    PASTE("Yapıştır"),
    SUMMARY("Özet"),
    SETTINGS("Ayarlar")
}

enum class SummaryScope(val label: String) {
    ALL_TIME("Genel"),
    SELECTED_MONTH("Seçili Ay")
}

enum class SummarySortMode(val label: String) {
    ORDER("Kadro Sırası"),
    TOTAL_DESC("Toplam ↓"),
    TOTAL_ASC("Toplam ↑"),
    NAME_ASC("İsim A–Z"),
    NAME_DESC("İsim Z–A")
}

data class EditingCell(
    val member: TeamMemberEntity,
    val day: Int,
    val currentCount: Int
)

data class CellCoord(
    val year: Int,
    val month: Int,
    val day: Int,
    val memberId: Int
)

data class RecordedDate(
    val year: Int,
    val month: Int,
    val day: Int
) : Comparable<RecordedDate> {
    override fun compareTo(other: RecordedDate): Int =
        compareValuesBy(this, other, { it.year }, { it.month }, { it.day })

    fun formattedFull(): String = DateUtils.dayMonthYearTitle(year, month, day)

    fun formattedShort(): String = DateUtils.dayMonthShort(month, day)
}

data class MonthTotalPoint(
    val year: Int,
    val month: Int,
    val total: Int
)

data class MemberMonthStat(
    val year: Int,
    val month: Int,
    val total: Int,
    val activeDays: Int,
    val singleDays: Int,
    val doubleDays: Int
)

data class MemberSummaryRow(
    val member: TeamMemberEntity,
    val total: Int,
    val activeDays: Int,
    val maxSingleDay: Int,
    val rankByTotal: Int,
    val singleCountDays: Int = 0,
    val doubleCountDays: Int = 0,
    val lastRecordedDate: RecordedDate? = null,
    val selectedMonthTotal: Int = 0
)

data class KadroUiState(
    val selectedYear: Int,
    val selectedMonth: Int, // 1..12
    val daysInMonth: Int,
    val members: List<TeamMemberEntity> = emptyList(),
    val countsByKey: Map<Pair<Int, Int>, Int> = emptyMap(), // (memberId, day) -> count
    val memberTotals: Map<Int, Int> = emptyMap(),
    val dayTotals: Map<Int, Int> = emptyMap(),
    val grandTotal: Int = 0,
    val totalNonZeroRecordsAllTime: Int = 0,
    // All-time cumulative stats up to the last recorded day
    val allTimeMemberTotals: Map<Int, Int> = emptyMap(),
    val allTimeMemberActiveDays: Map<Int, Int> = emptyMap(),
    val allTimeMemberMaxSingleDay: Map<Int, Int> = emptyMap(),
    val allTimeMemberSingleDays: Map<Int, Int> = emptyMap(),
    val allTimeMemberDoubleDays: Map<Int, Int> = emptyMap(),
    val allTimeMemberLastDates: Map<Int, RecordedDate> = emptyMap(),
    val allTimeMemberMonthlyStats: Map<Int, List<MemberMonthStat>> = emptyMap(),
    val allTimeGrandTotal: Int = 0,
    val allTimeActiveDayCount: Int = 0,
    val allTimeFirstDate: RecordedDate? = null,
    val allTimeLastDate: RecordedDate? = null,
    val allTimeMonthTotals: List<MonthTotalPoint> = emptyList(),
    val lastRecordedMonthDayTotals: Map<Int, Int> = emptyMap(),
    val lastRecordedMonthDaysInMonth: Int = 30,
    val lastRecordedMonthLastDay: Int = 0,
    val lastRecordedMonthTitle: String = "",
    val lastRecordedMonthTodayDay: Int? = null,
    val sortMode: SummarySortMode = SummarySortMode.ORDER,
    val summaryScope: SummaryScope = SummaryScope.ALL_TIME,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val cellTapMode: CellTapMode = CellTapMode.QUICK_INCREMENT,
    val editingCell: EditingCell? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val pendingEdits: Map<CellCoord, Int> = emptyMap(),
    val isLoading: Boolean = true,
) {
    val unsavedChangeCount: Int
        get() = pendingEdits.size

    val hasUnsavedChanges: Boolean
        get() = pendingEdits.isNotEmpty()

    fun isCellUnsaved(memberId: Int, day: Int): Boolean =
        pendingEdits.containsKey(CellCoord(selectedYear, selectedMonth, day, memberId))

    fun displayedCount(memberId: Int, day: Int): Int {
        val coord = CellCoord(selectedYear, selectedMonth, day, memberId)
        return pendingEdits[coord] ?: (countsByKey[memberId to day] ?: 0)
    }

    val matrixMemberTotals: Map<Int, Int>
        get() {
            if (pendingEdits.isEmpty()) return memberTotals
            val totals = HashMap<Int, Int>(members.size)
            for (member in members) {
                var sum = 0
                for (day in 1..daysInMonth) {
                    sum += displayedCount(member.id, day).coerceIn(0, 2)
                }
                totals[member.id] = sum
            }
            return totals
        }

    val isCurrentMonth: Boolean
        get() {
            val (y, m, _) = DateUtils.currentYearMonthDay()
            return y == selectedYear && m == selectedMonth
        }

    val todayDayOfMonth: Int?
        get() {
            val (y, m, d) = DateUtils.currentYearMonthDay()
            return if (y == selectedYear && m == selectedMonth && d in 1..daysInMonth) d else null
        }

    val monthTitle: String
        get() = DateUtils.monthYearTitle(selectedYear, selectedMonth)

    val activeDayCount: Int
        get() = dayTotals.count { it.value > 0 }

    val averagePerMember: Float
        get() = if (members.isEmpty()) 0f else grandTotal.toFloat() / members.size.toFloat()

    val allTimeAveragePerMember: Float
        get() = if (members.isEmpty()) 0f else allTimeGrandTotal.toFloat() / members.size.toFloat()

    val allTimeRangeLabel: String
        get() {
            val first = allTimeFirstDate ?: return "Henüz kayıt yok"
            val last = allTimeLastDate ?: return first.formattedFull()
            return if (first == last) {
                first.formattedFull()
            } else {
                "${first.formattedShort()} – ${last.formattedFull()}"
            }
        }

    val summaryRows: List<MemberSummaryRow>
        get() {
            val sortedTotalsDesc = members
                .map { member -> member.id to (allTimeMemberTotals[member.id] ?: 0) }
                .sortedByDescending { it.second }

            val rankMap = mutableMapOf<Int, Int>()
            var currentRank = 1
            sortedTotalsDesc.forEachIndexed { index, (memberId, total) ->
                if (index > 0 && total < sortedTotalsDesc[index - 1].second) {
                    currentRank = index + 1
                }
                rankMap[memberId] = currentRank
            }

            val rows = members.map { member ->
                MemberSummaryRow(
                    member = member,
                    total = allTimeMemberTotals[member.id] ?: 0,
                    activeDays = allTimeMemberActiveDays[member.id] ?: 0,
                    maxSingleDay = allTimeMemberMaxSingleDay[member.id] ?: 0,
                    rankByTotal = rankMap[member.id] ?: 1,
                    singleCountDays = allTimeMemberSingleDays[member.id] ?: 0,
                    doubleCountDays = allTimeMemberDoubleDays[member.id] ?: 0,
                    lastRecordedDate = allTimeMemberLastDates[member.id],
                    selectedMonthTotal = memberTotals[member.id] ?: 0
                )
            }

            return sortSummaryRows(rows, sortMode)
        }

    val selectedMonthSummaryRows: List<MemberSummaryRow>
        get() {
            val sortedTotalsDesc = members
                .map { member -> member.id to (memberTotals[member.id] ?: 0) }
                .sortedByDescending { it.second }

            val rankMap = mutableMapOf<Int, Int>()
            var currentRank = 1
            sortedTotalsDesc.forEachIndexed { index, (memberId, total) ->
                if (index > 0 && total < sortedTotalsDesc[index - 1].second) {
                    currentRank = index + 1
                }
                rankMap[memberId] = currentRank
            }

            val rows = members.map { member ->
                var total = 0
                var activeDays = 0
                var maxDay = 0
                var singleDays = 0
                var doubleDays = 0
                var lastDay = 0
                for (day in 1..daysInMonth) {
                    val c = countsByKey[member.id to day] ?: 0
                    if (c > 0) {
                        total += c
                        activeDays++
                        if (c > maxDay) maxDay = c
                        if (c == 1) singleDays++ else doubleDays++
                        lastDay = day
                    }
                }
                MemberSummaryRow(
                    member = member,
                    total = total,
                    activeDays = activeDays,
                    maxSingleDay = maxDay,
                    rankByTotal = rankMap[member.id] ?: 1,
                    singleCountDays = singleDays,
                    doubleCountDays = doubleDays,
                    lastRecordedDate = if (lastDay > 0) RecordedDate(selectedYear, selectedMonth, lastDay) else null,
                    selectedMonthTotal = total
                )
            }
            return sortSummaryRows(rows, sortMode)
        }

    private fun sortSummaryRows(
        rows: List<MemberSummaryRow>,
        mode: SummarySortMode
    ): List<MemberSummaryRow> {
        val collator = DateUtils.turkishCollator()
        return when (mode) {
            SummarySortMode.ORDER -> rows.sortedBy { it.member.displayOrder }
            SummarySortMode.NAME_ASC -> rows.sortedWith { a, b ->
                collator.compare(a.member.name, b.member.name)
            }
            SummarySortMode.NAME_DESC -> rows.sortedWith { a, b ->
                collator.compare(b.member.name, a.member.name)
            }
            SummarySortMode.TOTAL_DESC -> rows.sortedWith(
                compareByDescending<MemberSummaryRow> { it.total }
                    .thenBy { it.member.displayOrder }
            )
            SummarySortMode.TOTAL_ASC -> rows.sortedWith(
                compareBy<MemberSummaryRow> { it.total }
                    .thenBy { it.member.displayOrder }
            )
        }
    }
}
