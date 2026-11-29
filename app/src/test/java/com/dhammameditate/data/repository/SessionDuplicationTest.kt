package com.dhammameditate.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionDuplicationTest {

    @Test
    fun `first duplicate appends Copy suffix`() {
        val result = SessionDuplication.buildCopyName(
            originalName = "Morning Sit",
            existingNames = listOf("Morning Sit", "Evening Sit")
        )
        assertEquals("Morning Sit (Copy)", result)
    }

    @Test
    fun `repeated duplicates increment numeric copy suffix deterministically`() {
        val existing = listOf(
            "Morning Sit",
            "Morning Sit (Copy)",
            "Morning Sit (Copy 2)"
        )
        val result = SessionDuplication.buildCopyName(
            originalName = "Morning Sit",
            existingNames = existing
        )
        assertEquals("Morning Sit (Copy 3)", result)
    }

    @Test
    fun `duplicate fills lowest available copy gap`() {
        val existing = listOf(
            "Morning Sit",
            "Morning Sit (Copy)",
            "Morning Sit (Copy 3)"
        )
        val result = SessionDuplication.buildCopyName(
            originalName = "Morning Sit",
            existingNames = existing
        )
        assertEquals("Morning Sit (Copy 2)", result)
    }

    @Test
    fun `duplicate handles Burmese Unicode names cleanly`() {
        val existing = listOf("မနက်ပိုင်း တရားထိုင်ခြင်း", "မနက်ပိုင်း တရားထိုင်ခြင်း (Copy)")
        val result = SessionDuplication.buildCopyName(
            originalName = "မနက်ပိုင်း တရားထိုင်ခြင်း",
            existingNames = existing
        )
        assertEquals("မနက်ပိုင်း တရားထိုင်ခြင်း (Copy 2)", result)
    }

    @Test
    fun `duplicate trims surrounding whitespace and handles blank names safely`() {
        val trimmed = SessionDuplication.buildCopyName(
            originalName = "  Evening Sit  ",
            existingNames = listOf("  Evening Sit (Copy)  ")
        )
        assertEquals("Evening Sit (Copy 2)", trimmed)

        val fallback = SessionDuplication.buildCopyName(
            originalName = "   ",
            existingNames = emptyList()
        )
        assertEquals("Session (Copy)", fallback)
    }
}
