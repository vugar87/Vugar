package com.example.ui.state

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.export.BackupParseResult
import com.example.data.export.DateUtils
import com.example.data.export.JsonBackupManager
import com.example.data.export.PdfExporter
import com.example.data.export.XlsxExporter
import com.example.data.local.CellTapMode
import com.example.data.local.KadroDatabase
import com.example.data.local.TeamMemberEntity
import com.example.data.local.ThemeMode
import com.example.data.local.ThemePreferences
import com.example.data.local.WorkEntryEntity
import com.example.data.repository.KadroRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

sealed interface UiEvent {
    data class Snackbar(val message: String) : UiEvent
    data class ShareFile(val file: File, val mimeType: String, val chooserTitle: String) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class KadroViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: KadroRepository = KadroRepository(
        dao = KadroDatabase.getInstance(application).kadroDao(),
        preferences = ThemePreferences(application)
    )

    private val initialToday = DateUtils.currentYearMonthDay()
    private val selectedYearMonth = MutableStateFlow(initialToday.first to initialToday.second)
    private val summaryScopeFlow = MutableStateFlow(SummaryScope.ALL_TIME)
    private val editingCellFlow = MutableStateFlow<EditingCell?>(null)

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private data class CellChange(
        val memberId: Int,
        val year: Int,
        val month: Int,
        val day: Int,
        val oldCount: Int,
        val newCount: Int
    )

    private data class HistoryAction(
        val label: String?, // null = quiet single-cell action, non-null = show snackbar
        val changes: List<CellChange>,
        val navigateToYearMonth: Pair<Int, Int>? = null
    )

    private val pendingEditsFlow = MutableStateFlow<Map<CellCoord, Int>>(emptyMap())

    private val historyLock = Any()
    private val undoStack = ArrayDeque<HistoryAction>()
    private val redoStack = ArrayDeque<HistoryAction>()
    private val draftUndoStack = ArrayDeque<CellChange>()
    private val draftRedoStack = ArrayDeque<CellChange>()
    private val canUndoFlow = MutableStateFlow(false)
    private val canRedoFlow = MutableStateFlow(false)
    private val maxHistorySize = 50

