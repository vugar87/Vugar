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
    private val sortModeFlow = MutableStateFlow(SummarySortMode.TOTAL_DESC)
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

    private val historyLock = Any()
    private val undoStack = ArrayDeque<HistoryAction>()
    private val redoStack = ArrayDeque<HistoryAction>()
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
            sortModeFlow,
            repository.themeMode,
            repository.cellTapMode,
            editingCellFlow,
            repository.totalNonZeroRecords
        ) { sort, theme, tapMode, editing, allTimeCount ->
            MetaBundle(sort, theme, tapMode, editing, allTimeCount)
        },
        combine(canUndoFlow, canRedoFlow) { canUndo, canRedo -> canUndo to canRedo }
    ) { (ym, members, entries), meta, historyFlags ->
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
            sortMode = meta.sortMode,
            themeMode = meta.themeMode,
            cellTapMode = meta.tapMode,
            editingCell = meta.editingCell,
            canUndo = historyFlags.first,
            canRedo = historyFlags.second,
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

    private fun pushHistory(action: HistoryAction) {
        if (action.changes.isEmpty()) return
        synchronized(historyLock) {
            undoStack.addLast(action)
            if (undoStack.size > maxHistorySize) {
                undoStack.removeFirst()
            }
            redoStack.clear()
            canUndoFlow.value = undoStack.isNotEmpty()
            canRedoFlow.value = false
        }
    }

    fun undo() {
        val action = synchronized(historyLock) {
            if (undoStack.isEmpty()) return
            val popped = undoStack.removeLast()
            redoStack.addLast(popped)
            canUndoFlow.value = undoStack.isNotEmpty()
            canRedoFlow.value = redoStack.isNotEmpty()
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
        val action = synchronized(historyLock) {
            if (redoStack.isEmpty()) return
            val popped = redoStack.removeLast()
            undoStack.addLast(popped)
            canUndoFlow.value = undoStack.isNotEmpty()
            canRedoFlow.value = redoStack.isNotEmpty()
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
        val current = (state.countsByKey[member.id to day] ?: 0).coerceIn(0, 2)
        when (state.cellTapMode) {
            CellTapMode.QUICK_INCREMENT -> {
                val next = when (current) {
                    0 -> 1
                    1 -> 2
                    else -> 0
                }
                val year = state.selectedYear
                val month = state.selectedMonth
                pushHistory(
                    HistoryAction(
                        label = null,
                        changes = listOf(CellChange(member.id, year, month, day, current, next))
                    )
                )
                viewModelScope.launch(Dispatchers.IO) {
                    repository.setCount(member.id, year, month, day, next)
                }
            }
            CellTapMode.OPEN_EDITOR -> {
                editingCellFlow.value = EditingCell(member = member, day = day, currentCount = current)
            }
        }
    }

    fun onCellLongPress(member: TeamMemberEntity, day: Int) {
        val state = uiState.value
        val current = state.countsByKey[member.id to day] ?: 0
        editingCellFlow.value = EditingCell(member = member, day = day, currentCount = current.coerceIn(0, 2))
    }

    fun dismissCellEditor() {
        editingCellFlow.value = null
    }

    fun setCellCount(memberId: Int, day: Int, count: Int) {
        val state = uiState.value
        val year = state.selectedYear
        val month = state.selectedMonth
        val clamped = count.coerceIn(0, 2)
        val current = (state.countsByKey[memberId to day] ?: 0).coerceIn(0, 2)
        if (clamped != current) {
            pushHistory(
                HistoryAction(
                    label = null,
                    changes = listOf(CellChange(memberId, year, month, day, current, clamped))
                )
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.setCount(memberId, year, month, day, clamped)
        }
    }

    fun setSortMode(mode: SummarySortMode) {
        sortModeFlow.value = mode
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
            _events.tryEmit(UiEvent.Snackbar("$title kayıtları sıfırlandı."))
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

    fun currentBackupFileName(): String = DateUtils.backupFileName()
}
