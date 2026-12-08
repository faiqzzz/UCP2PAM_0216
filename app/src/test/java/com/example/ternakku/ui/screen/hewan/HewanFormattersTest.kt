package com.example.ternakku.ui.screen.hewan

import com.example.ternakku.ui.screen.hewan.components.HewanFormatters
import org.junit.Assert.assertEquals
import org.junit.Test

class HewanFormattersTest {

    @Test
    fun formatRupiah_formatsThousandsWithDots() {
        assertEquals("Rp 0", HewanFormatters.formatRupiah(0))
        assertEquals("Rp 500", HewanFormatters.formatRupiah(500))
        assertEquals("Rp 4.500.000", HewanFormatters.formatRupiah(4_500_000))
        assertEquals("Rp 25.000.000", HewanFormatters.formatRupiah(25_000_000))
    }

    @Test
    fun formatDisplayDate_formatsValidIsoDateAndFallbacksGracefully() {
        assertEquals("15 Mei 2023", HewanFormatters.formatDisplayDate("2023-05-15"))
        assertEquals("1 Jan 2024", HewanFormatters.formatDisplayDate("2024-01-01"))
        assertEquals("Belum diisi", HewanFormatters.formatDisplayDate(null))
        assertEquals("Belum diisi", HewanFormatters.formatDisplayDate("   "))
        assertEquals("invalid-date", HewanFormatters.formatDisplayDate("invalid-date"))
    }
}
