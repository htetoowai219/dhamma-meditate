package com.dhammameditate.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackTagDao {
    @Query("SELECT * FROM track_tags ORDER BY name COLLATE NOCASE ASC")
    fun observeAllTags(): Flow<List<TrackTagEntity>>

    @Query("SELECT * FROM track_tag_cross_ref")
    fun observeAllCrossRefs(): Flow<List<TrackTagCrossRef>>

    @Query("SELECT * FROM track_tags WHERE normalized_name = :normalizedName LIMIT 1")
    suspend fun getByNormalizedName(normalizedName: String): TrackTagEntity?

    @Query("SELECT * FROM track_tags WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TrackTagEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTag(tag: TrackTagEntity)

    @Query("UPDATE track_tags SET name = :name, normalized_name = :normalizedName WHERE id = :id")
    suspend fun updateTagName(id: String, name: String, normalizedName: String): Int

    @Query("DELETE FROM track_tags WHERE id = :id")
    suspend fun deleteTagById(id: String): Int

    @Query("DELETE FROM track_tag_cross_ref WHERE track_id = :trackId")
    suspend fun deleteCrossRefsForTrack(trackId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRefs(crossRefs: List<TrackTagCrossRef>)
}
