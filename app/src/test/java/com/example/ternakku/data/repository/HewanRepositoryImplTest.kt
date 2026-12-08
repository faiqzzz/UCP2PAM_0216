package com.example.ternakku.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.example.ternakku.data.local.SessionManager
import com.example.ternakku.data.remote.ApiErrorParser
import com.example.ternakku.data.remote.NetworkClientFactory
import com.example.ternakku.data.remote.api.HewanApiService
import com.example.ternakku.data.remote.dto.request.HewanRequestDto
import com.example.ternakku.data.remote.dto.response.ApiResponseDto
import com.example.ternakku.data.remote.dto.response.HewanDto
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.domain.validation.ValidatedHewanData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

class HewanRepositoryImplTest {

    private val errorParser = ApiErrorParser(NetworkClientFactory.defaultJson)

    private fun runSuspendTest(
        initialToken: String? = "active-test-token",
        block: suspend (CoroutineScope, SessionManager) -> Unit
    ) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = InMemoryPreferencesDataStore()
        val sessionManager = SessionManager(dataStore = dataStore, appScope = scope)
        val future = CompletableFuture<Unit>()

        scope.launch {
            try {
                sessionManager.awaitInitialization()
                if (initialToken != null) {
                    sessionManager.saveToken(initialToken)
                }
                block(scope, sessionManager)
                future.complete(Unit)
            } catch (t: Throwable) {
                future.completeExceptionally(t)
            }
        }

