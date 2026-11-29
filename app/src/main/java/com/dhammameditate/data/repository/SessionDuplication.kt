package com.dhammameditate.data.repository

object SessionDuplication {
    private const val FALLBACK_BASE_NAME = "Session"

    fun buildCopyName(
        originalName: String,
        existingNames: Collection<String>
    ): String {
        val baseName = originalName.trim().ifEmpty { FALLBACK_BASE_NAME }
        val normalizedExisting = existingNames.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        val firstCandidate = "$baseName (Copy)"
        if (firstCandidate !in normalizedExisting) {
            return firstCandidate
        }

        var suffix = 2
        while (true) {
            val candidate = "$baseName (Copy $suffix)"
            if (candidate !in normalizedExisting) {
                return candidate
            }
            suffix++
        }
    }
}
