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

enum class SummarySortMode(val label: String) {
    ORDER("Sıra"),
    NAME_ASC("İsim A–Z"),
    NAME_DESC("İsim Z–A"),
    TOTAL_DESC("Total ↓"),
    TOTAL_ASC("Total ↑")
}

data class EditingCell(
    val member: TeamMemberEntity,
    val day: Int,
    val currentCount: Int
)

data class MemberSummaryRow(
    val member: TeamMemberEntity,
    val total: Int,
    val activeDays: Int,
    val maxSingleDay: Int,
    val rankByTotal: Int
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
    val sortMode: SummarySortMode = SummarySortMode.TOTAL_DESC,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val cellTapMode: CellTapMode = CellTapMode.QUICK_INCREMENT,
    val editingCell: EditingCell? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isLoading: Boolean = true,
) {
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

    val summaryRows: List<MemberSummaryRow>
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
                var activeDays = 0
                var maxDay = 0
                var total = 0
                for (day in 1..daysInMonth) {
                    val c = countsByKey[member.id to day] ?: 0
                    if (c > 0) {
                        activeDays++
                        if (c > maxDay) maxDay = c
                        total += c
                    }
                }
                MemberSummaryRow(
                    member = member,
                    total = total,
                    activeDays = activeDays,
                    maxSingleDay = maxDay,
                    rankByTotal = rankMap[member.id] ?: 1
                )
            }

            val collator = DateUtils.turkishCollator()
            return when (sortMode) {
                SummarySortMode.ORDER -> rows.sortedBy { it.member.displayOrder }
                SummarySortMode.NAME_ASC -> rows.sortedWith { a, b ->
                    collator.compare(a.member.name, b.member.name)
                }
                SummarySortMode.NAME_DESC -> rows.sortedWith { a, b ->
                    collator.compare(b.member.name, a.member.name)
                }
                SummarySortMode.TOTAL_DESC -> rows.sortedWith(
                    compareByDescending<MemberSummaryRow> { it.total }
                        .thenComparator { a, b -> collator.compare(a.member.name, b.member.name) }
                )
                SummarySortMode.TOTAL_ASC -> rows.sortedWith(
                    compareBy<MemberSummaryRow> { it.total }
                        .thenComparator { a, b -> collator.compare(a.member.name, b.member.name) }
                )
            }
        }
}
