package com.example.ternakku.data.remote.dto.response

import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTO item katalog hewan ternak dari endpoint `/api/v1/hewan`.
 */
@Serializable
data class HewanDto(
    @SerialName("id") val id: Int,
    @SerialName("nama") val nama: String,
    @SerialName("jenis") val jenis: String,
    @SerialName("tanggal_lahir") val tanggalLahir: String? = null,
    @SerialName("harga") val harga: Int,
    @SerialName("status") val status: String? = StatusHewan.TERSEDIA.apiValue,
    @SerialName("createdAt") val createdAt: String? = null,
    @SerialName("updatedAt") val updatedAt: String? = null
) {
    fun toDomain(): Hewan = Hewan(
        id = id,
        nama = nama,
        jenis = jenis,
        tanggalLahir = tanggalLahir,
        harga = harga,
        status = StatusHewan.fromApiValue(status) ?: StatusHewan.TERSEDIA,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
