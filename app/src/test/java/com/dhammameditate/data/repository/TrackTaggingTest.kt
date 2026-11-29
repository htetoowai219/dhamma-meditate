package com.dhammameditate.data.repository

import com.dhammameditate.data.local.TrackEntity
import com.dhammameditate.data.local.TrackTagCrossRef
import com.dhammameditate.data.local.TrackTagEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackTaggingTest {

    private fun sampleTrack(id: String, title: String = "Track $id") = TrackEntity(
        id = id,
        title = title,
        localFileName = "$id.mp3",
        mimeType = "audio/mpeg",
        durationMs = 600_000L,
        createdAtEpochMs = 1_000L
    )

    private fun sampleTag(id: String, name: String) = TrackTagEntity(
        id = id,
        name = name,
        normalizedName = TrackTagging.normalizeKey(name),
        createdAtEpochMs = 1_000L
    )

    @Test
    fun normalizeDisplayName_trimsAndCapsAtMaxLength() {
        assertNull(TrackTagging.normalizeDisplayName("   "))
        assertEquals("Sayadaw A", TrackTagging.normalizeDisplayName("  Sayadaw A  "))
        val longName = "a".repeat(TrackTagging.MAX_TAG_NAME_LENGTH + 15)
        assertEquals(TrackTagging.MAX_TAG_NAME_LENGTH, TrackTagging.normalizeDisplayName(longName)?.length)
    }

    @Test
    fun normalizeKey_isCaseInsensitiveAndTrimmed() {
        assertEquals("sayadaw a", TrackTagging.normalizeKey("  Sayadaw A "))
        assertEquals(TrackTagging.normalizeKey("MAIN"), TrackTagging.normalizeKey("main"))
    }

    @Test
    fun combineTracksWithTags_sortsTagsAlphabeticallyAndIgnoresOrphanedRefs() {
        val t1 = sampleTrack("t1")
        val t2 = sampleTrack("t2")
        val tagZ = sampleTag("tagZ", "Zen")
        val tagA = sampleTag("tagA", "alpha")
        val tagM = sampleTag("tagM", "Main")

        val combined = TrackTagging.combineTracksWithTags(
            tracks = listOf(t1, t2),
            tags = listOf(tagZ, tagA, tagM),
            crossRefs = listOf(
                TrackTagCrossRef("t1", "tagZ"),
                TrackTagCrossRef("t1", "tagA"),
                TrackTagCrossRef("t1", "tagM"),
                TrackTagCrossRef("t1", "missing_tag")
            )
        )

        assertEquals(listOf("alpha", "Main", "Zen"), combined[0].tags.map { it.name })
        assertTrue(combined[1].tags.isEmpty())
    }

    @Test
    fun filterTracks_handlesAllMultiTagAndUntagged() {
        val tagA = sampleTag("tagA", "Sayadaw A")
        val tagB = sampleTag("tagB", "Main")
        val t1 = TrackWithTags(sampleTrack("t1"), listOf(tagA, tagB))
        val t2 = TrackWithTags(sampleTrack("t2"), listOf(tagB))
        val t3 = TrackWithTags(sampleTrack("t3"), emptyList())
        val items = listOf(t1, t2, t3)

        assertEquals(listOf("t1", "t2", "t3"), TrackTagging.filterTracks(items, TrackFilter.All).map { it.track.id })
        assertEquals(listOf("t1"), TrackTagging.filterTracks(items, TrackFilter.Tag("tagA")).map { it.track.id })
        assertEquals(listOf("t1", "t2"), TrackTagging.filterTracks(items, TrackFilter.Tag("tagB")).map { it.track.id })
        assertEquals(listOf("t3"), TrackTagging.filterTracks(items, TrackFilter.Untagged).map { it.track.id })
        assertTrue(TrackTagging.hasUntaggedTracks(items))
        assertFalse(TrackTagging.hasUntaggedTracks(listOf(t1, t2)))
    }

    @Test
    fun resolveActiveFilter_fallsBackToAllWhenTagDeletedOrNoTagsExist() {
        val tagA = sampleTag("tagA", "Sayadaw A")

        assertEquals(
            TrackFilter.Tag("tagA"),
            TrackTagging.resolveActiveFilter(TrackFilter.Tag("tagA"), listOf(tagA))
        )
        assertEquals(
            TrackFilter.All,
            TrackTagging.resolveActiveFilter(TrackFilter.Tag("deleted"), listOf(tagA))
        )
        assertEquals(
            TrackFilter.Untagged,
            TrackTagging.resolveActiveFilter(TrackFilter.Untagged, listOf(tagA))
        )
        assertEquals(
            TrackFilter.All,
            TrackTagging.resolveActiveFilter(TrackFilter.Untagged, emptyList())
        )
    }

    @Test
    fun countTracksByTagId_countsMultiTagMembershipsAccurately() {
        val tagA = sampleTag("tagA", "Sayadaw A")
        val tagB = sampleTag("tagB", "Main")
        val items = listOf(
            TrackWithTags(sampleTrack("t1"), listOf(tagA, tagB)),
            TrackWithTags(sampleTrack("t2"), listOf(tagB)),
            TrackWithTags(sampleTrack("t3"), emptyList())
        )

        val counts = TrackTagging.countTracksByTagId(items)
        assertEquals(1, counts["tagA"])
        assertEquals(2, counts["tagB"])
    }
}
