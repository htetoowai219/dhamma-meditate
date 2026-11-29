package com.dhammameditate.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "track_tag_cross_ref",
    primaryKeys = ["track_id", "tag_id"],
    foreignKeys = [
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["track_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TrackTagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["track_id"]),
        Index(value = ["tag_id"])
    ]
)
data class TrackTagCrossRef(
    @ColumnInfo(name = "track_id")
    val trackId: String,
    @ColumnInfo(name = "tag_id")
    val tagId: String
)
