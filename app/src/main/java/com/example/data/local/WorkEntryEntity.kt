package com.example.data.local

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "work_entries",
    primaryKeys = ["memberId", "year", "month", "day"],
    indices = [Index(value = ["year", "month"])]
)
data class WorkEntryEntity(
    val memberId: Int,
    val year: Int,
    val month: Int, // 1..12
    val day: Int,   // 1..31
    val count: Int
)
