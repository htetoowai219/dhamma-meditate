package com.dhammameditate.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class StorageUsageFormatterTest {

    @Test
    fun formatBytes_handlesZeroAndNegative() {
        assertEquals("0 MB", StorageUsageFormatter.formatBytes(0L))
        assertEquals("0 MB", StorageUsageFormatter.formatBytes(-500L))
    }

    @Test
    fun formatBytes_handlesSubMbAndSingleDigitMb() {
        assertEquals("0.1 MB", StorageUsageFormatter.formatBytes(1L))
        assertEquals("0.1 MB", StorageUsageFormatter.formatBytes(50_000L))
        assertEquals("0.5 MB", StorageUsageFormatter.formatBytes(500_000L))
        assertEquals("1.0 MB", StorageUsageFormatter.formatBytes(1_000_000L))
        assertEquals("9.4 MB", StorageUsageFormatter.formatBytes(9_400_000L))
        assertEquals("9.9 MB", StorageUsageFormatter.formatBytes(9_940_000L))
    }

    @Test
    fun formatBytes_handlesRoundingBoundariesCleanly() {
        assertEquals("10 MB", StorageUsageFormatter.formatBytes(9_950_000L))
        assertEquals("10 MB", StorageUsageFormatter.formatBytes(9_999_999L))
        assertEquals("999 MB", StorageUsageFormatter.formatBytes(999_400_000L))
        assertEquals("1.0 GB", StorageUsageFormatter.formatBytes(999_500_000L))
        assertEquals("1.0 GB", StorageUsageFormatter.formatBytes(999_600_000L))
    }

    @Test
    fun formatBytes_handlesTenTo999MbAsWholeMegabytes() {
        assertEquals("10 MB", StorageUsageFormatter.formatBytes(10_000_000L))
        assertEquals("412 MB", StorageUsageFormatter.formatBytes(412_400_000L))
        assertEquals("413 MB", StorageUsageFormatter.formatBytes(412_600_000L))
    }

    @Test
    fun formatBytes_handlesGigabytesWithOneDecimal() {
        assertEquals("1.0 GB", StorageUsageFormatter.formatBytes(1_000_000_000L))
        assertEquals("1.2 GB", StorageUsageFormatter.formatBytes(1_240_000_000L))
        assertEquals("2.5 GB", StorageUsageFormatter.formatBytes(2_500_000_000L))
    }

    @Test
    fun formatBytes_alwaysUsesWesternNumeralsUnderBurmeseLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale("my", "MM"))
            assertEquals("4.5 MB", StorageUsageFormatter.formatBytes(4_500_000L))
            assertEquals("412 MB", StorageUsageFormatter.formatBytes(412_000_000L))
            assertEquals("1.3 GB", StorageUsageFormatter.formatBytes(1_300_000_000L))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
