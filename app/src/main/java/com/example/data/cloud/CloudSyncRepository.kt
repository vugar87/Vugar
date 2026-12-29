package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.export.DateUtils
import com.example.data.local.TeamMemberEntity
import com.example.data.local.WorkEntryEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Locale

data class OwnerSyncMeta(
    val shareId: String,
    val shareEnabled: Boolean
)

class CloudSyncRepository(
    private val dbProvider: () -> FirebaseFirestore,
    private val authProvider: () -> FirebaseAuth = { Firebase.auth }
) {
    constructor(db: FirebaseFirestore, auth: FirebaseAuth = Firebase.auth) : this(
        dbProvider = { db },
        authProvider = { auth }
    )

    constructor(context: Context) : this(
        dbProvider = {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        },
        authProvider = { Firebase.auth }
    )

    private val db: FirebaseFirestore by lazy { dbProvider() }
    private val auth: FirebaseAuth by lazy { authProvider() }

    private val secureRandom = SecureRandom()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Bulut eşitleme için Google hesabıyla giriş yapılmalı.")

    fun generateShareId(): String {
        val bytes = ByteArray(10)
        secureRandom.nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }
        return "idob-$hex"
    }

    suspend fun ensureOwnerMeta(
        preferredShareId: String?,
        defaultShareEnabled: Boolean
    ): Result<OwnerSyncMeta> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val remoteShareId = snapshot.getString("shareId")?.takeIf { it.length >= 12 }
                val remoteEnabled = snapshot.getBoolean("shareEnabled") ?: defaultShareEnabled
                if (remoteShareId != null) {
                    return Result.success(OwnerSyncMeta(remoteShareId, remoteEnabled))
                }
            }
            val newShareId = preferredShareId?.takeIf { it.length >= 12 } ?: generateShareId()
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "shareId" to newShareId,
                    "shareEnabled" to defaultShareEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "shareId" to newShareId,
                        "shareEnabled" to defaultShareEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(OwnerSyncMeta(newShareId, defaultShareEnabled))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setShareEnabled(shareId: String, enabled: Boolean): Result<Unit> {
        var docPath = "sharedBoards/$shareId"
        return try {
            val uid = requireUserId()
            require(shareId.length >= 12) { "Geçersiz pano kodu." }

            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            if (userRef.get().await().exists()) {
                userRef.update(
                    mapOf(
                        "shareEnabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val boardRef = db.collection("sharedBoards").document(shareId)
            docPath = boardRef.path
            if (boardRef.get().await().exists()) {
                boardRef.update(
                    mapOf(
                        "shareEnabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun rotateShareId(
        oldShareId: String?,
        members: List<TeamMemberEntity>,
        allEntries: List<WorkEntryEntity>,
        shareEnabled: Boolean
    ): Result<String> {
        var docPath = "sharedBoards/rotate"
        return try {
            val uid = requireUserId()
            // Disable old link immediately if it exists
            if (!oldShareId.isNullOrBlank() && oldShareId.length >= 12) {
                val oldRef = db.collection("sharedBoards").document(oldShareId)
                docPath = oldRef.path
                val oldSnap = oldRef.get().await()
                if (oldSnap.exists() && oldSnap.getString("ownerUid") == uid) {
                    oldRef.update(
                        mapOf(
                            "shareEnabled" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val newShareId = generateShareId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            if (userRef.get().await().exists()) {
                userRef.update(
                    mapOf(
                        "shareId" to newShareId,
                        "shareEnabled" to shareEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "shareId" to newShareId,
                        "shareEnabled" to shareEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            syncBoardSnapshot(
                shareId = newShareId,
                shareEnabled = shareEnabled,
                members = members,
                allEntries = allEntries,
                title = "IDOB Sayılar"
            ).getOrThrow()

            Result.success(newShareId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncBoardSnapshot(
        shareId: String,
        shareEnabled: Boolean,
        members: List<TeamMemberEntity>,
        allEntries: List<WorkEntryEntity>,
        title: String = "IDOB Sayılar"
    ): Result<Unit> {
        var docPath = "sharedBoards/$shareId"
        return try {
            val uid = requireUserId()
            require(shareId.length in 12..64) { "Geçersiz pano kodu." }

            val orderedMembers = members.sortedBy { it.displayOrder }.take(20)
            val memberMaps = orderedMembers.map { m ->
                mapOf(
                    "id" to m.id.toLong(),
                    "name" to m.name.take(24),
                    "displayOrder" to m.displayOrder.toLong()
                )
            }

            val positiveEntries = allEntries.filter { it.count > 0 && it.year in 2000..2100 && it.month in 1..12 && it.day in 1..31 }
            val byMonth = positiveEntries.groupBy { formatMonthKey(it.year, it.month) }
            val monthKeys = byMonth.keys.sorted().take(120)

            val memberTotals = mutableMapOf<String, Long>()
            val memberActiveDays = mutableMapOf<String, Long>()
            val memberSingleDays = mutableMapOf<String, Long>()
            val memberDoubleDays = mutableMapOf<String, Long>()
            val activeDates = HashSet<String>()
            var allTimeGrandTotal = 0L
            var firstDate: String? = null
            var lastDate: String? = null

            for (entry in positiveEntries) {
                val c = entry.count.coerceIn(1, 2).toLong()
                val memberKey = entry.memberId.toString()
                val dateKey = String.format(Locale.US, "%04d-%02d-%02d", entry.year, entry.month, entry.day)
                activeDates.add(dateKey)
                if (firstDate == null || dateKey < firstDate) firstDate = dateKey
                if (lastDate == null || dateKey > lastDate) lastDate = dateKey
                allTimeGrandTotal += c
                memberTotals[memberKey] = (memberTotals[memberKey] ?: 0L) + c
                memberActiveDays[memberKey] = (memberActiveDays[memberKey] ?: 0L) + 1L
                if (c == 1L) {
                    memberSingleDays[memberKey] = (memberSingleDays[memberKey] ?: 0L) + 1L
                } else {
                    memberDoubleDays[memberKey] = (memberDoubleDays[memberKey] ?: 0L) + 1L
                }
            }

            val boardRef = db.collection("sharedBoards").document(shareId)
            docPath = boardRef.path
            val existingBoard = boardRef.get().await()
            val previousMonthKeys = if (existingBoard.exists()) {
                (existingBoard.get("monthKeys") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.toSet()
                    ?: emptySet()
            } else {
                emptySet()
            }

            val boardFields = buildMap<String, Any> {
                put("title", title.take(60))
                put("shareEnabled", shareEnabled)
                put("members", memberMaps)
                put("monthKeys", monthKeys)
                put("memberTotals", memberTotals)
                put("memberActiveDays", memberActiveDays)
                put("memberSingleDays", memberSingleDays)
                put("memberDoubleDays", memberDoubleDays)
                put("allTimeGrandTotal", allTimeGrandTotal)
                put("allTimeActiveDays", activeDates.size.toLong())
                if (firstDate != null) put("allTimeFirstDate", firstDate)
                if (lastDate != null) put("allTimeLastDate", lastDate)
                put("updatedAt", FieldValue.serverTimestamp())
            }

            if (existingBoard.exists()) {
                boardRef.update(boardFields).await()
            } else {
                val createPayload = boardFields + mapOf(
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                boardRef.set(createPayload).await()
            }

            // Upsert active month docs
            val monthsCol = boardRef.collection("months")
            for (monthKey in monthKeys) {
                val monthEntries = byMonth[monthKey].orEmpty()
                val year = monthKey.substring(0, 4).toInt()
                val month = monthKey.substring(5, 7).toInt()
                val daysInMonth = DateUtils.daysInMonth(year, month)
                val countsMap = mutableMapOf<String, Long>()
                var monthGrandTotal = 0L
                for (entry in monthEntries) {
                    if (entry.day in 1..daysInMonth) {
                        val c = entry.count.coerceIn(1, 2).toLong()
                        countsMap["${entry.memberId}_${entry.day}"] = c
                        monthGrandTotal += c
                    }
                }
                val monthRef = monthsCol.document(monthKey)
                docPath = monthRef.path
                val existingMonth = monthRef.get().await()
                val monthFields = mapOf<String, Any>(
                    "year" to year.toLong(),
                    "month" to month.toLong(),
                    "daysInMonth" to daysInMonth.toLong(),
                    "grandTotal" to monthGrandTotal,
                    "counts" to countsMap,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existingMonth.exists()) {
                    monthRef.update(monthFields).await()
                } else {
                    val createMonth = monthFields + mapOf(
                        "ownerUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    monthRef.set(createMonth).await()
                }
            }

            // Delete months that became empty
            val removedMonths = previousMonthKeys - monthKeys.toSet()
            for (staleKey in removedMonths) {
                if (staleKey.matches(Regex("^[0-9]{4}-(0[1-9]|1[0-2])$"))) {
                    val staleRef = monthsCol.document(staleKey)
                    docPath = staleRef.path
                    val staleSnap = staleRef.get().await()
                    if (staleSnap.exists()) {
                        staleRef.delete().await()
                    }
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun formatMonthKey(year: Int, month: Int): String =
        String.format(Locale.US, "%04d-%02d", year, month)
}