    private val monthEntriesFlow = selectedYearMonth.flatMapLatest { (year, month) ->
        repository.observeEntriesForMonth(year, month)
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureSeeded()
        }
    }

    val uiState: StateFlow<KadroUiState> = combine(
        combine(selectedYearMonth, repository.members, monthEntriesFlow) { ym, members, entries ->
            Triple(ym, members, entries)
        },
        combine(
            repository.summarySortModeName,
            repository.themeMode,
            repository.cellTapMode,
            editingCellFlow,
            repository.totalNonZeroRecords
        ) { sortName, theme, tapMode, editing, allTimeCount ->
            val sort = SummarySortMode.entries.firstOrNull { it.name == sortName } ?: SummarySortMode.ORDER
            MetaBundle(sort, theme, tapMode, editing, allTimeCount)
        },
        combine(canUndoFlow, canRedoFlow, summaryScopeFlow, pendingEditsFlow) { canUndo, canRedo, scope, pending ->
            HistoryScopePendingBundle(canUndo, canRedo, scope, pending)
        },
        repository.allNonZeroEntries
    ) { (ym, members, entries), meta, historyAndScope, allEntries ->
        val year = ym.first
        val month = ym.second
        val daysInMonth = DateUtils.daysInMonth(year, month)

        val countsByKey = HashMap<Pair<Int, Int>, Int>(entries.size)
        val memberTotals = HashMap<Int, Int>(members.size)
        val dayTotals = HashMap<Int, Int>(daysInMonth)
        var grandTotal = 0

        for (entry in entries) {
            if (entry.count > 0 && entry.day in 1..daysInMonth) {
                countsByKey[entry.memberId to entry.day] = entry.count
                memberTotals[entry.memberId] = (memberTotals[entry.memberId] ?: 0) + entry.count
                dayTotals[entry.day] = (dayTotals[entry.day] ?: 0) + entry.count
                grandTotal += entry.count
            }
        }

        // All-time cumulative aggregates up to the last recorded day
        val allTimeMemberTotals = HashMap<Int, Int>(members.size)
        val allTimeMemberActiveDays = HashMap<Int, Int>(members.size)
        val allTimeMemberMaxSingleDay = HashMap<Int, Int>(members.size)
        val allTimeMemberSingleDays = HashMap<Int, Int>(members.size)
        val allTimeMemberDoubleDays = HashMap<Int, Int>(members.size)
        val allTimeMemberLastDates = HashMap<Int, RecordedDate>(members.size)
        // memberId -> (year, month) -> [total, activeDays, singleDays, doubleDays]
        val memberMonthAccum = HashMap<Int, MutableMap<Pair<Int, Int>, IntArray>>(members.size)
        val activeDates = HashSet<RecordedDate>()
        val monthTotalsMap = linkedMapOf<Pair<Int, Int>, Int>()
        var allTimeGrandTotal = 0
        var firstDate: RecordedDate? = null
        var lastDate: RecordedDate? = null

        for (entry in allEntries) {
            val c = entry.count.coerceIn(0, 2)
            if (c <= 0) continue
            val recDate = RecordedDate(entry.year, entry.month, entry.day)
            if (firstDate == null || recDate < firstDate) firstDate = recDate
            if (lastDate == null || recDate > lastDate) lastDate = recDate

            activeDates.add(recDate)
            allTimeGrandTotal += c
            allTimeMemberTotals[entry.memberId] = (allTimeMemberTotals[entry.memberId] ?: 0) + c
            allTimeMemberActiveDays[entry.memberId] = (allTimeMemberActiveDays[entry.memberId] ?: 0) + 1
            if (c > (allTimeMemberMaxSingleDay[entry.memberId] ?: 0)) {
                allTimeMemberMaxSingleDay[entry.memberId] = c
            }
            if (c == 1) {
                allTimeMemberSingleDays[entry.memberId] = (allTimeMemberSingleDays[entry.memberId] ?: 0) + 1
            } else {
                allTimeMemberDoubleDays[entry.memberId] = (allTimeMemberDoubleDays[entry.memberId] ?: 0) + 1
            }
            val prevLast = allTimeMemberLastDates[entry.memberId]
            if (prevLast == null || recDate > prevLast) {
                allTimeMemberLastDates[entry.memberId] = recDate
            }
            val monthKey = entry.year to entry.month
            monthTotalsMap[monthKey] = (monthTotalsMap[monthKey] ?: 0) + c

            val perMemberMap = memberMonthAccum.getOrPut(entry.memberId) { HashMap() }
            val stats = perMemberMap.getOrPut(monthKey) { IntArray(4) }
            stats[0] += c
            stats[1] += 1
            if (c == 1) stats[2] += 1 else stats[3] += 1
        }

        val allTimeMemberMonthlyStats = memberMonthAccum.mapValues { (_, byMonth) ->
            byMonth.entries
                .sortedWith(compareByDescending<Map.Entry<Pair<Int, Int>, IntArray>> { it.key.first }.thenByDescending { it.key.second })
                .map { (ymKey, arr) ->
                    MemberMonthStat(
                        year = ymKey.first,
                        month = ymKey.second,
                        total = arr[0],
                        activeDays = arr[1],
                        singleDays = arr[2],
                        doubleDays = arr[3]
                    )
                }
        }

        val allTimeMonthTotals = monthTotalsMap.entries
            .sortedWith(compareBy({ it.key.first }, { it.key.second }))
            .map { (k, total) -> MonthTotalPoint(k.first, k.second, total) }

        val chartYear = lastDate?.year ?: year
        val chartMonth = lastDate?.month ?: month
        val lastRecordedMonthDaysInMonth = DateUtils.daysInMonth(chartYear, chartMonth)
        val lastRecordedMonthDayTotals = HashMap<Int, Int>()
        var lastRecordedMonthLastDay = 0
        if (lastDate != null) {
            for (entry in allEntries) {
                if (entry.year == chartYear && entry.month == chartMonth && entry.day in 1..lastRecordedMonthDaysInMonth) {
                    val c = entry.count.coerceIn(0, 2)
                    if (c > 0) {
                        lastRecordedMonthDayTotals[entry.day] = (lastRecordedMonthDayTotals[entry.day] ?: 0) + c
                        if (entry.day > lastRecordedMonthLastDay) lastRecordedMonthLastDay = entry.day
                    }
                }
            }
        }
        val (todayY, todayM, todayD) = DateUtils.currentYearMonthDay()
        val lastRecordedMonthTodayDay = if (todayY == chartYear && todayM == chartMonth && todayD in 1..lastRecordedMonthDaysInMonth) {
            todayD
        } else {
            null
        }

        KadroUiState(
            selectedYear = year,
            selectedMonth = month,
            daysInMonth = daysInMonth,
            members = members,
            countsByKey = countsByKey,
            memberTotals = memberTotals,
            dayTotals = dayTotals,
            grandTotal = grandTotal,
            totalNonZeroRecordsAllTime = meta.allTimeCount,
            allTimeMemberTotals = allTimeMemberTotals,
            allTimeMemberActiveDays = allTimeMemberActiveDays,
            allTimeMemberMaxSingleDay = allTimeMemberMaxSingleDay,
            allTimeMemberSingleDays = allTimeMemberSingleDays,
            allTimeMemberDoubleDays = allTimeMemberDoubleDays,
            allTimeMemberLastDates = allTimeMemberLastDates,
            allTimeMemberMonthlyStats = allTimeMemberMonthlyStats,
            allTimeGrandTotal = allTimeGrandTotal,
            allTimeActiveDayCount = activeDates.size,
            allTimeFirstDate = firstDate,
            allTimeLastDate = lastDate,
            allTimeMonthTotals = allTimeMonthTotals,
            lastRecordedMonthDayTotals = lastRecordedMonthDayTotals,
            lastRecordedMonthDaysInMonth = lastRecordedMonthDaysInMonth,
            lastRecordedMonthLastDay = lastRecordedMonthLastDay,
            lastRecordedMonthTitle = DateUtils.monthYearTitle(chartYear, chartMonth),
            lastRecordedMonthTodayDay = lastRecordedMonthTodayDay,
            sortMode = meta.sortMode,
            summaryScope = historyAndScope.summaryScope,
            themeMode = meta.themeMode,
            cellTapMode = meta.tapMode,
            editingCell = meta.editingCell,
            canUndo = historyAndScope.canUndo,
            canRedo = historyAndScope.canRedo,
            pendingEdits = historyAndScope.pendingEdits,
            isLoading = members.isEmpty()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = KadroUiState(
            selectedYear = initialToday.first,
            selectedMonth = initialToday.second,
            daysInMonth = DateUtils.daysInMonth(initialToday.first, initialToday.second)
        )
    )

    private data class MetaBundle(
        val sortMode: SummarySortMode,
        val themeMode: ThemeMode,
        val tapMode: CellTapMode,
        val editingCell: EditingCell?,
        val allTimeCount: Int
    )

    private data class HistoryScopePendingBundle(
        val canUndo: Boolean,
        val canRedo: Boolean,
        val summaryScope: SummaryScope,
        val pendingEdits: Map<CellCoord, Int>
    )

    private fun refreshHistoryFlags() {
        canUndoFlow.value = draftUndoStack.isNotEmpty() || undoStack.isNotEmpty()
        canRedoFlow.value = draftRedoStack.isNotEmpty() || redoStack.isNotEmpty()
    }

    private fun clearDrafts() {
        synchronized(historyLock) {
            draftUndoStack.clear()
            draftRedoStack.clear()
            pendingEditsFlow.value = emptyMap()
            refreshHistoryFlags()
        }
    }

    private fun clearDraftsForMonths(months: Set<Pair<Int, Int>>) {
        if (months.isEmpty()) return
        synchronized(historyLock) {
            val filteredEdits = pendingEditsFlow.value.filterKeys { (it.year to it.month) !in months }
            pendingEditsFlow.value = filteredEdits
            val remainingUndo = draftUndoStack.filter { (it.year to it.month) !in months }
            draftUndoStack.clear()
            draftUndoStack.addAll(remainingUndo)
            val remainingRedo = draftRedoStack.filter { (it.year to it.month) !in months }
            draftRedoStack.clear()
            draftRedoStack.addAll(remainingRedo)
            refreshHistoryFlags()
        }
    }

    private fun pushHistory(action: HistoryAction) {
        if (action.changes.isEmpty()) return
        synchronized(historyLock) {
            undoStack.addLast(action)
            if (undoStack.size > maxHistorySize) {
                undoStack.removeFirst()
            }
            redoStack.clear()
            refreshHistoryFlags()
        }
    }

    private fun stageCellEdit(memberId: Int, year: Int, month: Int, day: Int, newCount: Int) {
        val state = uiState.value
        val clamped = newCount.coerceIn(0, 2)
        val coord = CellCoord(year, month, day, memberId)
        val savedCount = if (year == state.selectedYear && month == state.selectedMonth) {
            (state.countsByKey[memberId to day] ?: 0).coerceIn(0, 2)
        } else {
            0
        }
        val currentDisplayed = (pendingEditsFlow.value[coord] ?: savedCount).coerceIn(0, 2)
        if (clamped == currentDisplayed) return

        synchronized(historyLock) {
            draftUndoStack.addLast(CellChange(memberId, year, month, day, currentDisplayed, clamped))
            if (draftUndoStack.size > maxHistorySize) {
                draftUndoStack.removeFirst()
            }
            draftRedoStack.clear()
            val updated = pendingEditsFlow.value.toMutableMap()
            if (clamped == savedCount && year == state.selectedYear && month == state.selectedMonth) {
                updated.remove(coord)
            } else {
                updated[coord] = clamped
            }
            pendingEditsFlow.value = updated
            refreshHistoryFlags()
        }
    }

    private fun applyDraftValue(memberId: Int, year: Int, month: Int, day: Int, targetCount: Int) {
        val state = uiState.value
        val clamped = targetCount.coerceIn(0, 2)
        val coord = CellCoord(year, month, day, memberId)
        val updated = pendingEditsFlow.value.toMutableMap()
        if (year == state.selectedYear && month == state.selectedMonth) {
            val savedCount = (state.countsByKey[memberId to day] ?: 0).coerceIn(0, 2)
            if (clamped == savedCount) updated.remove(coord) else updated[coord] = clamped
        } else {
            updated[coord] = clamped
        }
        pendingEditsFlow.value = updated
    }

    fun savePendingEdits(onComplete: (() -> Unit)? = null) {
        val snapshot = synchronized(historyLock) {
            val current = pendingEditsFlow.value
            if (current.isEmpty()) {
                onComplete?.invoke()
                return
            }
            current.toMap()
        }
        viewModelScope.launch(Dispatchers.IO) {
            val touchedMonths = snapshot.keys.map { it.year to it.month }.distinct()
            val savedMap = mutableMapOf<CellCoord, Int>()
            for ((y, m) in touchedMonths) {
                repository.getEntriesForMonthOnce(y, m).forEach { entry ->
                    savedMap[CellCoord(y, m, entry.day, entry.memberId)] = entry.count.coerceIn(0, 2)
                }
            }

            val diffChanges = mutableListOf<CellChange>()
            val entriesToWrite = mutableListOf<WorkEntryEntity>()
            for ((coord, newCount) in snapshot) {
                val oldCount = savedMap[coord] ?: 0
                val clamped = newCount.coerceIn(0, 2)
                if (oldCount != clamped) {
                    diffChanges.add(CellChange(coord.memberId, coord.year, coord.month, coord.day, oldCount, clamped))
                    entriesToWrite.add(WorkEntryEntity(coord.memberId, coord.year, coord.month, coord.day, clamped))
                }
            }

            if (entriesToWrite.isNotEmpty()) {
                repository.applyCellValueBatch(entriesToWrite)
                pushHistory(
                    HistoryAction(
                        label = "Tablo kaydı (${diffChanges.size} hücre)",
                        changes = diffChanges
                    )
                )
            }
            clearDrafts()
            val msg = if (entriesToWrite.isNotEmpty()) {
                "${entriesToWrite.size} değişiklik kaydedildi."
            } else {
                "Kaydedilecek yeni değişiklik yok."
            }
            _events.tryEmit(UiEvent.Snackbar(msg))
            if (onComplete != null) {
                withContext(Dispatchers.Main) {
                    onComplete()
                }
            }
        }
    }

    fun discardPendingEdits() {
        if (pendingEditsFlow.value.isEmpty()) return
        clearDrafts()
        _events.tryEmit(UiEvent.Snackbar("Kaydedilmemiş değişiklikler iptal edildi."))
    }

    fun undo() {
        val draftChange = synchronized(historyLock) {
            if (draftUndoStack.isNotEmpty()) {
                val popped = draftUndoStack.removeLast()
                draftRedoStack.addLast(popped)
                applyDraftValue(popped.memberId, popped.year, popped.month, popped.day, popped.oldCount)
                refreshHistoryFlags()
                popped
            } else {
                null
            }
        }
        if (draftChange != null) {
            return
        }

        val action = synchronized(historyLock) {
            if (undoStack.isEmpty()) return
            val popped = undoStack.removeLast()
            redoStack.addLast(popped)
            refreshHistoryFlags()
            popped
        }
        viewModelScope.launch(Dispatchers.IO) {
            val entries = action.changes.map {
                WorkEntryEntity(it.memberId, it.year, it.month, it.day, it.oldCount)
            }
            repository.applyCellValueBatch(entries)
            action.navigateToYearMonth?.let { (y, m) ->
                selectedYearMonth.value = y to m
            }
            if (action.label != null) {
                _events.tryEmit(UiEvent.Snackbar("Geri alındı: ${action.label}"))
            }
        }
    }

    fun redo() {
        val draftChange = synchronized(historyLock) {
            if (draftRedoStack.isNotEmpty()) {
                val popped = draftRedoStack.removeLast()
                draftUndoStack.addLast(popped)
                applyDraftValue(popped.memberId, popped.year, popped.month, popped.day, popped.newCount)
                refreshHistoryFlags()
                popped
            } else {
                null
            }
        }
        if (draftChange != null) {
            return
        }

        val action = synchronized(historyLock) {
            if (redoStack.isEmpty()) return
            val popped = redoStack.removeLast()
            undoStack.addLast(popped)
            refreshHistoryFlags()
            popped
        }
        viewModelScope.launch(Dispatchers.IO) {
            val entries = action.changes.map {
                WorkEntryEntity(it.memberId, it.year, it.month, it.day, it.newCount)
            }
            repository.applyCellValueBatch(entries)
            action.navigateToYearMonth?.let { (y, m) ->
                selectedYearMonth.value = y to m
            }
            if (action.label != null) {
                _events.tryEmit(UiEvent.Snackbar("İleri alındı: ${action.label}"))
            }
        }
    }

    fun selectMonthYear(year: Int, month: Int) {
        val clampedYear = year.coerceIn(2000, 2100)
        val clampedMonth = month.coerceIn(1, 12)
        selectedYearMonth.value = clampedYear to clampedMonth
        editingCellFlow.value = null
    }

    fun stepMonth(delta: Int) {
        val (year, month) = selectedYearMonth.value
        val totalMonths = year * 12 + (month - 1) + delta
        val nextYear = (totalMonths / 12).coerceIn(2000, 2100)
        val nextMonth = (totalMonths % 12) + 1
        selectedYearMonth.value = nextYear to nextMonth
        editingCellFlow.value = null
    }

    fun jumpToCurrentMonth() {
        val (y, m, _) = DateUtils.currentYearMonthDay()
        selectedYearMonth.value = y to m
    }

    fun onCellTap(member: TeamMemberEntity, day: Int) {
        val state = uiState.value
        val current = state.displayedCount(member.id, day).coerceIn(0, 2)
        when (state.cellTapMode) {
            CellTapMode.QUICK_INCREMENT -> {
                val next = when (current) {
                    0 -> 1
                    1 -> 2
                    else -> 0
                }
                stageCellEdit(member.id, state.selectedYear, state.selectedMonth, day, next)
            }
            CellTapMode.OPEN_EDITOR -> {
                editingCellFlow.value = EditingCell(member = member, day = day, currentCount = current)
            }
        }
    }

    fun onCellLongPress(member: TeamMemberEntity, day: Int) {
        val state = uiState.value
        val current = state.displayedCount(member.id, day).coerceIn(0, 2)
        editingCellFlow.value = EditingCell(member = member, day = day, currentCount = current)
    }

    fun dismissCellEditor() {
        editingCellFlow.value = null
    }

    fun setCellCount(memberId: Int, day: Int, count: Int) {
        val state = uiState.value
        stageCellEdit(memberId, state.selectedYear, state.selectedMonth, day, count)
    }

    fun setSortMode(mode: SummarySortMode) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setSummarySortModeName(mode.name)
        }
    }

    fun setSummaryScope(scope: SummaryScope) {
        summaryScopeFlow.value = scope
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setThemeMode(mode)
        }
    }

    fun setCellTapMode(mode: CellTapMode) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setCellTapMode(mode)
        }
    }

    fun updateMemberName(member: TeamMemberEntity, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateMemberName(member, newName)
            _events.tryEmit(UiEvent.Snackbar("\"${newName.trim()}\" olarak güncellendi."))
        }
    }

    fun updateRosterNames(updatedMembers: List<TeamMemberEntity>) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateAllMembers(updatedMembers)
            _events.tryEmit(UiEvent.Snackbar("Kadro isimleri kaydedildi."))
        }
    }

    fun reorderRoster(reorderedMembers: List<TeamMemberEntity>) {
        val normalized = reorderedMembers.mapIndexed { index, member ->
            member.copy(displayOrder = index + 1)
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateAllMembers(normalized)
            _events.tryEmit(UiEvent.Snackbar("Kadro sıralaması güncellendi."))
        }
    }

    fun resetRosterToDefaults() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.resetRosterToDefaults()
            _events.tryEmit(UiEvent.Snackbar("Varsayılan 12 kişilik kadro geri yüklendi."))
        }
    }

    fun clearSelectedMonth() {
        val (year, month) = selectedYearMonth.value
        val title = DateUtils.monthYearTitle(year, month)
        viewModelScope.launch(Dispatchers.IO) {
            val existing = repository.getEntriesForMonthOnce(year, month)
            val changes = existing
                .filter { it.count > 0 }
                .map { CellChange(it.memberId, year, month, it.day, it.count.coerceIn(0, 2), 0) }
            if (changes.isNotEmpty()) {
                pushHistory(
                    HistoryAction(
                        label = "$title sıfırlama",
                        changes = changes,
                        navigateToYearMonth = year to month
                    )
                )
            }
            repository.clearMonth(year, month)
            clearDraftsForMonths(setOf(year to month))
            _events.tryEmit(UiEvent.Snackbar("$title kayıtları sıfırlandı."))
        }
    }

    fun clearAllEntries() {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = repository.getAllEntriesOnce()
            val changes = existing
                .filter { it.count > 0 }
                .map { CellChange(it.memberId, it.year, it.month, it.day, it.count.coerceIn(0, 2), 0) }
            if (changes.isNotEmpty()) {
                pushHistory(
                    HistoryAction(
                        label = "Tüm kayıtları sıfırlama",
                        changes = changes
                    )
                )
            }
            repository.clearAllEntries()
            clearDrafts()
            _events.tryEmit(UiEvent.Snackbar("Tüm ayların kayıtları sıfırlandı."))
        }
    }

    fun applyParsedSchedule(
        days: List<com.example.data.export.ParsedDaySchedule>,
        detectedMonth: Int?,
        clearEmptyDays: Boolean
    ) {
        if (days.isEmpty()) return
        val year = selectedYearMonth.value.first
        val membersList = uiState.value.members
        viewModelScope.launch(Dispatchers.IO) {
            val updates = days
                .filter { !it.isEmptyDay || it.countsByMemberId.isNotEmpty() }
                .map { Triple(it.month, it.day, it.countsByMemberId) }
            val emptyDays = days
                .filter { it.isEmptyDay && it.countsByMemberId.isEmpty() }
                .map { it.month to it.day }

            // Capture before/after diff for atomic Undo/Redo
            val touchedMonths = (updates.map { it.first } + if (clearEmptyDays) emptyDays.map { it.first } else emptyList()).distinct()
            val existingByKey = mutableMapOf<Triple<Int, Int, Int>, Int>() // (month, day, memberId) -> count
            for (m in touchedMonths) {
                repository.getEntriesForMonthOnce(year, m).forEach { entry ->
                    existingByKey[Triple(m, entry.day, entry.memberId)] = entry.count.coerceIn(0, 2)
                }
            }

            val diffChanges = mutableListOf<CellChange>()
            if (clearEmptyDays) {
                for ((m, d) in emptyDays) {
                    for (member in membersList) {
                        val oldC = existingByKey[Triple(m, d, member.id)] ?: 0
                        if (oldC != 0) {
                            diffChanges.add(CellChange(member.id, year, m, d, oldC, 0))
                        }
                    }
                }
            }
            for ((m, d, counts) in updates) {
                for (member in membersList) {
                    val oldC = existingByKey[Triple(m, d, member.id)] ?: 0
                    val newC = (counts[member.id] ?: 0).coerceIn(0, 2)
                    if (oldC != newC) {
                        diffChanges.add(CellChange(member.id, year, m, d, oldC, newC))
                    }
                }
            }

            repository.applyParsedDays(
                year = year,
                dayUpdates = updates,
                clearEmptyDays = clearEmptyDays,
                emptyDays = emptyDays
            )
            clearDraftsForMonths(touchedMonths.map { year to it }.toSet())

            val targetMonth = detectedMonth ?: days.first().month
            if (diffChanges.isNotEmpty()) {
                pushHistory(
                    HistoryAction(
                        label = "WhatsApp aktarma (${days.size} gün)",
                        changes = diffChanges,
                        navigateToYearMonth = year to targetMonth
                    )
                )
            }

            selectedYearMonth.value = year to targetMonth
            val totalPeopleMarks = updates.sumOf { it.third.values.sum() }
            _events.tryEmit(
                UiEvent.Snackbar(
                    "${days.size} gün ${DateUtils.monthName(targetMonth)} tablosuna aktarıldı (Toplam +$totalPeopleMarks)."
                )
            )
        }
    }

    fun exportExcelToUri(uri: Uri) {
        val state = uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(uri)?.use { out ->
                    XlsxExporter.writeWorkbook(
                        outputStream = out,
                        year = state.selectedYear,
                        month = state.selectedMonth,
                        daysInMonth = state.daysInMonth,
                        members = state.members,
                        countsByKey = state.countsByKey
                    )
                } ?: error("Dosya akışı açılamadı.")
                _events.tryEmit(
                    UiEvent.Snackbar("${state.monthTitle} Excel (.xlsx) dosyası kaydedildi.")
                )
            } catch (e: Exception) {
                _events.tryEmit(
                    UiEvent.Snackbar("Excel dışa aktarılamadı: ${e.localizedMessage ?: "Bilinmeyen hata"}")
                )
            }
        }
    }

    fun shareExcel() {
        val state = uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val exportDir = File(getApplication<Application>().cacheDir, "exports")
                if (!exportDir.exists()) exportDir.mkdirs()
                val fileName = DateUtils.excelFileName(state.selectedYear, state.selectedMonth)
                val targetFile = File(exportDir, fileName)
                FileOutputStream(targetFile).use { out ->
                    XlsxExporter.writeWorkbook(
                        outputStream = out,
                        year = state.selectedYear,
                        month = state.selectedMonth,
                        daysInMonth = state.daysInMonth,
                        members = state.members,
                        countsByKey = state.countsByKey
                    )
                }
                _events.tryEmit(
                    UiEvent.ShareFile(
                        file = targetFile,
                        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        chooserTitle = "${state.monthTitle} Excel Dosyasını Paylaş"
                    )
                )
            } catch (e: Exception) {
                _events.tryEmit(
                    UiEvent.Snackbar("Paylaşım hazırlanamadı: ${e.localizedMessage ?: "Hata"}")
                )
            }
        }
    }

    fun exportPdfToUri(uri: Uri) {
        val state = uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(uri)?.use { out ->
                    PdfExporter.writePdf(
                        outputStream = out,
                        year = state.selectedYear,
                        month = state.selectedMonth,
                        daysInMonth = state.daysInMonth,
                        members = state.members,
                        countsByKey = state.countsByKey
                    )
                } ?: error("Dosya akışı açılamadı.")
                _events.tryEmit(
                    UiEvent.Snackbar("${state.monthTitle} PDF dosyası kaydedildi.")
                )
            } catch (e: Exception) {
                _events.tryEmit(
                    UiEvent.Snackbar("PDF kaydedilemedi: ${e.localizedMessage ?: "Bilinmeyen hata"}")
                )
            }
        }
    }

    fun sharePdf() {
        val state = uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val exportDir = File(getApplication<Application>().cacheDir, "exports")
                if (!exportDir.exists()) exportDir.mkdirs()
                val fileName = DateUtils.pdfFileName(state.selectedYear, state.selectedMonth)
                val targetFile = File(exportDir, fileName)
                FileOutputStream(targetFile).use { out ->
                    PdfExporter.writePdf(
                        outputStream = out,
                        year = state.selectedYear,
                        month = state.selectedMonth,
                        daysInMonth = state.daysInMonth,
                        members = state.members,
                        countsByKey = state.countsByKey
                    )
                }
                _events.tryEmit(
                    UiEvent.ShareFile(
                        file = targetFile,
                        mimeType = "application/pdf",
                        chooserTitle = "${state.monthTitle} PDF Dosyasını Paylaş"
                    )
                )
            } catch (e: Exception) {
                _events.tryEmit(
                    UiEvent.Snackbar("PDF hazırlanamadı: ${e.localizedMessage ?: "Hata"}")
                )
            }
        }
    }

    fun exportJsonBackupToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val payload = repository.getFullBackupPayload()
                val json = JsonBackupManager.serialize(payload.members, payload.entries)
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(StandardCharsets.UTF_8))
                } ?: error("Dosya akışı açılamadı.")
                _events.tryEmit(
                    UiEvent.Snackbar("Yedek alındı (${payload.entries.size} kayıt).")
                )
            } catch (e: Exception) {
                _events.tryEmit(
                    UiEvent.Snackbar("Yedek oluşturulamadı: ${e.localizedMessage ?: "Hata"}")
                )
            }
        }
    }

    fun importJsonBackupFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = getApplication<Application>().contentResolver
                val text = resolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader(StandardCharsets.UTF_8).readText()
                } ?: error("Dosya okunamadı.")

                when (val result = JsonBackupManager.parse(text)) {
                    is BackupParseResult.Success -> {
                        repository.restoreBackup(result.payload)
                        clearDrafts()
                        _events.tryEmit(
                            UiEvent.Snackbar(
                                "Yedek geri yüklendi (${result.payload.entries.size} kayıt)."
                            )
                        )
                    }
                    is BackupParseResult.Error -> {
                        _events.tryEmit(UiEvent.Snackbar(result.message))
                    }
                }
            } catch (e: Exception) {
                _events.tryEmit(
                    UiEvent.Snackbar("Yedek okunamadı: ${e.localizedMessage ?: "Geçersiz dosya"}")
                )
            }
        }
    }

    fun currentExcelFileName(): String {
        val state = uiState.value
        return DateUtils.excelFileName(state.selectedYear, state.selectedMonth)
    }

    fun currentPdfFileName(): String {
        val state = uiState.value
        return DateUtils.pdfFileName(state.selectedYear, state.selectedMonth)
    }

    fun currentSummaryExcelFileName(): String {
        val state = uiState.value
        return if (state.summaryScope == SummaryScope.SELECTED_MONTH) {
            val slug = DateUtils.excelFileName(state.selectedYear, state.selectedMonth).removeSuffix(".xlsx")
            "${slug}_ozet.xlsx"
        } else {
            val last = state.allTimeLastDate
            val (y, m, d) = if (last != null) Triple(last.year, last.month, last.day) else DateUtils.currentYearMonthDay()
            DateUtils.summaryExcelFileName(y, m, d)
        }
    }

    fun currentSummaryPdfFileName(): String {
        val state = uiState.value
        return if (state.summaryScope == SummaryScope.SELECTED_MONTH) {
            val slug = DateUtils.pdfFileName(state.selectedYear, state.selectedMonth).removeSuffix(".pdf")
            "${slug}_ozet.pdf"
        } else {
            val last = state.allTimeLastDate
            val (y, m, d) = if (last != null) Triple(last.year, last.month, last.day) else DateUtils.currentYearMonthDay()
            DateUtils.summaryPdfFileName(y, m, d)
        }
    }

    private fun activeSummaryExportData(state: KadroUiState): Pair<String, List<MemberSummaryRow>> =
        if (state.summaryScope == SummaryScope.SELECTED_MONTH) {
            state.monthTitle to state.selectedMonthSummaryRows
        } else {
            state.allTimeRangeLabel to state.summaryRows
        }

    fun exportSummaryExcelToUri(uri: Uri) {
        val state = uiState.value
        val (label, rows) = activeSummaryExportData(state)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(uri)?.use { out ->
                    XlsxExporter.writeSummaryWorkbook(
                        outputStream = out,
                        rangeLabel = label,
                        rows = rows
                    )
                } ?: error("Dosya akışı açılamadı.")
                val msg = if (state.summaryScope == SummaryScope.SELECTED_MONTH) {
                    "${state.monthTitle} kişi toplamları Excel (.xlsx) olarak kaydedildi."
                } else {
                    "Genel kişi toplamları Excel (.xlsx) olarak kaydedildi."
                }
                _events.tryEmit(UiEvent.Snackbar(msg))
            } catch (e: Exception) {
                _events.tryEmit(
                    UiEvent.Snackbar("Özet Excel kaydedilemedi: ${e.localizedMessage ?: "Bilinmeyen hata"}")
                )
            }
        }
    }

    fun shareSummaryExcel() {
        val state = uiState.value
        val (label, rows) = activeSummaryExportData(state)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val exportDir = File(getApplication<Application>().cacheDir, "exports")
                if (!exportDir.exists()) exportDir.mkdirs()
                val fileName = currentSummaryExcelFileName()
                val targetFile = File(exportDir, fileName)
                FileOutputStream(targetFile).use { out ->
                    XlsxExporter.writeSummaryWorkbook(
                        outputStream = out,
                        rangeLabel = label,
                        rows = rows
                    )
                }
                _events.tryEmit(
                    UiEvent.ShareFile(
                        file = targetFile,
                        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        chooserTitle = "$label Kişi Toplamları Excel Paylaş"
                    )
                )
            } catch (e: Exception) {
                _events.tryEmit(
                    UiEvent.Snackbar("Özet Excel hazırlanamadı: ${e.localizedMessage ?: "Hata"}")
                )
            }
        }
    }

    fun exportSummaryPdfToUri(uri: Uri) {
        val state = uiState.value
        val (label, rows) = activeSummaryExportData(state)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(uri)?.use { out ->
                    PdfExporter.writeSummaryPdf(
                        outputStream = out,
                        rangeLabel = label,
                        rows = rows
                    )
                } ?: error("Dosya akışı açılamadı.")
                val msg = if (state.summaryScope == SummaryScope.SELECTED_MONTH) {
                    "${state.monthTitle} kişi toplamları PDF olarak kaydedildi."
                } else {
                    "Genel kişi toplamları PDF olarak kaydedildi."
                }
                _events.tryEmit(UiEvent.Snackbar(msg))
            } catch (e: Exception) {
                _events.tryEmit(
                    UiEvent.Snackbar("Özet PDF kaydedilemedi: ${e.localizedMessage ?: "Bilinmeyen hata"}")
                )
            }
        }
    }

    fun shareSummaryPdf() {
        val state = uiState.value
        val (label, rows) = activeSummaryExportData(state)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val exportDir = File(getApplication<Application>().cacheDir, "exports")
                if (!exportDir.exists()) exportDir.mkdirs()
                val fileName = currentSummaryPdfFileName()
                val targetFile = File(exportDir, fileName)
                FileOutputStream(targetFile).use { out ->
                    PdfExporter.writeSummaryPdf(
                        outputStream = out,
                        rangeLabel = label,
                        rows = rows
                    )
                }
                _events.tryEmit(
                    UiEvent.ShareFile(
                        file = targetFile,
                        mimeType = "application/pdf",
                        chooserTitle = "$label Kişi Toplamları PDF Paylaş"
                    )
                )
            } catch (e: Exception) {
                _events.tryEmit(
                    UiEvent.Snackbar("Özet PDF hazırlanamadı: ${e.localizedMessage ?: "Hata"}")
                )
            }
        }
    }

    fun currentBackupFileName(): String = DateUtils.backupFileName()
}
