package com.dhammameditate.data.repository

import java.util.Locale

object StorageUsageFormatter {
    private const val BYTES_PER_MB = 1_000_000L
    private const val BYTES_PER_GB = 1_000_000_000L
    private const val WHOLE_MB_THRESHOLD_BYTES = 9_950_000L
    private const val GB_THRESHOLD_BYTES = 999_500_000L

    fun formatBytes(bytes: Long): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        if (safeBytes == 0L) return "0 MB"
        if (safeBytes >= GB_THRESHOLD_BYTES) {
            val gb = safeBytes.toDouble() / BYTES_PER_GB.toDouble()
            return String.format(Locale.US, "%.1f GB", gb)
        }
        if (safeBytes >= WHOLE_MB_THRESHOLD_BYTES) {
            val mb = (safeBytes + BYTES_PER_MB / 2) / BYTES_PER_MB
            return String.format(Locale.US, "%d MB", mb)
        }
        val mb = (safeBytes.toDouble() / BYTES_PER_MB.toDouble()).coerceAtLeast(0.1)
        return String.format(Locale.US, "%.1f MB", mb)
    }
}
