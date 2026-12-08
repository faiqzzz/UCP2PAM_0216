package com.example.ternakku.data.repository

import com.example.ternakku.data.local.SessionManager
import com.example.ternakku.data.mapper.DataMappers
import com.example.ternakku.data.remote.ApiErrorParser
import com.example.ternakku.data.remote.api.HewanApiService
import com.example.ternakku.data.remote.dto.response.ApiResponseDto
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.repository.HewanRepository
import com.example.ternakku.domain.validation.ValidatedHewanData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException

/**
 * Implementasi [HewanRepository] yang mengelola seluruh operasi CRUD terproteksi JWT
 * pada endpoint `/api/v1/hewan`.
 *
 * Jaminan integrasi sesi & konsistensi data:
 * - Selalu menunggu [SessionManager.awaitInitialization] sebelum melakukan HTTP request
 *   agar `AuthInterceptor` tidak mengirim request terproteksi tanpa token.
 * - Membersihkan sesi lokal hanya ketika [ApiErrorParser] menandai `isSessionExpired == true`
 *   (HTTP 401 atau HTTP 403 token tidak valid/kadaluarsa sesuai `auth.middleware.js`).
 * - Tidak pernah mengarang data jika field `data` yang diharapkan tidak tersedia pada respons.
 */
class HewanRepositoryImpl(
    private val hewanApiService: HewanApiService,
    private val sessionManager: SessionManager,
    private val apiErrorParser: ApiErrorParser,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : HewanRepository {

    override suspend fun getAllHewan(): ApiResult<List<Hewan>> = executeProtected(
        call = { hewanApiService.getAllHewan() },
        onSuccess = { body, httpCode ->
            if (!body.success) {
                ApiResult.Error(
                    message = body.message.trim().ifEmpty { "Gagal mengambil daftar hewan." },
                    httpCode = httpCode,
                    isUnauthorized = false
                )
            } else {
                val items = body.data
                if (items == null) {
                    ApiResult.Error(
                        message = "Data daftar hewan dari server tidak tersedia.",
                        httpCode = httpCode,
                        isUnauthorized = false
                    )
                } else {
                    ApiResult.Success(
                        data = items.map(DataMappers::toDomain),
                        message = body.message.trim().takeIf { it.isNotEmpty() }
                    )
                }
            }
        }
    )

    override suspend fun getHewanById(id: Int): ApiResult<Hewan> = executeProtected(
        call = { hewanApiService.getHewanById(id) },
        onSuccess = { body, httpCode ->
            mapSingleHewanResponse(body = body, httpCode = httpCode, defaultError = "Gagal mengambil detail hewan.")
        }
    )

    override suspend fun createHewan(input: ValidatedHewanData): ApiResult<Hewan> = executeProtected(
        call = { hewanApiService.createHewan(DataMappers.toRequestDto(input)) },
        onSuccess = { body, httpCode ->
            mapSingleHewanResponse(body = body, httpCode = httpCode, defaultError = "Gagal menambahkan data hewan.")
        }
    )

    override suspend fun updateHewan(id: Int, input: ValidatedHewanData): ApiResult<Hewan> = executeProtected(
        call = { hewanApiService.updateHewan(id, DataMappers.toRequestDto(input)) },
        onSuccess = { body, httpCode ->
            mapSingleHewanResponse(body = body, httpCode = httpCode, defaultError = "Gagal memperbarui data hewan.")
        }
    )

    override suspend fun deleteHewan(id: Int): ApiResult<Unit> = executeProtected(
        call = { hewanApiService.deleteHewan(id) },
        onSuccess = { body, httpCode ->
            if (!body.success) {
                ApiResult.Error(
                    message = body.message.trim().ifEmpty { "Gagal menghapus data hewan." },
                    httpCode = httpCode,
                    isUnauthorized = false
                )
            } else {
                ApiResult.Success(
                    data = Unit,
                    message = body.message.trim().ifEmpty { "Data hewan berhasil dihapus" }
                )
            }
        }
    )

    override fun observeAllHewan(): Flow<ApiResult<List<Hewan>>> = flow {
        emit(ApiResult.Loading)
        emit(getAllHewan())
    }

    override fun observeHewanById(id: Int): Flow<ApiResult<Hewan>> = flow {
        emit(ApiResult.Loading)
        emit(getHewanById(id))
    }

    private fun mapSingleHewanResponse(
        body: ApiResponseDto<com.example.ternakku.data.remote.dto.response.HewanDto>,
        httpCode: Int,
        defaultError: String
    ): ApiResult<Hewan> {
        if (!body.success) {
            return ApiResult.Error(
                message = body.message.trim().ifEmpty { defaultError },
                httpCode = httpCode,
                isUnauthorized = false
            )
        }
        val dto = body.data
            ?: return ApiResult.Error(
                message = "Data hewan dari server tidak lengkap.",
                httpCode = httpCode,
                isUnauthorized = false
            )

        return ApiResult.Success(
            data = DataMappers.toDomain(dto),
            message = body.message.trim().takeIf { it.isNotEmpty() }
        )
    }

    private suspend fun <Dto, Domain> executeProtected(
        call: suspend () -> Response<Dto>,
        onSuccess: (Dto, Int) -> ApiResult<Domain>
    ): ApiResult<Domain> = withContext(ioDispatcher) {
        try {
            val activeToken = sessionManager.awaitInitialization()
            if (activeToken.isNullOrBlank()) {
                return@withContext ApiResult.Error(
                    message = "Sesi tidak terautentikasi. Silakan login kembali.",
                    httpCode = 401,
                    isUnauthorized = true
                )
            }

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
                    isAuthEndpoint = false
                )

                if (parsed.isSessionExpired) {
                    clearSessionSafely()
                }

                ApiResult.Error(
                    message = parsed.message,
                    httpCode = parsed.httpCode,
                    isUnauthorized = parsed.isSessionExpired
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

    private suspend fun clearSessionSafely() {
        try {
            sessionManager.clearToken()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Tetap kembalikan hasil ApiResult.Error ke pemanggil meskipun clear lokal gagal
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
