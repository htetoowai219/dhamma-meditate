package com.dhammameditate.data.repository

import com.dhammameditate.data.local.PracticeLogDao
import com.dhammameditate.data.local.PracticeLogEntity
import com.dhammameditate.data.local.PracticeLogSource
import java.util.UUID
import kotlinx.coroutines.flow.Flow

class PracticeLogRepository(
    private val practiceLogDao: PracticeLogDao
) {
    fun observeEntries(): Flow<List<PracticeLogEntity>> = practiceLogDao.observeAll()

    suspend fun recordCompletedSession(
        sessionName: String,
        sourceType: String,
        durationMs: Long,
        completedAtEpochMs: Long = System.currentTimeMillis()
    ): PracticeLogEntity? {
        if (durationMs <= 0L) return null
        val sanitizedName = when (sourceType) {
            PracticeLogSource.QUICK_MEDITATE -> ""
            else -> sessionName.trim()
        }
        val entry = PracticeLogEntity(
            id = UUID.randomUUID().toString(),
            sessionName = sanitizedName,
            sourceType = sourceType,
            durationMs = durationMs,
            completedAtEpochMs = completedAtEpochMs
        )
        practiceLogDao.insert(entry)
        return entry
    }

    suspend fun deleteEntry(id: String) {
        practiceLogDao.deleteById(id)
    }

    suspend fun clearAll() {
        practiceLogDao.deleteAll()
    }
}