        try {
            future.get(10, TimeUnit.SECONDS)
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun getAllHewan_success_mapsListDatesAndObserveEmitsLoadingThenSuccess() = runSuspendTest { _, sessionManager ->
        val fakeApi = FakeHewanApiService(
            onGetAll = {
                Response.success(
                    ApiResponseDto(
                        success = true,
                        message = "Data berhasil diambil!",
                        data = listOf(
                            HewanDto(
                                id = 1,
                                nama = "Domba Garut",
                                jenis = "Domba",
                                tanggalLahir = "2024-01-15",
                                harga = 3750000,
                                status = "terjual",
                                createdAt = "2026-12-08T01:35:07.000Z",
                                updatedAt = "2026-12-08T01:35:09.000Z"
                            ),
                            HewanDto(
                                id = 2,
                                nama = "Sapi Limousin",
                                jenis = "Sapi",
                                tanggalLahir = null,
                                harga = 25000000,
                                status = "tersedia"
                            )
                        )
                    )
                )
            }
        )
        val repository = HewanRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

        val states = repository.observeAllHewan().toList()
        assertEquals(2, states.size)
        assertTrue(states[0] is ApiResult.Loading)
        assertTrue(states[1] is ApiResult.Success)

        val success = states[1] as ApiResult.Success<List<Hewan>>
        assertEquals(2, success.data.size)
        assertEquals("2024-01-15", success.data[0].tanggalLahir)
        assertEquals(StatusHewan.TERJUAL, success.data[0].status)
        assertNull(success.data[1].tanggalLahir)
        assertEquals(StatusHewan.TERSEDIA, success.data[1].status)
    }

    @Test
    fun getAllHewan_emptyList_returnsSuccessWithEmptyList() = runSuspendTest { _, sessionManager ->
        val fakeApi = FakeHewanApiService(
            onGetAll = {
                Response.success(
                    ApiResponseDto(
                        success = true,
                        message = "Data berhasil diambil!",
                        data = emptyList()
                    )
                )
            }
        )
        val repository = HewanRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

        val result = repository.getAllHewan()

        assertTrue(result is ApiResult.Success)
        assertTrue((result as ApiResult.Success<List<Hewan>>).data.isEmpty())
    }

    @Test
    fun getHewanById_success_returnsMappedHewan() = runSuspendTest { _, sessionManager ->
        val fakeApi = FakeHewanApiService(
            onGetById = { id ->
                assertEquals(7, id)
                Response.success(
                    ApiResponseDto(
                        success = true,
                        message = "Data berhasil diambil!",
                        data = HewanDto(
                            id = 7,
                            nama = "Kambing Etawa",
                            jenis = "Kambing",
                            tanggalLahir = "2024-05-20",
                            harga = 4500000,
                            status = "tersedia"
                        )
                    )
                )
            }
        )
        val repository = HewanRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

        val states = repository.observeHewanById(7).toList()
        assertEquals(2, states.size)
        assertTrue(states[0] is ApiResult.Loading)
        val success = states[1] as ApiResult.Success<Hewan>
        assertEquals(7, success.data.id)
        assertEquals("Kambing Etawa", success.data.nama)
        assertEquals("2024-05-20", success.data.tanggalLahir)
    }

    @Test
    fun createHewan_success_sendsMappedDtoAndReturnsCreatedHewan() = runSuspendTest { _, sessionManager ->
        var capturedRequest: HewanRequestDto? = null
        val fakeApi = FakeHewanApiService(
            onCreate = { req ->
                capturedRequest = req
                Response.success(
                    201,
                    ApiResponseDto(
                        success = true,
                        message = "Data berhasil ditambahkan!",
                        data = HewanDto(
                            id = 10,
                            nama = req.nama,
                            jenis = req.jenis,
                            tanggalLahir = req.tanggalLahir,
                            harga = req.harga,
                            status = req.status
                        )
                    )
                )
            }
        )
        val repository = HewanRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

        val input = ValidatedHewanData(
            nama = "Domba Texel",
            jenis = "Domba",
            harga = 5200000,
            tanggalLahir = "2024-02-29",
            status = StatusHewan.TERSEDIA
        )
        val result = repository.createHewan(input)

        assertTrue(result is ApiResult.Success)
        assertEquals("2024-02-29", capturedRequest?.tanggalLahir)
        assertEquals("tersedia", capturedRequest?.status)
        val created = (result as ApiResult.Success<Hewan>).data
        assertEquals(10, created.id)
        assertEquals("Domba Texel", created.nama)
        assertEquals("Data berhasil ditambahkan!", result.message)
    }

    @Test
    fun updateHewan_success_sendsUpdatedPayloadAndReturnsUpdatedHewan() = runSuspendTest { _, sessionManager ->
        var capturedId: Int? = null
        var capturedRequest: HewanRequestDto? = null
        val fakeApi = FakeHewanApiService(
            onUpdate = { id, req ->
                capturedId = id
                capturedRequest = req
                Response.success(
                    ApiResponseDto(
                        success = true,
                        message = "Update berhasil",
                        data = HewanDto(
                            id = id,
                            nama = req.nama,
                            jenis = req.jenis,
                            tanggalLahir = req.tanggalLahir,
                            harga = req.harga,
                            status = req.status
                        )
                    )
                )
            }
        )
        val repository = HewanRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

        val input = ValidatedHewanData(
            nama = "Domba Texel Update",
            jenis = "Domba",
            harga = 5500000,
            tanggalLahir = null,
            status = StatusHewan.TERJUAL
        )
        val result = repository.updateHewan(10, input)

        assertTrue(result is ApiResult.Success)
        assertEquals(10, capturedId)
        assertNull(capturedRequest?.tanggalLahir)
        assertEquals("terjual", capturedRequest?.status)
        val updated = (result as ApiResult.Success<Hewan>).data
        assertEquals(5500000, updated.harga)
        assertEquals(StatusHewan.TERJUAL, updated.status)
    }

    @Test
    fun deleteHewan_successWithoutDataField_returnsUnitSuccess() = runSuspendTest { _, sessionManager ->
        var deletedId: Int? = null
        val fakeApi = FakeHewanApiService(
            onDelete = { id ->
                deletedId = id
                Response.success(
                    ApiResponseDto(
                        success = true,
                        message = "Data hewan berhasil dihapus",
                        data = null
                    )
                )
            }
        )
        val repository = HewanRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

        val result = repository.deleteHewan(10)

        assertTrue(result is ApiResult.Success)
        assertEquals(10, deletedId)
        assertEquals("Data hewan berhasil dihapus", (result as ApiResult.Success<Unit>).message)
    }

    @Test
    fun protectedCall_withoutToken_shortCircuitsUnauthorizedWithoutCallingApi() =
        runSuspendTest(initialToken = null) { _, sessionManager ->
            var apiCalled = false
            val fakeApi = FakeHewanApiService(
                onGetAll = {
                    apiCalled = true
                    Response.success(ApiResponseDto(success = true, message = "OK", data = emptyList()))
                }
            )
            val repository = HewanRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

            val result = repository.getAllHewan()

            assertFalse("API must not be called when no session token exists", apiCalled)
            assertTrue(result is ApiResult.Error)
            val error = result as ApiResult.Error
            assertEquals(401, error.httpCode)
            assertTrue(error.isUnauthorized)
        }

    @Test
    fun httpErrorHandling_distinguishes404NotFound403TokenExpiredAnd403PermissionDenied() =
        runSuspendTest { _, sessionManager ->
            val mediaType = "application/json".toMediaType()

            // 1. 404 pada GET detail -> tidak menghapus sesi
            val notFoundRepo = HewanRepositoryImpl(
                FakeHewanApiService(
                    onGetById = {
                        Response.error(404, """{"success":false,"message":"Hewan tidak ditemukan"}""".toResponseBody(mediaType))
                    }
                ),
                sessionManager,
                errorParser,
                Dispatchers.IO
            )
            val notFoundResult = notFoundRepo.getHewanById(999) as ApiResult.Error
            assertEquals("Hewan tidak ditemukan", notFoundResult.message)
            assertEquals(404, notFoundResult.httpCode)
            assertFalse(notFoundResult.isUnauthorized)
            assertEquals("active-test-token", sessionManager.getToken())

            // 2. 403 permission denied -> tidak menghapus sesi
            val forbiddenRepo = HewanRepositoryImpl(
                FakeHewanApiService(
                    onDelete = {
                        Response.error(403, """{"success":false,"message":"Anda tidak memiliki izin"}""".toResponseBody(mediaType))
                    }
                ),
                sessionManager,
                errorParser,
                Dispatchers.IO
            )
            val forbiddenResult = forbiddenRepo.deleteHewan(5) as ApiResult.Error
            assertEquals("Anda tidak memiliki izin", forbiddenResult.message)
            assertFalse(forbiddenResult.isUnauthorized)
            assertEquals("active-test-token", sessionManager.getToken())

            // 3. 403 token tidak valid / kadaluarsa -> membersihkan sesi otomatis
            val expiredRepo = HewanRepositoryImpl(
                FakeHewanApiService(
                    onGetAll = {
                        Response.error(403, """{"message":"Token tidak valid atau kadaluarsa"}""".toResponseBody(mediaType))
                    }
                ),
                sessionManager,
                errorParser,
                Dispatchers.IO
            )
            val expiredResult = expiredRepo.getAllHewan() as ApiResult.Error
            assertEquals("Token tidak valid atau kadaluarsa", expiredResult.message)
            assertEquals(403, expiredResult.httpCode)
            assertTrue(expiredResult.isUnauthorized)
            assertNull("Expired JWT 403 must clear local session", sessionManager.getToken())
        }

    @Test
    fun networkErrorHandling_timeoutAndIoException_returnsSafeError() = runSuspendTest { _, sessionManager ->
        val timeoutRepo = HewanRepositoryImpl(
            FakeHewanApiService(onGetAll = { throw SocketTimeoutException("Timeout") }),
            sessionManager,
            errorParser,
            Dispatchers.IO
        )
        val timeoutResult = timeoutRepo.getAllHewan() as ApiResult.Error
        assertTrue(timeoutResult.message.contains("timeout", ignoreCase = true))
        assertFalse(timeoutResult.isUnauthorized)

        val ioRepo = HewanRepositoryImpl(
            FakeHewanApiService(onGetById = { throw IOException("Connection reset") }),
            sessionManager,
            errorParser,
            Dispatchers.IO
        )
        val ioResult = ioRepo.getHewanById(1) as ApiResult.Error
        assertTrue(ioResult.message.contains("gangguan jaringan", ignoreCase = true))
    }

    @Test
    fun cancellationException_isPropagatedAndNotSwallowed() = runSuspendTest { _, sessionManager ->
        val repo = HewanRepositoryImpl(
            FakeHewanApiService(onGetAll = { throw CancellationException("Cancelled fetch") }),
            sessionManager,
            errorParser,
            Dispatchers.IO
        )

        try {
            repo.getAllHewan()
            fail("Expected CancellationException to be propagated")
        } catch (_: CancellationException) {
            // Expected
        }
    }

    private class FakeHewanApiService(
        private val onGetAll: suspend () -> Response<ApiResponseDto<List<HewanDto>>> = { error("Unexpected getAll") },
        private val onGetById: suspend (Int) -> Response<ApiResponseDto<HewanDto>> = { error("Unexpected getById") },
        private val onCreate: suspend (HewanRequestDto) -> Response<ApiResponseDto<HewanDto>> = { error("Unexpected create") },
        private val onUpdate: suspend (Int, HewanRequestDto) -> Response<ApiResponseDto<HewanDto>> = { _, _ -> error("Unexpected update") },
        private val onDelete: suspend (Int) -> Response<ApiResponseDto<JsonElement>> = { error("Unexpected delete") }
    ) : HewanApiService {
        override suspend fun getAllHewan(): Response<ApiResponseDto<List<HewanDto>>> = onGetAll()
        override suspend fun getHewanById(id: Int): Response<ApiResponseDto<HewanDto>> = onGetById(id)
        override suspend fun createHewan(request: HewanRequestDto): Response<ApiResponseDto<HewanDto>> = onCreate(request)
        override suspend fun updateHewan(id: Int, request: HewanRequestDto): Response<ApiResponseDto<HewanDto>> = onUpdate(id, request)
        override suspend fun deleteHewan(id: Int): Response<ApiResponseDto<JsonElement>> = onDelete(id)
    }

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val updated = transform(state.value.toMutablePreferences())
            state.value = updated
            return updated
        }
    }
}
