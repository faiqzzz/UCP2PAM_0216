package com.example.ternakku.data.remote.dto.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Item error validasi dari `express-validator` pada backend (`errors[]`).
 *
 * KEAMANAN KRITIS:
 * Field `value` dari backend SENGAJA TIDAK DIDEKLARASIKAN di class ini
 * (otomatis diabaikan melalui `ignoreUnknownKeys = true`) karena backend dapat
 * memantulkan input sensitif seperti plaintext password yang gagal validasi.
 */
@Serializable
data class ValidationFieldErrorDto(
    @SerialName("msg") val msg: String? = null,
    @SerialName("path") val path: String? = null,
    @SerialName("type") val type: String? = null,
    @SerialName("location") val location: String? = null
)

/**
 * DTO terpadu untuk mem-parsing berbagai variasi error JSON dari backend:
 * 1. `{ "message": "..." }` (Auth 400/401, Middleware JWT 401/403)
 * 2. `{ "success": false, "message": "..." }` (Hewan 400/404/500)
 * 3. `{ "success": false, "errors": [ { "msg": "...", "path": "..." } ] }` (Register validation 400)
 */
@Serializable
data class ApiErrorResponseDto(
    @SerialName("success") val success: Boolean? = null,
    @SerialName("message") val message: String? = null,
    @SerialName("errors") val errors: List<ValidationFieldErrorDto>? = null
)
