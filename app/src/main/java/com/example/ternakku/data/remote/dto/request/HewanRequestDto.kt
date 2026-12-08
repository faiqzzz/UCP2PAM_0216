package com.example.ternakku.data.remote.dto.request

import com.example.ternakku.domain.validation.ValidatedHewanData
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Payload JSON request untuk `POST /api/v1/hewan` dan `PUT /api/v1/hewan/{id}`.
 *
 * Catatan kontrak API:
 * - [tanggalLahir] dipetakan ke field JSON `tanggal_lahir` (format `yyyy-MM-dd` atau `null`).
 * - [harga] bertipe `Int`.
 * - [status] bernilai `"tersedia"` atau `"terjual"`.
 */
@Serializable
data class HewanRequestDto(
    @SerialName("nama") val nama: String,
    @SerialName("jenis") val jenis: String,
    @SerialName("tanggal_lahir") val tanggalLahir: String?,
    @SerialName("harga") val harga: Int,
    @SerialName("status") val status: String
)

fun ValidatedHewanData.toRequestDto(): HewanRequestDto = HewanRequestDto(
    nama = nama,
    jenis = jenis,
    tanggalLahir = tanggalLahir,
    harga = harga,
    status = status.apiValue
)
