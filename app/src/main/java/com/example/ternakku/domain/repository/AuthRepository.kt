package com.example.ternakku.domain.repository

import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Account
import kotlinx.coroutines.flow.Flow

/**
 * Abstraksi repository untuk operasi autentikasi (`/api/v1/auth`)
 * dan pengelolaan sesi pengguna lokal.
 */
interface AuthRepository {

    val tokenFlow: Flow<String?>

    val currentAccountFlow: Flow<Account?>

    suspend fun register(
        username: String,
        email: String,
        password: String
    ): ApiResult<Account>

    suspend fun login(
        email: String,
        password: String
    ): ApiResult<Account>

    suspend fun logout(): ApiResult<Unit>

    suspend fun hasActiveSession(): Boolean
}
