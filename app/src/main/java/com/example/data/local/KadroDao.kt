package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface KadroDao {
    @Query("SELECT * FROM team_members ORDER BY displayOrder ASC")
    fun observeMembers(): Flow<List<TeamMemberEntity>>

    @Query("SELECT * FROM team_members ORDER BY displayOrder ASC")
    suspend fun getMembersOnce(): List<TeamMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMember(member: TeamMemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembers(members: List<TeamMemberEntity>)

    @Query("SELECT * FROM work_entries WHERE year = :year AND month = :month")
    fun observeEntriesForMonth(year: Int, month: Int): Flow<List<WorkEntryEntity>>

    @Query("SELECT * FROM work_entries ORDER BY year ASC, month ASC, day ASC, memberId ASC")
    suspend fun getAllEntriesOnce(): List<WorkEntryEntity>

    @Query("SELECT COUNT(*) FROM work_entries WHERE count > 0")
    fun observeTotalNonZeroRecords(): Flow<Int>

    @Query("SELECT * FROM work_entries WHERE count > 0 ORDER BY year ASC, month ASC, day ASC, memberId ASC")
    fun observeAllNonZeroEntries(): Flow<List<WorkEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: WorkEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntries(entries: List<WorkEntryEntity>)

    @Query(
        "DELETE FROM work_entries WHERE memberId = :memberId AND year = :year AND month = :month AND day = :day"
    )
    suspend fun deleteEntry(memberId: Int, year: Int, month: Int, day: Int)

    @Query("DELETE FROM work_entries WHERE year = :year AND month = :month")
    suspend fun clearMonth(year: Int, month: Int)

    @Query("DELETE FROM work_entries")
    suspend fun clearAllEntries()

    @Query("SELECT * FROM work_entries WHERE memberId = :memberId AND year = :year AND month = :month AND day = :day LIMIT 1")
    suspend fun getEntryOnce(memberId: Int, year: Int, month: Int, day: Int): WorkEntryEntity?

    @Transaction
    suspend fun setCount(memberId: Int, year: Int, month: Int, day: Int, count: Int) {
        val clamped = count.coerceIn(0, 2)
        if (clamped <= 0) {
            deleteEntry(memberId, year, month, day)
        } else {
            upsertEntry(WorkEntryEntity(memberId, year, month, day, clamped))
        }
    }

    @Transaction
    suspend fun cycleCount(memberId: Int, year: Int, month: Int, day: Int) {
        val current = getEntryOnce(memberId, year, month, day)?.count ?: 0
        val next = when (current) {
            0 -> 1
            1 -> 2
            else -> 0
        }
        setCount(memberId, year, month, day, next)
    }

    @Transaction
    suspend fun restoreBackup(members: List<TeamMemberEntity>, entries: List<WorkEntryEntity>) {
        upsertMembers(members)
        clearAllEntries()
        val positiveEntries = entries.filter { it.count > 0 }
        if (positiveEntries.isNotEmpty()) {
            upsertEntries(positiveEntries)
        }
    }

    @Transaction
    suspend fun applyParsedDays(
        year: Int,
        monthToDayUpdates: List<Triple<Int, Int, Map<Int, Int>>>, // (month, day, memberId -> count 1..2)
        clearEmptyDays: Boolean,
        emptyDays: List<Pair<Int, Int>> // (month, day)
    ) {
        if (clearEmptyDays) {
            for ((m, d) in emptyDays) {
                deleteDayEntries(year, m, d)
            }
        }
        for ((m, d, counts) in monthToDayUpdates) {
            deleteDayEntries(year, m, d)
            val entries = counts.mapNotNull { (memberId, count) ->
                val clamped = count.coerceIn(0, 2)
                if (clamped > 0) WorkEntryEntity(memberId, year, m, d, clamped) else null
            }
            if (entries.isNotEmpty()) {
                upsertEntries(entries)
            }
        }
    }

    @Query("DELETE FROM work_entries WHERE year = :year AND month = :month AND day = :day")
    suspend fun deleteDayEntries(year: Int, month: Int, day: Int)

    @Transaction
    suspend fun applyCellValueBatch(entries: List<WorkEntryEntity>) {
        for (entry in entries) {
            val clamped = entry.count.coerceIn(0, 2)
            if (clamped <= 0) {
                deleteEntry(entry.memberId, entry.year, entry.month, entry.day)
            } else {
                upsertEntry(entry.copy(count = clamped))
            }
        }
    }

    @Query("SELECT * FROM work_entries WHERE year = :year AND month = :month")
    suspend fun getEntriesForMonthOnce(year: Int, month: Int): List<WorkEntryEntity>
}
