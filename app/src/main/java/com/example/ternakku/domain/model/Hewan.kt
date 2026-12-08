package com.example.ternakku.domain.model

/**
 * Domain model untuk entitas katalog hewan ternak (/api/v1/hewan).
 *
 * Catatan kontrak backend:
 * - [id] berupa Int (auto-increment primary key).
 * - [tanggalLahir] opsional (nullable) dengan format ISO "yyyy-MM-dd".
 * - [harga] berupa bilangan bulat Int (> 0).
 * - [status] terbatas pada [StatusHewan.TERSEDIA] atau [StatusHewan.TERJUAL].
 */
data class Hewan(
    val id: Int,
    val nama: String,
    val jenis: String,
    val tanggalLahir: String?,
    val harga: Int,
    val status: StatusHewan,
    val createdAt: String? = null,
    val updatedAt: String? = null
)
