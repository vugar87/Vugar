package com.example.data.repository

import com.example.data.export.BackupPayload
import com.example.data.local.CellTapMode
import com.example.data.local.DefaultRoster
import com.example.data.local.KadroDao
import com.example.data.local.TeamMemberEntity
import com.example.data.local.ThemeMode
import com.example.data.local.ThemePreferences
import com.example.data.local.WorkEntryEntity
import kotlinx.coroutines.flow.Flow

class KadroRepository(
    private val dao: KadroDao,
    private val preferences: ThemePreferences
) {
    val members: Flow<List<TeamMemberEntity>> = dao.observeMembers()
    val totalNonZeroRecords: Flow<Int> = dao.observeTotalNonZeroRecords()
    val allNonZeroEntries: Flow<List<WorkEntryEntity>> = dao.observeAllNonZeroEntries()
    val themeMode: Flow<ThemeMode> = preferences.themeMode
    val cellTapMode: Flow<CellTapMode> = preferences.cellTapMode
    val summarySortModeName: Flow<String> = preferences.summarySortModeName

    fun observeEntriesForMonth(year: Int, month: Int): Flow<List<WorkEntryEntity>> =
        dao.observeEntriesForMonth(year, month)

    suspend fun ensureSeeded() {
        val current = dao.getMembersOnce()
        if (current.isEmpty()) {
            dao.upsertMembers(DefaultRoster.members)
        } else if (current.size < 12) {
            val ids = current.map { it.id }.toSet()
            val missing = DefaultRoster.members.filter { it.id !in ids }
            if (missing.isNotEmpty()) {
                dao.upsertMembers(missing)
            }
        }
    }

    suspend fun cycleCount(memberId: Int, year: Int, month: Int, day: Int) {
        dao.cycleCount(memberId, year, month, day)
    }

    suspend fun setCount(memberId: Int, year: Int, month: Int, day: Int, count: Int) {
        dao.setCount(memberId, year, month, day, count.coerceIn(0, 2))
    }

    suspend fun updateMemberName(member: TeamMemberEntity, newName: String) {
        val trimmed = newName.trim().take(24)
        if (trimmed.isNotEmpty()) {
            dao.upsertMember(member.copy(name = trimmed))
        }
    }

    suspend fun updateAllMembers(members: List<TeamMemberEntity>) {
        dao.upsertMembers(members)
    }

    suspend fun resetRosterToDefaults() {
        dao.upsertMembers(DefaultRoster.members)
    }

    suspend fun clearMonth(year: Int, month: Int) {
        dao.clearMonth(year, month)
    }

    suspend fun getAllEntriesOnce(): List<WorkEntryEntity> =
        dao.getAllEntriesOnce()

    suspend fun clearAllEntries() {
        dao.clearAllEntries()
    }

    suspend fun applyParsedDays(
        year: Int,
        dayUpdates: List<Triple<Int, Int, Map<Int, Int>>>,
        clearEmptyDays: Boolean,
        emptyDays: List<Pair<Int, Int>>
    ) {
        dao.applyParsedDays(year, dayUpdates, clearEmptyDays, emptyDays)
    }

    suspend fun getEntriesForMonthOnce(year: Int, month: Int): List<com.example.data.local.WorkEntryEntity> =
        dao.getEntriesForMonthOnce(year, month)

    suspend fun applyCellValueBatch(entries: List<com.example.data.local.WorkEntryEntity>) {
        dao.applyCellValueBatch(entries)
    }

    suspend fun getFullBackupPayload(): BackupPayload {
        val members = dao.getMembersOnce().ifEmpty { DefaultRoster.members }
        val entries = dao.getAllEntriesOnce()
        return BackupPayload(members = members, entries = entries)
    }

    suspend fun restoreBackup(payload: BackupPayload) {
        dao.restoreBackup(payload.members, payload.entries)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    suspend fun setCellTapMode(mode: CellTapMode) {
        preferences.setCellTapMode(mode)
    }

    suspend fun setSummarySortModeName(name: String) {
        preferences.setSummarySortModeName(name)
    }
}
