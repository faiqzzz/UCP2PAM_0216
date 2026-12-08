package com.example.ternakku.domain.model

/**
 * Domain model untuk akun pengguna sesuai respons API Auth (/api/v1/auth).
 *
 * Catatan kontrak backend:
 * - [id] berupa UUID v4 (String).
 * - [email], [createdAt], dan [updatedAt] tersedia pada respons Register,
 *   namun tidak disertakan pada objek `user` di respons Login.
 * - Tidak menyimpan password maupun JWT token demi keamanan domain layer.
 */
data class Account(
    val id: String,
    val username: String,
    val email: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
)
