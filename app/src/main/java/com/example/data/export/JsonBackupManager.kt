package com.example.data.export

import com.example.data.local.DefaultRoster
import com.example.data.local.TeamMemberEntity
import com.example.data.local.WorkEntryEntity
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val members: List<TeamMemberEntity>,
    val entries: List<WorkEntryEntity>
)

sealed interface BackupParseResult {
    data class Success(val payload: BackupPayload) : BackupParseResult
    data class Error(val message: String) : BackupParseResult
}

object JsonBackupManager {
    private const val FORMAT_ID = "kadro_sayim_backup"
    private const val SCHEMA_VERSION = 1

    fun serialize(members: List<TeamMemberEntity>, entries: List<WorkEntryEntity>): String {
        val root = JSONObject()
        root.put("format", FORMAT_ID)
        root.put("version", SCHEMA_VERSION)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val membersArr = JSONArray()
        members.sortedBy { it.displayOrder }.forEach { member ->
            val obj = JSONObject()
            obj.put("id", member.id)
            obj.put("name", member.name)
            obj.put("displayOrder", member.displayOrder)
            membersArr.put(obj)
        }
        root.put("members", membersArr)

        val entriesArr = JSONArray()
        entries.filter { it.count > 0 }.forEach { entry ->
            val obj = JSONObject()
            obj.put("memberId", entry.memberId)
            obj.put("year", entry.year)
            obj.put("month", entry.month)
            obj.put("day", entry.day)
            obj.put("count", entry.count)
            entriesArr.put(obj)
        }
        root.put("entries", entriesArr)

        return root.toString(2)
    }

    fun parse(jsonText: String): BackupParseResult {
        return try {
            val root = JSONObject(jsonText)
            val membersArr = root.optJSONArray("members")
                ?: return BackupParseResult.Error("Yedek dosyasında ekip listesi ('members') bulunamadı.")

            val parsedMembers = mutableListOf<TeamMemberEntity>()
            for (i in 0 until membersArr.length()) {
                val obj = membersArr.optJSONObject(i) ?: continue
                val id = obj.optInt("id", -1)
                val name = obj.optString("name", "").trim()
                val order = obj.optInt("displayOrder", id)
                if (id in 1..12 && name.isNotEmpty()) {
                    parsedMembers.add(TeamMemberEntity(id = id, name = name, displayOrder = order))
                }
            }

            if (parsedMembers.isEmpty()) {
                return BackupParseResult.Error("Yedek dosyasında geçerli kişi kaydı bulunamadı.")
            }

            // Ensure all 12 IDs exist by filling any missing ID with default
            val existingIds = parsedMembers.map { it.id }.toSet()
            val finalMembers = (parsedMembers + DefaultRoster.members.filter { it.id !in existingIds })
                .sortedBy { it.displayOrder }
                .take(12)

            val entriesArr = root.optJSONArray("entries") ?: JSONArray()
            val parsedEntries = mutableListOf<WorkEntryEntity>()
            for (i in 0 until entriesArr.length()) {
                val obj = entriesArr.optJSONObject(i) ?: continue
                val memberId = obj.optInt("memberId", -1)
                val year = obj.optInt("year", -1)
                val month = obj.optInt("month", -1)
                val day = obj.optInt("day", -1)
                val count = obj.optInt("count", 0)
                if (memberId in 1..12 && year in 2000..2100 && month in 1..12 && day in 1..31 && count > 0) {
                    val maxDays = DateUtils.daysInMonth(year, month)
                    if (day <= maxDays) {
                        parsedEntries.add(
                            WorkEntryEntity(
                                memberId = memberId,
                                year = year,
                                month = month,
                                day = day,
                                count = count.coerceAtMost(2)
                            )
                        )
                    }
                }
            }

            BackupParseResult.Success(
                BackupPayload(
                    members = finalMembers,
                    entries = parsedEntries
                )
            )
        } catch (e: Exception) {
            BackupParseResult.Error("Geçersiz JSON yedek dosyası. Lütfen doğru yedek dosyasını seçin.")
        }
    }
}
