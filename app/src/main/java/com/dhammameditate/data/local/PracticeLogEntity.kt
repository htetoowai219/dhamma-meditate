package com.dhammameditate.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object PracticeLogSource {
    const val SAVED_SESSION = "SAVED_SESSION"
    const val QUICK_MEDITATE = "QUICK_MEDITATE"
    const val SINGLE_TRACK = "SINGLE_TRACK"
}

@Entity(
    tableName = "practice_log",
    indices = [Index(value = ["completed_at_epoch_ms"])]
)
data class PracticeLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "session_name")
    val sessionName: String,
    @ColumnInfo(name = "source_type")
    val sourceType: String,
    @ColumnInfo(name = "duration_ms")
    val durationMs: Long,
    @ColumnInfo(name = "completed_at_epoch_ms")
    val completedAtEpochMs: Long
)
