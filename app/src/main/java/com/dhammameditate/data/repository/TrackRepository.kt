package com.dhammameditate.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.dhammameditate.data.local.AppDatabase
import com.dhammameditate.data.local.TrackDao
import com.dhammameditate.data.local.TrackEntity
import com.dhammameditate.data.local.TrackTagCrossRef
import com.dhammameditate.data.local.TrackTagDao
import com.dhammameditate.data.local.TrackTagEntity
import com.dhammameditate.ui.library.TrackTitleValidation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface TagCreateResult {
    data class Created(val tag: TrackTagEntity) : TagCreateResult
    data class AlreadyExists(val tag: TrackTagEntity) : TagCreateResult
    data object InvalidName : TagCreateResult
}

sealed interface TagRenameResult {
    data class Renamed(val tag: TrackTagEntity) : TagRenameResult
    data object DuplicateName : TagRenameResult
    data object InvalidName : TagRenameResult
    data object NotFound : TagRenameResult
}

class TrackRepository(
    context: Context,
    private val database: AppDatabase,
    private val trackDao: TrackDao,
    private val trackTagDao: TrackTagDao
) {
    val audioDir: File = File(context.applicationContext.filesDir, AUDIO_DIR_NAME)

    fun observeTracks(): Flow<List<TrackEntity>> = trackDao.observeAll()

    fun observeTrack(id: String): Flow<TrackEntity?> = trackDao.observeById(id)

    fun observeAllTags(): Flow<List<TrackTagEntity>> = trackTagDao.observeAllTags()

    fun observeTracksWithTags(): Flow<List<TrackWithTags>> = combine(
        trackDao.observeAll(),
        trackTagDao.observeAllTags(),
        trackTagDao.observeAllCrossRefs()
    ) { tracks, tags, crossRefs ->
        TrackTagging.combineTracksWithTags(
            tracks = tracks,
            tags = tags,
            crossRefs = crossRefs
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeStorageUsageBytes(): Flow<Long> = trackDao.observeAll().mapLatest { tracks ->
        withContext(Dispatchers.IO) {
            tracks.sumOf { track ->
                resolveAudioFile(track).takeIf(File::exists)?.length() ?: 0L
            }
        }
    }

    suspend fun getTrack(id: String): TrackEntity? = trackDao.getById(id)

    suspend fun renameTrack(id: String, rawTitle: String): String? {
        val normalized = TrackTitleValidation.normalize(rawTitle) ?: return null
        val updatedRows = withContext(Dispatchers.IO) {
            trackDao.updateTitle(id = id, title = normalized)
        }
        return if (updatedRows > 0) normalized else null
    }

    suspend fun updateTrackDetails(
        trackId: String,
        rawTitle: String,
        tagIds: Set<String>
    ): String? {
        val normalizedTitle = TrackTitleValidation.normalize(rawTitle) ?: return null
        return withContext(Dispatchers.IO) {
            database.withTransaction {
                val updatedRows = trackDao.updateTitle(id = trackId, title = normalizedTitle)
                if (updatedRows <= 0) return@withTransaction null
                trackTagDao.deleteCrossRefsForTrack(trackId)
                val validRefs = tagIds.mapNotNull { tagId ->
                    if (trackTagDao.getById(tagId) != null) {
                        TrackTagCrossRef(trackId = trackId, tagId = tagId)
                    } else {
                        null
                    }
                }
                if (validRefs.isNotEmpty()) {
                    trackTagDao.insertCrossRefs(validRefs)
                }
                normalizedTitle
            }
        }
    }

    suspend fun createTag(rawName: String): TagCreateResult {
        val normalizedName = TrackTagging.normalizeDisplayName(rawName)
            ?: return TagCreateResult.InvalidName
        val key = TrackTagging.normalizeKey(normalizedName)
        return withContext(Dispatchers.IO) {
            database.withTransaction {
                val existing = trackTagDao.getByNormalizedName(key)
                if (existing != null) {
                    return@withTransaction TagCreateResult.AlreadyExists(existing)
                }
                val newTag = TrackTagEntity(
                    id = UUID.randomUUID().toString(),
                    name = normalizedName,
                    normalizedName = key,
                    createdAtEpochMs = System.currentTimeMillis()
                )
                trackTagDao.insertTag(newTag)
                TagCreateResult.Created(newTag)
            }
        }
    }

    suspend fun renameTag(tagId: String, rawName: String): TagRenameResult {
        val normalizedName = TrackTagging.normalizeDisplayName(rawName)
            ?: return TagRenameResult.InvalidName
        val key = TrackTagging.normalizeKey(normalizedName)
        return withContext(Dispatchers.IO) {
            database.withTransaction {
                val current = trackTagDao.getById(tagId)
                    ?: return@withTransaction TagRenameResult.NotFound
                val duplicate = trackTagDao.getByNormalizedName(key)
                if (duplicate != null && duplicate.id != tagId) {
                    return@withTransaction TagRenameResult.DuplicateName
                }
                trackTagDao.updateTagName(
                    id = tagId,
                    name = normalizedName,
                    normalizedName = key
                )
                TagRenameResult.Renamed(
                    current.copy(
                        name = normalizedName,
                        normalizedName = key
                    )
                )
            }
        }
    }

    suspend fun deleteTag(tagId: String) {
        withContext(Dispatchers.IO) {
            trackTagDao.deleteTagById(tagId)
        }
    }

    fun resolveAudioFile(track: TrackEntity): File {
        val safeName = File(track.localFileName).name
        return File(audioDir, safeName)
    }

    suspend fun insertTrack(track: TrackEntity) {
        trackDao.insert(track)
    }

    suspend fun deleteAudioFile(track: TrackEntity) {
        withContext(Dispatchers.IO) {
            val file = resolveAudioFile(track)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    companion object {
        const val AUDIO_DIR_NAME = "audio"
    }
}
