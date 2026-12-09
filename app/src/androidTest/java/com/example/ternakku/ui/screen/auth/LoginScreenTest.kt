package com.example.ternakku.ui.screen.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Account
import com.example.ternakku.domain.repository.AuthRepository
import com.example.ternakku.ui.screen.auth.components.AuthTestTags
import com.example.ternakku.ui.theme.TernakKUTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoginScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loginContent_displaysFieldsAcceptsInputTogglesPasswordVisibilityAndTriggersNavigateCallback() {
        var emailValue by mutableStateOf("")
        var passwordValue by mutableStateOf("")
        var navigateToRegisterClicked = false

        composeRule.setContent {
            TernakKUTheme {
                LoginContent(
                    uiState = AuthUiState(sessionStatus = SessionStatus.UNAUTHENTICATED),
                    email = emailValue,
                    password = passwordValue,
                    onEmailChange = { emailValue = it },
                    onPasswordChange = { passwordValue = it },
                    onLoginClick = {},
                    onNavigateToRegister = { navigateToRegisterClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag(AuthTestTags.LOGIN_EMAIL_FIELD).assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD_FIELD).assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT_BUTTON).assertIsDisplayed().assertIsEnabled()

        composeRule.onNodeWithTag(AuthTestTags.LOGIN_EMAIL_FIELD).performTextInput("peternak@ternakku.local")
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD_FIELD).performTextInput("SamplePass123")
        composeRule.waitForIdle()

        assertEquals("peternak@ternakku.local", emailValue)
        assertEquals("SamplePass123", passwordValue)

        // Password tersembunyi secara default -> toggle ke terlihat -> kembali tersembunyi
        composeRule.onNodeWithContentDescription("Tampilkan password").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("Sembunyikan password").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("Tampilkan password").assertIsDisplayed()

        // Callback navigasi ke Register
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_NAVIGATE_REGISTER)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(navigateToRegisterClicked)
    }

    @Test
    fun loginContent_displaysValidationErrorsApiErrorAndDisablesButtonWhileLoading() {
        composeRule.setContent {
            TernakKUTheme {
                LoginContent(
                    uiState = AuthUiState(
                        sessionStatus = SessionStatus.UNAUTHENTICATED,
                        isLoading = true,
                        emailError = "Format email salah",
                        passwordError = "Password wajib diisi",
                        errorMessage = "Password salah"
                    ),
                    email = "bad",
                    password = "",
                    onEmailChange = {},
                    onPasswordChange = {},
                    onLoginClick = {},
                    onNavigateToRegister = {}
                )
            }
        }

        composeRule.onNodeWithText("Format email salah").assertIsDisplayed()
        composeRule.onNodeWithText("Password wajib diisi").assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.AUTH_ERROR_BANNER).assertIsDisplayed()
        composeRule.onNodeWithText("Password salah").assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.AUTH_LOADING_INDICATOR).assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT_BUTTON).assertIsNotEnabled()
    }

    @Test
    fun loginScreen_invokesAuthViewModelLoginWithEnteredCredentials() {
        var submittedEmail: String? = null
        val fakeRepo = FakeUiAuthRepository(
            onLoginHandler = { email, _ ->
                submittedEmail = email
                ApiResult.Success(Account(id = "uuid-1", username = "peternak_01"), "Login Berhasil")
            }
        )
        val viewModel = AuthViewModel(authRepository = fakeRepo, dispatcher = Dispatchers.Unconfined)

        composeRule.setContent {
            TernakKUTheme {
                LoginScreen(
                    authViewModel = viewModel,
                    onNavigateToRegister = {}
                )
            }
        }

        composeRule.onNodeWithTag(AuthTestTags.LOGIN_EMAIL_FIELD)
            .performScrollTo()
            .performTextInput("peternak@ternakku.local")
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_PASSWORD_FIELD)
            .performScrollTo()
            .performTextInput("PasswordAman123")
        composeRule.onNodeWithTag(AuthTestTags.LOGIN_SUBMIT_BUTTON)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertEquals("peternak@ternakku.local", submittedEmail)
    }

    private class FakeUiAuthRepository(
        private val onLoginHandler: suspend (String, String) -> ApiResult<Account> = { _, _ ->
            ApiResult.Error("Not configured")
        }
    ) : AuthRepository {
        private val token = MutableStateFlow<String?>(null)
        private val account = MutableStateFlow<Account?>(null)

        override val tokenFlow: Flow<String?> = token
        override val currentAccountFlow: Flow<Account?> = account

        override suspend fun register(username: String, email: String, password: String): ApiResult<Account> =
            ApiResult.Error("Not configured")

        override suspend fun login(email: String, password: String): ApiResult<Account> =
            onLoginHandler(email, password)

        override suspend fun logout(): ApiResult<Unit> = ApiResult.Success(Unit)

        override suspend fun hasActiveSession(): Boolean = false
    }
}
