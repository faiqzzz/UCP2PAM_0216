package com.example.ternakku.data.remote.dto.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Pembungkus (envelope) generik response endpoint `/api/v1/hewan`.
 *
 * [data] bernilai opsional (`null`) karena endpoint `DELETE /api/v1/hewan/{id}`
 * hanya mengembalikan `{ "success": true, "message": "Data hewan berhasil dihapus" }`.
 */
@Serializable
data class ApiResponseDto<T>(
    @SerialName("success") val success: Boolean = true,
    @SerialName("message") val message: String = "",
    @SerialName("data") val data: T? = null
)

/**
 * Response JSON dari endpoint root `GET /health`.
 */
@Serializable
data class HealthResponseDto(
    @SerialName("status") val status: String,
    @SerialName("message") val message: String,
    @SerialName("timestamp") val timestamp: String? = null,
    @SerialName("database") val database: String? = null
)
