package com.example.ternakku.ui.screen.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Account
import com.example.ternakku.domain.repository.AuthRepository
import com.example.ternakku.domain.validation.AuthValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SessionStatus {
    CHECKING,
    AUTHENTICATED,
    UNAUTHENTICATED
}

/**
 * UI state autentikasi dan status sesi.
 * Tidak pernah menyimpan atau mengekspos access token maupun password.
 */
data class AuthUiState(
    val sessionStatus: SessionStatus = SessionStatus.CHECKING,
    val currentAccount: Account? = null,
    val isLoading: Boolean = false,
    val usernameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isRegisterSuccess: Boolean = false
)

class AuthViewModel : ViewModel {

    private val authRepository: AuthRepository
    private val dispatcher: CoroutineDispatcher

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var activeSubmitJob: Job? = null
    private var submitGeneration: Long = 0L

    constructor(
        authRepository: AuthRepository,
        dispatcher: CoroutineDispatcher = Dispatchers.Default
    ) : super() {
        this.authRepository = authRepository
        this.dispatcher = dispatcher
        observeSession()
    }

    internal constructor(
        authRepository: AuthRepository,
        dispatcher: CoroutineDispatcher,
        viewModelScope: CoroutineScope
    ) : super(viewModelScope) {
        this.authRepository = authRepository
        this.dispatcher = dispatcher
        observeSession()
    }

    private fun observeSession() {
        viewModelScope.launch(dispatcher) {
            val hasSession = try {
                authRepository.hasActiveSession()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                false
            }

            _uiState.update { state ->
                if (state.sessionStatus == SessionStatus.CHECKING) {
                    state.copy(
                        sessionStatus = if (hasSession) {
                            SessionStatus.AUTHENTICATED
                        } else {
                            SessionStatus.UNAUTHENTICATED
                        }
                    )
                } else {
                    state
                }
            }

            combine(
                authRepository.tokenFlow,
                authRepository.currentAccountFlow
            ) { token, account ->
                val isAuthenticated = !token.isNullOrBlank()
                isAuthenticated to account
            }
                .catch { throwable ->
                    if (throwable is CancellationException) throw throwable
                    if (throwable is Exception) {
                        emit(false to null)
                    } else {
                        throw throwable
                    }
                }
                .collect { (isAuthenticated, account) ->
                    _uiState.update { state ->
                        state.copy(
                            sessionStatus = if (isAuthenticated) {
                                SessionStatus.AUTHENTICATED
                            } else {
                                SessionStatus.UNAUTHENTICATED
                            },
                            currentAccount = if (isAuthenticated) account else null
                        )
                    }
                }
        }
    }

