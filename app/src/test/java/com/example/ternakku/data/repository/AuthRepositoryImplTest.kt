package com.example.ternakku.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.example.ternakku.data.local.SessionManager
import com.example.ternakku.data.remote.ApiErrorParser
import com.example.ternakku.data.remote.NetworkClientFactory
import com.example.ternakku.data.remote.api.AuthApiService
import com.example.ternakku.data.remote.dto.request.LoginRequestDto
import com.example.ternakku.data.remote.dto.request.RegisterRequestDto
import com.example.ternakku.data.remote.dto.response.AccountDto
import com.example.ternakku.data.remote.dto.response.HealthResponseDto
import com.example.ternakku.data.remote.dto.response.LoginResponseDto
import com.example.ternakku.data.remote.dto.response.RegisterResponseDto
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Account
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.Response
import java.net.SocketTimeoutException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

class AuthRepositoryImplTest {

    private val errorParser = ApiErrorParser(NetworkClientFactory.defaultJson)

    private fun runSuspendTest(block: suspend (CoroutineScope, SessionManager) -> Unit) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = InMemoryPreferencesDataStore()
        val sessionManager = SessionManager(dataStore = dataStore, appScope = scope)
        val future = CompletableFuture<Unit>()

        scope.launch {
            try {
                sessionManager.awaitInitialization()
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
    fun login_success_returnsAccountAndPersistsSessionInSessionManager() = runSuspendTest { _, sessionManager ->
        val fakeApi = FakeAuthApiService(
            onLogin = { request ->
                assertEquals("peternak@ternakku.local", request.email)
                Response.success(
                    LoginResponseDto(
                        message = "Login Berhasil",
                        token = "sample-jwt-token-login",
                        user = AccountDto(
                            id = "b4d33efb-0fe4-46af-a86c-7bc5cf4a5eb5",
                            username = "peternak_01"
                        )
                    )
                )
            }
        )
        val repository = AuthRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

        val result = repository.login("  peternak@ternakku.local  ", "SamplePassword123")

        assertTrue(result is ApiResult.Success)
        val success = result as ApiResult.Success<Account>
        assertEquals("b4d33efb-0fe4-46af-a86c-7bc5cf4a5eb5", success.data.id)
        assertEquals("peternak_01", success.data.username)
        assertNull(success.data.email)
        assertEquals("Login Berhasil", success.message)

        assertEquals("sample-jwt-token-login", sessionManager.getToken())
        assertEquals("sample-jwt-token-login", sessionManager.getCachedToken())
        assertTrue(repository.hasActiveSession())
        assertEquals("peternak_01", repository.currentAccountFlow.first()?.username)
    }

    @Test
    fun login_failed401_returnsErrorAndDoesNotModifyExistingValidSession() = runSuspendTest { _, sessionManager ->
        val existingAccount = Account(id = "existing-uuid", username = "existing_user")
        sessionManager.saveSession(token = "existing-valid-token", account = existingAccount)

        val fakeApi = FakeAuthApiService(
            onLogin = {
                Response.error(
                    401,
                    """{"message":"Password salah"}""".toResponseBody("application/json".toMediaType())
                )
            }
        )
        val repository = AuthRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

        val result = repository.login("existing@ternakku.local", "WrongInput")

        assertTrue(result is ApiResult.Error)
        val error = result as ApiResult.Error
        assertEquals("Password salah", error.message)
        assertEquals(401, error.httpCode)
        assertFalse(error.isUnauthorized)

        // Sesi valid yang sudah ada sebelumnya tidak boleh terhapus/berubah
        assertEquals("existing-valid-token", sessionManager.getToken())
        assertEquals("existing_user", repository.currentAccountFlow.first()?.username)
    }

    @Test
    fun register_success_returnsMappedAccountWithoutModifyingSession() = runSuspendTest { _, sessionManager ->
        val fakeApi = FakeAuthApiService(
            onRegister = { request ->
                assertEquals("peternak_baru", request.username)
                assertEquals("baru@ternakku.local", request.email)
                Response.success(
                    201,
                    RegisterResponseDto(
                        message = "Registrasi Berhasil",
                        data = AccountDto(
                            id = "a1b2c3d4-0000-4000-8000-1234567890ab",
                            username = "peternak_baru",
                            email = "baru@ternakku.local",
                            createdAt = "2026-12-08T01:26:52.836Z",
                            updatedAt = "2026-12-08T01:26:52.836Z"
                        )
                    )
                )
            }
        )
        val repository = AuthRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

        val result = repository.register("  peternak_baru ", " baru@ternakku.local ", "PasswordAman123")

        assertTrue(result is ApiResult.Success)
        val success = result as ApiResult.Success<Account>
        assertEquals("a1b2c3d4-0000-4000-8000-1234567890ab", success.data.id)
        assertEquals("peternak_baru", success.data.username)
        assertEquals("baru@ternakku.local", success.data.email)
        assertEquals("Registrasi Berhasil", success.message)

        // Register tidak menerbitkan token dan tidak membuat sesi aktif
        assertNull(sessionManager.getToken())
        assertFalse(repository.hasActiveSession())
    }

    @Test
    fun register_failed400Validation_returnsErrorWithoutLeakingSensitiveValue() = runSuspendTest { _, sessionManager ->
        val sensitiveValue = "SensitiveShortPass"
        val errorJson = """
            {
              "success": false,
              "errors": [
                {
                  "type": "field",
                  "value": "$sensitiveValue",
                  "msg": "Password minimal 8 karakter",
                  "path": "password",
                  "location": "body"
                }
              ]
            }
        """.trimIndent()

        val fakeApi = FakeAuthApiService(
            onRegister = {
                Response.error(400, errorJson.toResponseBody("application/json".toMediaType()))
            }
        )
        val repository = AuthRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

        val result = repository.register("user01", "user01@ternakku.local", sensitiveValue)

        assertTrue(result is ApiResult.Error)
        val error = result as ApiResult.Error
        assertEquals("Password minimal 8 karakter", error.message)
        assertFalse(error.message.contains(sensitiveValue))
        assertEquals(400, error.httpCode)
    }

    @Test
    fun logout_clearsLocalSessionCleanly() = runSuspendTest { _, sessionManager ->
        sessionManager.saveSession(
            token = "active-session-token",
            account = Account(id = "uuid-logout", username = "logout_user")
        )
        assertTrue(sessionManager.getToken() != null)

        val repository = AuthRepositoryImpl(FakeAuthApiService(), sessionManager, errorParser, Dispatchers.IO)
        val result = repository.logout()

        assertTrue(result is ApiResult.Success)
        assertNull(sessionManager.getToken())
        assertNull(sessionManager.getCachedToken())
        assertNull(repository.currentAccountFlow.first())
        assertFalse(repository.hasActiveSession())
    }

    @Test
    fun login_networkTimeoutException_returnsSafeErrorAndPreservesSession() = runSuspendTest { _, sessionManager ->
        sessionManager.saveToken("keep-existing-token")
        val fakeApi = FakeAuthApiService(
            onLogin = { throw SocketTimeoutException("Timeout connecting to host") }
        )
        val repository = AuthRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

        val result = repository.login("user@ternakku.local", "Password123")

        assertTrue(result is ApiResult.Error)
        val error = result as ApiResult.Error
        assertTrue(error.message.contains("timeout", ignoreCase = true))
        assertEquals("keep-existing-token", sessionManager.getToken())
    }

    @Test
    fun login_cancellationException_isPropagated() = runSuspendTest { _, sessionManager ->
        val fakeApi = FakeAuthApiService(
            onLogin = { throw CancellationException("Login cancelled") }
        )
        val repository = AuthRepositoryImpl(fakeApi, sessionManager, errorParser, Dispatchers.IO)

        try {
            repository.login("user@ternakku.local", "Password123")
            fail("Expected CancellationException to be propagated")
        } catch (_: CancellationException) {
            // Expected
        }
    }

    private class FakeAuthApiService(
        private val onRegister: suspend (RegisterRequestDto) -> Response<RegisterResponseDto> = {
            error("Unexpected register call")
        },
        private val onLogin: suspend (LoginRequestDto) -> Response<LoginResponseDto> = {
            error("Unexpected login call")
        }
    ) : AuthApiService {
        override suspend fun register(request: RegisterRequestDto): Response<RegisterResponseDto> =
            onRegister(request)

        override suspend fun login(request: LoginRequestDto): Response<LoginResponseDto> =
            onLogin(request)

        override suspend fun checkHealth(): Response<HealthResponseDto> =
            Response.success(HealthResponseDto(status = "UP", message = "OK", database = "Connected"))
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
