package com.example.ternakku.data.remote.dto.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Response JSON sukses (`201 Created`) dari `POST /api/v1/auth/register`.
 * Endpoint auth tidak menggunakan properti envelope `success`.
 */
@Serializable
data class RegisterResponseDto(
    @SerialName("message") val message: String,
    @SerialName("data") val data: AccountDto
)

/**
 * Response JSON sukses (`200 OK`) dari `POST /api/v1/auth/login`.
 * Properti [token] dan [user] berada langsung pada root JSON.
 */
@Serializable
data class LoginResponseDto(
    @SerialName("message") val message: String,
    @SerialName("token") val token: String,
    @SerialName("user") val user: AccountDto
)
