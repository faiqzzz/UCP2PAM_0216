package com.example.ternakku.domain.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

/**
 * Utilitas parsing, validasi, dan formatting tanggal berformat API `yyyy-MM-dd`.
 *
 * Menggunakan `java.time.LocalDate` yang kompatibel dengan `minSdk 24`
 * melalui Core Library Desugaring.
 */
object DateUtils {

    const val API_DATE_PATTERN: String = "yyyy-MM-dd"

    private val STRICT_PATTERN_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    /**
     * Menggunakan `uuuu-MM-dd` dengan [ResolverStyle.STRICT] agar tanggal tidak valid
     * di kalender (misalnya `2023-02-29` atau `2024-02-30`) ditolak secara akurat.
     */
    private val STRICT_ISO_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("uuuu-MM-dd", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT)

    /**
     * Mem-parsing string tanggal format `yyyy-MM-dd` menjadi [LocalDate].
     * Mengembalikan `null` secara aman jika input `null`, kosong/whitespace,
     * tidak sesuai pola 4-2-2 digit, atau merupakan tanggal kalender tidak valid.
     */
    fun parseIsoDate(rawDate: String?): LocalDate? {
        val trimmed = rawDate?.trim() ?: return null
        if (trimmed.isEmpty() || !STRICT_PATTERN_REGEX.matches(trimmed)) {
            return null
        }
        return try {
            LocalDate.parse(trimmed, STRICT_ISO_FORMATTER)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /**
     * Memformat objek [LocalDate] menjadi string `yyyy-MM-dd`.
     * Mengembalikan `null` jika [date] bernilai `null`.
     */
    fun formatIsoDate(date: LocalDate?): String? {
        return date?.format(STRICT_ISO_FORMATTER)
    }

    /**
     * Memeriksa apakah [rawDate] merupakan tanggal valid berformat `yyyy-MM-dd`.
     */
    fun isValidIsoDate(rawDate: String?): Boolean {
        return parseIsoDate(rawDate) != null
    }

    /**
     * Mengonversi epoch milliseconds UTC (misalnya dari Material 3 DatePicker)
     * menjadi string `yyyy-MM-dd` tanpa pergeseran zona waktu lokal.
     */
    fun utcMillisToIsoDate(utcMillis: Long?): String? {
        if (utcMillis == null) return null
        return try {
            val localDate = Instant.ofEpochMilli(utcMillis)
                .atZone(ZoneOffset.UTC)
                .toLocalDate()
            formatIsoDate(localDate)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Mengonversi string `yyyy-MM-dd` menjadi epoch milliseconds UTC pada pukul 00:00:00Z.
     * Mengembalikan `null` jika input `null` atau tidak valid.
     */
    fun isoDateToUtcMillis(rawDate: String?): Long? {
        val localDate = parseIsoDate(rawDate) ?: return null
        return try {
            localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }
}
