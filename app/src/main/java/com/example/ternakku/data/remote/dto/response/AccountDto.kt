package com.example.ternakku.data.remote.dto.response

import com.example.ternakku.domain.model.Account
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTO representasi objek user pada response Register (`data`) dan Login (`user`).
 *
 * - [id] berupa UUID String.
 * - [email], [createdAt], dan [updatedAt] hadir pada response Register, namun tidak ada pada response Login.
 * - Tidak menyimpan password maupun JWT token.
 */
@Serializable
data class AccountDto(
    @SerialName("id") val id: String,
    @SerialName("username") val username: String,
    @SerialName("email") val email: String? = null,
    @SerialName("createdAt") val createdAt: String? = null,
    @SerialName("updatedAt") val updatedAt: String? = null
) {
    fun toDomain(): Account = Account(
        id = id,
        username = username,
        email = email,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}
