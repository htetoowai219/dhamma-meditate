package com.dhammameditate.data.repository

import com.dhammameditate.data.local.TrackEntity
import com.dhammameditate.data.local.TrackTagCrossRef
import com.dhammameditate.data.local.TrackTagEntity
import java.text.BreakIterator
import java.util.Locale

data class TrackWithTags(
    val track: TrackEntity,
    val tags: List<TrackTagEntity>
)

sealed interface TrackFilter {
    data object All : TrackFilter
    data class Tag(val tagId: String) : TrackFilter
    data object Untagged : TrackFilter
}

object TrackTagging {
    const val MAX_TAG_NAME_LENGTH = 40

    fun truncateTagInput(rawName: String, maxLength: Int = MAX_TAG_NAME_LENGTH): String {
        if (rawName.length <= maxLength) return rawName
        val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
        iterator.setText(rawName)
        var lastSafeEnd = 0
        var next = iterator.next()
        while (next != BreakIterator.DONE && next <= maxLength) {
            lastSafeEnd = next
            next = iterator.next()
        }
        return if (lastSafeEnd > 0) rawName.substring(0, lastSafeEnd) else rawName.take(maxLength)
    }

    fun normalizeDisplayName(rawName: String): String? {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return null
        return truncateTagInput(trimmed, MAX_TAG_NAME_LENGTH).trim().ifEmpty { null }
    }

    fun normalizeKey(displayName: String): String =
        displayName.trim().lowercase(Locale.ROOT)

    fun combineTracksWithTags(
        tracks: List<TrackEntity>,
        tags: List<TrackTagEntity>,
        crossRefs: List<TrackTagCrossRef>
    ): List<TrackWithTags> {
        val tagsById = tags.associateBy { it.id }
        val tagIdsByTrackId = crossRefs.groupBy(
            keySelector = { it.trackId },
            valueTransform = { it.tagId }
        )
        return tracks.map { track ->
            val trackTags = tagIdsByTrackId[track.id]
                .orEmpty()
                .mapNotNull { tagsById[it] }
                .distinctBy { it.id }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            TrackWithTags(
                track = track,
                tags = trackTags
            )
        }
    }

    fun filterTracks(
        tracks: List<TrackWithTags>,
        filter: TrackFilter
    ): List<TrackWithTags> = when (filter) {
        TrackFilter.All -> tracks
        is TrackFilter.Tag -> tracks.filter { item ->
            item.tags.any { it.id == filter.tagId }
        }
        TrackFilter.Untagged -> tracks.filter { it.tags.isEmpty() }
    }

    fun resolveActiveFilter(
        current: TrackFilter,
        availableTags: List<TrackTagEntity>
    ): TrackFilter = when (current) {
        TrackFilter.All -> TrackFilter.All
        is TrackFilter.Tag -> if (availableTags.any { it.id == current.tagId }) {
            current
        } else {
            TrackFilter.All
        }
        TrackFilter.Untagged -> if (availableTags.isEmpty()) {
            TrackFilter.All
        } else {
            TrackFilter.Untagged
        }
    }

    fun hasUntaggedTracks(tracks: List<TrackWithTags>): Boolean =
        tracks.any { it.tags.isEmpty() }

    fun countTracksByTagId(tracks: List<TrackWithTags>): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        tracks.forEach { item ->
            item.tags.forEach { tag ->
                counts[tag.id] = (counts[tag.id] ?: 0) + 1
            }
        }
        return counts
    }
}
