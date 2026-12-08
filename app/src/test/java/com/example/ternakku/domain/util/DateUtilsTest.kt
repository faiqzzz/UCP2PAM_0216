package com.example.ternakku.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DateUtilsTest {

    @Test
    fun parseIsoDate_validDate_returnsLocalDate() {
        val parsed = DateUtils.parseIsoDate("2024-01-15")
        assertNotNull(parsed)
        assertEquals(LocalDate.of(2024, 1, 15), parsed)
    }

    @Test
    fun parseIsoDate_validLeapYearDate_returnsLocalDate() {
        val parsed = DateUtils.parseIsoDate("2024-02-29")
        assertEquals(LocalDate.of(2024, 2, 29), parsed)
    }

    @Test
    fun parseIsoDate_validDateWithSurroundingWhitespace_trimsAndParses() {
        val parsed = DateUtils.parseIsoDate("  2026-12-08  ")
        assertEquals(LocalDate.of(2026, 12, 8), parsed)
    }

    @Test
    fun formatIsoDate_validLocalDate_formatsAsYyyyMmDd() {
        val date = LocalDate.of(2024, 3, 7)
        assertEquals("2024-03-07", DateUtils.formatIsoDate(date))
    }

    @Test
    fun formatIsoDate_nullInput_returnsNull() {
        assertNull(DateUtils.formatIsoDate(null))
    }

    @Test
    fun parseIsoDate_nullEmptyOrWhitespace_returnsNullSafely() {
        assertNull(DateUtils.parseIsoDate(null))
        assertNull(DateUtils.parseIsoDate(""))
        assertNull(DateUtils.parseIsoDate("   "))
        assertFalse(DateUtils.isValidIsoDate(null))
        assertFalse(DateUtils.isValidIsoDate(""))
        assertFalse(DateUtils.isValidIsoDate("   "))
    }

    @Test
    fun parseIsoDate_invalidCalendarDates_returnsNullWithoutCrash() {
        // 2023 bukan tahun kabisat
        assertNull(DateUtils.parseIsoDate("2023-02-29"))
        // Tanggal mustahil di kalender
        assertNull(DateUtils.parseIsoDate("2024-02-30"))
        assertNull(DateUtils.parseIsoDate("2024-04-31"))
        assertNull(DateUtils.parseIsoDate("2024-13-01"))
        assertNull(DateUtils.parseIsoDate("2024-00-10"))
        assertNull(DateUtils.parseIsoDate("2024-01-00"))
        assertNull(DateUtils.parseIsoDate("bukan-tanggal"))
    }

    @Test
    fun parseIsoDate_nonConformingFormats_returnsNull() {
        assertNull(DateUtils.parseIsoDate("15-01-2024"))
        assertNull(DateUtils.parseIsoDate("01/15/2024"))
        assertNull(DateUtils.parseIsoDate("2024/01/15"))
        assertNull(DateUtils.parseIsoDate("2024-1-5"))
        assertNull(DateUtils.parseIsoDate("2024-01-5"))
        assertNull(DateUtils.parseIsoDate("24-01-15"))
        assertNull(DateUtils.parseIsoDate("2024-01-15T00:00:00Z"))
    }

    @Test
    fun utcMillisConversion_roundTripPreservesExactIsoDate() {
        val original = "2024-01-15"
        val millis = DateUtils.isoDateToUtcMillis(original)
        assertNotNull(millis)
        assertEquals(original, DateUtils.utcMillisToIsoDate(millis))
        assertNull(DateUtils.utcMillisToIsoDate(null))
        assertNull(DateUtils.isoDateToUtcMillis("invalid-date"))
    }
}
