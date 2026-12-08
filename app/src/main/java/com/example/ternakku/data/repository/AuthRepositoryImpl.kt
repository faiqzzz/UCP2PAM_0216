package com.example.ternakku.data.repository

import com.example.ternakku.data.local.SessionManager
import com.example.ternakku.data.mapper.DataMappers
import com.example.ternakku.data.remote.ApiErrorParser
import com.example.ternakku.data.remote.api.AuthApiService
import com.example.ternakku.data.remote.dto.request.LoginRequestDto
import com.example.ternakku.data.remote.dto.request.RegisterRequestDto
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Account
import com.example.ternakku.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException

/**
 * Implementasi [AuthRepository] yang menghubungkan [AuthApiService] dengan [SessionManager].
 *
 * Aturan konsistensi sesi:
 * - Registrasi tidak menerbitkan token dan tidak mengubah sesi lokal.
 * - Login yang berhasil menyimpan token dan profil [Account] secara atomik di [SessionManager].
 * - Login yang gagal (mis. HTTP 401 kredensial salah atau error jaringan) TIDAK pernah
 *   menghapus atau memodifikasi sesi valid yang mungkin sudah tersimpan sebelumnya.
 */
class AuthRepositoryImpl(
    private val authApiService: AuthApiService,
    private val sessionManager: SessionManager,
    private val apiErrorParser: ApiErrorParser,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AuthRepository {

    override val tokenFlow: Flow<String?>
        get() = sessionManager.tokenFlow

    override val currentAccountFlow: Flow<Account?>
        get() = sessionManager.accountFlow

    override suspend fun register(
        username: String,
        email: String,
        password: String
    ): ApiResult<Account> = executeAuthCall(
        call = {
            authApiService.register(
                RegisterRequestDto(
                    username = username.trim(),
                    email = email.trim(),
                    password = password
                )
            )
        },
        onSuccess = { body, httpCode ->
            val account = DataMappers.toDomain(body.data)
            if (account.id.isEmpty() || account.username.isEmpty()) {
                ApiResult.Error(
                    message = "Respons registrasi dari server tidak lengkap.",
                    httpCode = httpCode,
                    isUnauthorized = false
                )
            } else {
                ApiResult.Success(
                    data = account,
                    message = body.message.trim().takeIf { it.isNotEmpty() }
                )
            }
        }
    )

    override suspend fun login(
        email: String,
        password: String
    ): ApiResult<Account> = executeAuthCall(
        call = {
            authApiService.login(
                LoginRequestDto(
                    email = email.trim(),
                    password = password
                )
            )
        },
        onSuccess = { body, httpCode ->
            val token = body.token.trim()
            val account = DataMappers.toDomain(body.user)
            if (token.isEmpty() || account.id.isEmpty() || account.username.isEmpty()) {
                ApiResult.Error(
                    message = "Respons autentikasi dari server tidak lengkap.",
                    httpCode = httpCode,
                    isUnauthorized = false
                )
            } else {
                sessionManager.saveSession(token = token, account = account)
                ApiResult.Success(
                    data = account,
                    message = body.message.trim().takeIf { it.isNotEmpty() }
                )
            }
        }
    )

    override suspend fun logout(): ApiResult<Unit> = withContext(ioDispatcher) {
        try {
            sessionManager.clearToken()
            ApiResult.Success(data = Unit, message = "Logout berhasil")
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            val parsed = apiErrorParser.parseException(exception)
            ApiResult.Error(
                message = parsed.message,
                httpCode = parsed.httpCode,
                isUnauthorized = false
            )
        }
    }

    override suspend fun hasActiveSession(): Boolean = withContext(ioDispatcher) {
        !sessionManager.awaitInitialization().isNullOrBlank()
    }

    private suspend fun <Dto, Domain> executeAuthCall(
        call: suspend () -> Response<Dto>,
        onSuccess: suspend (Dto, Int) -> ApiResult<Domain>
    ): ApiResult<Domain> = withContext(ioDispatcher) {
        try {
            val response = call()
            if (response.isSuccessful) {
                val body = response.body()
                if (body == null) {
                    ApiResult.Error(
                        message = "Respons server kosong atau tidak valid.",
                        httpCode = response.code(),
                        isUnauthorized = false
                    )
                } else {
                    onSuccess(body, response.code())
                }
            } else {
                val rawErrorBody = readErrorBodySafely(response)
                val parsed = apiErrorParser.parseHttpError(
                    httpCode = response.code(),
                    rawErrorBody = rawErrorBody,
                    isAuthEndpoint = true
                )
                ApiResult.Error(
                    message = parsed.message,
                    httpCode = parsed.httpCode,
                    isUnauthorized = false
                )
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            val parsed = apiErrorParser.parseException(exception)
            ApiResult.Error(
                message = parsed.message,
                httpCode = parsed.httpCode,
                isUnauthorized = false
            )
        }
    }

    private fun readErrorBodySafely(response: Response<*>): String? {
        return try {
            response.errorBody()?.string()
        } catch (_: IOException) {
            null
        }
    }
}