    fun login(email: String, password: String) {
        if (isOperationInProgress()) return

        val validation = AuthValidator.validateLogin(email = email, password = password)
        if (!validation.isValid) {
            _uiState.update { state ->
                state.copy(
                    emailError = validation.emailError,
                    passwordError = validation.passwordError,
                    errorMessage = null,
                    successMessage = null
                )
            }
            return
        }

        val sanitizedEmail = validation.sanitizedEmail
        val requestGeneration = ++submitGeneration

        _uiState.update { state ->
            state.copy(
                isLoading = true,
                usernameError = null,
                emailError = null,
                passwordError = null,
                errorMessage = null,
                successMessage = null,
                isRegisterSuccess = false
            )
        }

        activeSubmitJob = viewModelScope.launch(dispatcher) {
            try {
                when (val result = authRepository.login(sanitizedEmail, password)) {
                    is ApiResult.Success -> {
                        if (submitGeneration != requestGeneration) return@launch
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                sessionStatus = SessionStatus.AUTHENTICATED,
                                currentAccount = result.data,
                                successMessage = result.message,
                                errorMessage = null
                            )
                        }
                    }
                    is ApiResult.Error -> {
                        if (submitGeneration != requestGeneration) return@launch
                        // Login gagal tidak mengubah sessionStatus maupun currentAccount yang mungkin masih sah
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                errorMessage = result.message,
                                successMessage = null
                            )
                        }
                    }
                    ApiResult.Loading -> Unit
                }
            } catch (cancellation: CancellationException) {
                if (submitGeneration == requestGeneration) {
                    _uiState.update { it.copy(isLoading = false) }
                }
                throw cancellation
            } catch (_: Exception) {
                if (submitGeneration == requestGeneration) {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = UNEXPECTED_ERROR_MESSAGE,
                            successMessage = null
                        )
                    }
                }
            }
        }
    }

    fun register(username: String, email: String, password: String) {
        if (isOperationInProgress()) return

        val validation = AuthValidator.validateRegister(
            username = username,
            email = email,
            password = password
        )
        if (!validation.isValid) {
            _uiState.update { state ->
                state.copy(
                    usernameError = validation.usernameError,
                    emailError = validation.emailError,
                    passwordError = validation.passwordError,
                    errorMessage = null,
                    successMessage = null,
                    isRegisterSuccess = false
                )
            }
            return
        }

        val sanitizedUsername = validation.sanitizedUsername
        val sanitizedEmail = validation.sanitizedEmail
        val requestGeneration = ++submitGeneration

        _uiState.update { state ->
            state.copy(
                isLoading = true,
                usernameError = null,
                emailError = null,
                passwordError = null,
                errorMessage = null,
                successMessage = null,
                isRegisterSuccess = false
            )
        }

        activeSubmitJob = viewModelScope.launch(dispatcher) {
            try {
                when (
                    val result = authRepository.register(
                        username = sanitizedUsername,
                        email = sanitizedEmail,
                        password = password
                    )
                ) {
                    is ApiResult.Success -> {
                        if (submitGeneration != requestGeneration) return@launch
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                isRegisterSuccess = true,
                                successMessage = result.message,
                                errorMessage = null
                            )
                        }
                    }
                    is ApiResult.Error -> {
                        if (submitGeneration != requestGeneration) return@launch
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                isRegisterSuccess = false,
                                errorMessage = result.message,
                                successMessage = null
                            )
                        }
                    }
                    ApiResult.Loading -> Unit
                }
            } catch (cancellation: CancellationException) {
                if (submitGeneration == requestGeneration) {
                    _uiState.update { it.copy(isLoading = false) }
                }
                throw cancellation
            } catch (_: Exception) {
                if (submitGeneration == requestGeneration) {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isRegisterSuccess = false,
                            errorMessage = UNEXPECTED_ERROR_MESSAGE,
                            successMessage = null
                        )
                    }
                }
            }
        }
    }

    fun logout() {
        if (isOperationInProgress()) return

        val requestGeneration = ++submitGeneration

        _uiState.update { state ->
            state.copy(
                isLoading = true,
                errorMessage = null,
                successMessage = null
            )
        }

        activeSubmitJob = viewModelScope.launch(dispatcher) {
            try {
                when (val result = authRepository.logout()) {
                    is ApiResult.Success -> {
                        if (submitGeneration != requestGeneration) return@launch
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                sessionStatus = SessionStatus.UNAUTHENTICATED,
                                currentAccount = null,
                                successMessage = result.message,
                                errorMessage = null
                            )
                        }
                    }
                    is ApiResult.Error -> {
                        if (submitGeneration != requestGeneration) return@launch
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                errorMessage = result.message
                            )
                        }
                    }
                    ApiResult.Loading -> Unit
                }
            } catch (cancellation: CancellationException) {
                if (submitGeneration == requestGeneration) {
                    _uiState.update { it.copy(isLoading = false) }
                }
                throw cancellation
            } catch (_: Exception) {
                if (submitGeneration == requestGeneration) {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = UNEXPECTED_ERROR_MESSAGE
                        )
                    }
                }
            }
        }
    }

    fun clearFieldErrors() {
        _uiState.update { state ->
            state.copy(
                usernameError = null,
                emailError = null,
                passwordError = null
            )
        }
    }

    fun clearMessages() {
        _uiState.update { state ->
            state.copy(
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun consumeRegisterSuccess() {
        _uiState.update { it.copy(isRegisterSuccess = false) }
    }

    private fun isOperationInProgress(): Boolean {
        return _uiState.value.isLoading || activeSubmitJob?.isActive == true
    }

    companion object {
        private const val UNEXPECTED_ERROR_MESSAGE =
            "Terjadi kesalahan yang tidak terduga. Silakan coba lagi."
    }
}
