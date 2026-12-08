package com.example.ternakku.ui.screen.hewan.components

import com.example.ternakku.domain.util.DateUtils

/**
 * Utilitas pemformatan tampilan harga dan tanggal untuk layar fitur Hewan.
 */
object HewanFormatters {

    private val INDONESIAN_MONTHS = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    /**
     * Memformat nilai integer harga menjadi format Rupiah Indonesia (mis. `Rp 25.000.000`).
     */
    fun formatRupiah(harga: Int): String {
        val isNegative = harga < 0
        val digits = kotlin.math.abs(harga.toLong()).toString()
        val grouped = buildString {
            val len = digits.length
            for (i in digits.indices) {
                if (i > 0 && (len - i) % 3 == 0) {
                    append('.')
                }
                append(digits[i])
            }
        }
        return if (isNegative) "-Rp $grouped" else "Rp $grouped"
    }

    /**
     * Memformat tanggal ISO `yyyy-MM-dd` menjadi tampilan ringkas (mis. `15 Mei 2023`).
     * Jika null atau kosong, mengembalikan fallback `"Belum diisi"`.
     */
    fun formatDisplayDate(isoDate: String?): String {
        if (isoDate.isNullOrBlank()) return "Belum diisi"
        val parsed = DateUtils.parseIsoDate(isoDate) ?: return isoDate
        val monthName = INDONESIAN_MONTHS[parsed.monthValue - 1]
        return "${parsed.dayOfMonth} $monthName ${parsed.year}"
    }
}
