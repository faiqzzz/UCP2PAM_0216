package com.example.ternakku.ui.screen.auth

import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Account
import com.example.ternakku.ui.FakeAuthRepository
import com.example.ternakku.ui.ManualQueueDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthViewModelTest {

    @Test
    fun initialState_startsCheckingThenResolvesSessionStatusWithoutExposingToken() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val secretToken = "internal-token-never-in-ui-state"
        val account = Account(id = "uuid-1", username = "peternak_01")
        val fakeRepo = FakeAuthRepository(initialToken = secretToken, initialAccount = account)

        val viewModel = AuthViewModel(fakeRepo, dispatcher, scope)

        // Sebelum coroutine berjalan, status awal adalah CHECKING
        assertEquals(SessionStatus.CHECKING, viewModel.uiState.value.sessionStatus)

        dispatcher.drain()

        val state = viewModel.uiState.value
        assertEquals(SessionStatus.AUTHENTICATED, state.sessionStatus)
        assertEquals("peternak_01", state.currentAccount?.username)
        assertFalse("Access token must never appear in AuthUiState", state.toString().contains(secretToken))
        scope.cancel()
    }

    @Test
    fun login_validInput_transitionsLoadingToAuthenticatedAndPreventsDuplicateSubmissions() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeAuthRepository()
        val gate = CompletableDeferred<ApiResult<Account>>()

        fakeRepo.onLogin = { _, _ ->
            val result = gate.await()
            if (result is ApiResult.Success) {
                fakeRepo.tokenState.value = "new-session-token"
                fakeRepo.accountState.value = result.data
            }
            result
        }

        val viewModel = AuthViewModel(fakeRepo, dispatcher, scope)
        dispatcher.drain()
        assertEquals(SessionStatus.UNAUTHENTICATED, viewModel.uiState.value.sessionStatus)

        // Submit pertama
        viewModel.login("peternak@ternakku.local", "Password123")
        assertTrue(viewModel.uiState.value.isLoading)

        // Submit kedua saat pertama masih berjalan harus ditolak (duplicate guard)
        viewModel.login("peternak@ternakku.local", "Password123")
        dispatcher.drain()
        assertEquals(1, fakeRepo.loginCallCount)

        // Selesaikan login
        val loggedInAccount = Account(id = "uuid-login", username = "peternak_01")
        gate.complete(ApiResult.Success(loggedInAccount, "Login Berhasil"))
        dispatcher.drain()

        val finalState = viewModel.uiState.value
        assertFalse(finalState.isLoading)
        assertEquals(SessionStatus.AUTHENTICATED, finalState.sessionStatus)
        assertEquals(loggedInAccount, finalState.currentAccount)
        assertEquals("Login Berhasil", finalState.successMessage)
        assertNull(finalState.errorMessage)
        scope.cancel()
    }

    @Test
    fun login_validationErrorAndRepositoryError_updatesStateWithoutCallingRepoOnInvalidInput() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeAuthRepository()
        fakeRepo.onLogin = { _, _ -> ApiResult.Error("Password salah", httpCode = 401, isUnauthorized = false) }

        val viewModel = AuthViewModel(fakeRepo, dispatcher, scope)
        dispatcher.drain()

        // Invalid input -> tidak boleh memanggil repository
        viewModel.login("bukan-email", "")
        dispatcher.drain()
        assertEquals(0, fakeRepo.loginCallCount)
        assertNotNull(viewModel.uiState.value.emailError)
        assertNotNull(viewModel.uiState.value.passwordError)
        assertFalse(viewModel.uiState.value.isLoading)

        // Valid input tetapi gagal di backend
        viewModel.login("peternak@ternakku.local", "WrongPass123")
        dispatcher.drain()
        assertEquals(1, fakeRepo.loginCallCount)
        assertEquals("Password salah", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isLoading)
        scope.cancel()
    }

    @Test
    fun register_validatesFieldsAndHandlesSuccessAndRepositoryFailure() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeAuthRepository()
        val viewModel = AuthViewModel(fakeRepo, dispatcher, scope)
        dispatcher.drain()

        // Validasi gagal (username < 3, password < 8)
        val shortSecret = "Sec123!"
        viewModel.register("ab", "bad-email", shortSecret)
        dispatcher.drain()
        assertEquals(0, fakeRepo.registerCallCount)
        assertNotNull(viewModel.uiState.value.usernameError)
        assertNotNull(viewModel.uiState.value.emailError)
        assertNotNull(viewModel.uiState.value.passwordError)
        assertFalse(viewModel.uiState.value.toString().contains(shortSecret))

        // Register sukses
        fakeRepo.onRegister = { username, email, _ ->
            ApiResult.Success(
                Account(id = "uuid-reg", username = username, email = email),
                "Registrasi Berhasil"
            )
        }
        viewModel.register("peternak_baru", "baru@ternakku.local", "PasswordAman123")
        dispatcher.drain()

        assertEquals(1, fakeRepo.registerCallCount)
        assertTrue(viewModel.uiState.value.isRegisterSuccess)
        assertEquals("Registrasi Berhasil", viewModel.uiState.value.successMessage)
        assertFalse(viewModel.uiState.value.isLoading)

        // Register error dari backend
        fakeRepo.onRegister = { _, _, _ -> ApiResult.Error("Email sudah digunakan", httpCode = 400) }
        viewModel.register("peternak_lain", "baru@ternakku.local", "PasswordAman123")
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isRegisterSuccess)
        assertEquals("Email sudah digunakan", viewModel.uiState.value.errorMessage)
        scope.cancel()
    }

    @Test
    fun logout_clearsSessionStateAndHandlesCancellationCleanly() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeAuthRepository(
            initialToken = "active-token",
            initialAccount = Account(id = "uuid-1", username = "user1")
        )
        val viewModel = AuthViewModel(fakeRepo, dispatcher, scope)
        dispatcher.drain()
        assertEquals(SessionStatus.AUTHENTICATED, viewModel.uiState.value.sessionStatus)

        viewModel.logout()
        dispatcher.drain()
        assertEquals(1, fakeRepo.logoutCallCount)
        assertEquals(SessionStatus.UNAUTHENTICATED, viewModel.uiState.value.sessionStatus)
        assertNull(viewModel.uiState.value.currentAccount)

        // Uji pembatalan coroutine saat login sedang berjalan
        val suspendedGate = CompletableDeferred<ApiResult<Account>>()
        fakeRepo.onLogin = { _, _ -> suspendedGate.await() }
        viewModel.login("user1@ternakku.local", "Password123")
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isLoading)

        scope.cancel()
        dispatcher.drain()
        assertFalse("Loading flag must reset on cancellation", viewModel.uiState.value.isLoading)
    }

    @Test
    fun reactiveSessionChanges_updatesStatusAndAccountOnExternalTokenAndAccountChanges() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeAuthRepository(initialToken = null, initialAccount = null)
        val viewModel = AuthViewModel(fakeRepo, dispatcher, scope)
        dispatcher.drain()
        assertEquals(SessionStatus.UNAUTHENTICATED, viewModel.uiState.value.sessionStatus)

        // Perubahan reaktif: sesi masuk dari luar ViewModel
        val externalAccount = Account(id = "uuid-ext", username = "peternak_ext")
        fakeRepo.tokenState.value = "external-token-1"
        fakeRepo.accountState.value = externalAccount
        dispatcher.drain()
        assertEquals(SessionStatus.AUTHENTICATED, viewModel.uiState.value.sessionStatus)
        assertEquals(externalAccount, viewModel.uiState.value.currentAccount)

        // Perubahan reaktif: profil akun diperbarui sementara sesi tetap aktif
        val updatedAccount = externalAccount.copy(username = "peternak_ext_updated")
        fakeRepo.accountState.value = updatedAccount
        dispatcher.drain()
        assertEquals(SessionStatus.AUTHENTICATED, viewModel.uiState.value.sessionStatus)
        assertEquals("peternak_ext_updated", viewModel.uiState.value.currentAccount?.username)

        // Perubahan reaktif: token dihapus (misalnya akibat 403 session expired di HewanRepository)
        fakeRepo.tokenState.value = null
        dispatcher.drain()
        assertEquals(SessionStatus.UNAUTHENTICATED, viewModel.uiState.value.sessionStatus)
        assertNull(viewModel.uiState.value.currentAccount)
        scope.cancel()
    }

    @Test
    fun failedLogin_doesNotClearExistingAuthenticatedSession() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val existingAccount = Account(id = "uuid-valid", username = "peternak_sah")
        val fakeRepo = FakeAuthRepository(
            initialToken = "valid-session-token",
            initialAccount = existingAccount
        )
        fakeRepo.onLogin = { _, _ -> ApiResult.Error("Password salah", httpCode = 401, isUnauthorized = false) }

        val viewModel = AuthViewModel(fakeRepo, dispatcher, scope)
        dispatcher.drain()
        assertEquals(SessionStatus.AUTHENTICATED, viewModel.uiState.value.sessionStatus)

        viewModel.login("peternak@ternakku.local", "WrongPassword123")
        dispatcher.drain()

        assertEquals("Password salah", viewModel.uiState.value.errorMessage)
        assertEquals(SessionStatus.AUTHENTICATED, viewModel.uiState.value.sessionStatus)
        assertEquals(existingAccount, viewModel.uiState.value.currentAccount)
        scope.cancel()
    }

    @Test
    fun register_preventsDuplicateSubmissionWhileInFlight() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeAuthRepository()
        val gate = CompletableDeferred<ApiResult<Account>>()
        fakeRepo.onRegister = { _, _, _ -> gate.await() }

        val viewModel = AuthViewModel(fakeRepo, dispatcher, scope)
        dispatcher.drain()

        viewModel.register("peternak01", "peternak01@ternakku.local", "Password123")
        viewModel.register("peternak01", "peternak01@ternakku.local", "Password123")
        dispatcher.drain()

        assertEquals(1, fakeRepo.registerCallCount)
        assertTrue(viewModel.uiState.value.isLoading)

        gate.complete(ApiResult.Success(Account("uuid-r", "peternak01"), "Registrasi Berhasil"))
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isRegisterSuccess)
        scope.cancel()
    }

    @Test
    fun unexpectedExceptions_inLoginRegisterAndLogout_alwaysRecoverLoadingState() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeAuthRepository()
        fakeRepo.onLogin = { _, _ -> throw IllegalStateException("Unexpected login crash") }
        fakeRepo.onRegister = { _, _, _ -> throw IllegalStateException("Unexpected register crash") }
        fakeRepo.onLogout = { throw IllegalStateException("Unexpected logout crash") }

        val viewModel = AuthViewModel(fakeRepo, dispatcher, scope)
        dispatcher.drain()

        viewModel.login("user@ternakku.local", "Password123")
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isLoading)
        assertNotNull(viewModel.uiState.value.errorMessage)

        viewModel.register("peternak02", "user2@ternakku.local", "Password123")
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isLoading)
        assertNotNull(viewModel.uiState.value.errorMessage)

        viewModel.logout()
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isLoading)
        assertNotNull(viewModel.uiState.value.errorMessage)
        scope.cancel()
    }
}
