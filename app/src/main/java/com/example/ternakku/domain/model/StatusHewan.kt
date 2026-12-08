package com.example.ternakku.domain.model

/**
 * Enum domain yang merepresentasikan nilai kolom ENUM('tersedia', 'terjual')
 * pada model backend Hewan.
 */
enum class StatusHewan(
    val apiValue: String,
    val displayLabel: String
) {
    TERSEDIA(apiValue = "tersedia", displayLabel = "Tersedia"),
    TERJUAL(apiValue = "terjual", displayLabel = "Terjual");

    companion object {
        /**
         * Memetakan nilai string API secara ketat ke [StatusHewan].
         * Hanya menerima "tersedia" atau "terjual" (setelah trim whitespace).
         */
        fun fromApiValue(rawValue: String?): StatusHewan? {
            val normalized = rawValue?.trim() ?: return null
            return entries.firstOrNull { it.apiValue == normalized }
        }
    }
}
