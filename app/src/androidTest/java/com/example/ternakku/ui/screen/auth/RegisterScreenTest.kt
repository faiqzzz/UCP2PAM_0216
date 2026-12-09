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

class RegisterScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun registerContent_displaysFieldsAcceptsInputTogglesPasswordAndTriggersNavigateToLogin() {
        var usernameValue by mutableStateOf("")
        var emailValue by mutableStateOf("")
        var passwordValue by mutableStateOf("")
        var navigateToLoginClicked = false

        composeRule.setContent {
            TernakKUTheme {
                RegisterContent(
                    uiState = AuthUiState(sessionStatus = SessionStatus.UNAUTHENTICATED),
                    username = usernameValue,
                    email = emailValue,
                    password = passwordValue,
                    onUsernameChange = { usernameValue = it },
                    onEmailChange = { emailValue = it },
                    onPasswordChange = { passwordValue = it },
                    onRegisterClick = {},
                    onNavigateToLogin = { navigateToLoginClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag(AuthTestTags.REGISTER_USERNAME_FIELD).assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_EMAIL_FIELD).assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_PASSWORD_FIELD).assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_SUBMIT_BUTTON).assertIsDisplayed().assertIsEnabled()

        composeRule.onNodeWithTag(AuthTestTags.REGISTER_USERNAME_FIELD).performTextInput("peternak01")
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_EMAIL_FIELD).performTextInput("peternak01@ternakku.local")
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_PASSWORD_FIELD).performTextInput("Password123")
        composeRule.waitForIdle()

        assertEquals("peternak01", usernameValue)
        assertEquals("peternak01@ternakku.local", emailValue)
        assertEquals("Password123", passwordValue)

        composeRule.onNodeWithContentDescription("Tampilkan password").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("Sembunyikan password").assertIsDisplayed()

        composeRule.onNodeWithTag(AuthTestTags.REGISTER_NAVIGATE_LOGIN)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(navigateToLoginClicked)
    }

    @Test
    fun registerContent_displaysValidationErrorsLoadingAndSuccessBanner() {
        composeRule.setContent {
            TernakKUTheme {
                RegisterContent(
                    uiState = AuthUiState(
                        sessionStatus = SessionStatus.UNAUTHENTICATED,
                        isLoading = true,
                        usernameError = "Username minimal 3 karakter",
                        emailError = "Format email salah",
                        passwordError = "Password minimal 8 karakter",
                        errorMessage = "Email sudah digunakan",
                        isRegisterSuccess = true,
                        successMessage = "Registrasi Berhasil"
                    ),
                    username = "ab",
                    email = "bad",
                    password = "123",
                    onUsernameChange = {},
                    onEmailChange = {},
                    onPasswordChange = {},
                    onRegisterClick = {},
                    onNavigateToLogin = {}
                )
            }
        }

        composeRule.onNodeWithText("Username minimal 3 karakter").assertIsDisplayed()
        composeRule.onNodeWithText("Format email salah").assertIsDisplayed()
        composeRule.onNodeWithText("Password minimal 8 karakter").assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.AUTH_ERROR_BANNER).assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.AUTH_SUCCESS_BANNER).assertIsDisplayed()
        composeRule.onNodeWithText("Registrasi Berhasil").assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.AUTH_LOADING_INDICATOR).assertIsDisplayed()
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_SUBMIT_BUTTON).assertIsNotEnabled()
    }

    @Test
    fun registerScreen_invokesAuthViewModelRegisterAndPassesPrefilledEmailToLoginCallback() {
        var submittedUsername: String? = null
        var submittedEmail: String? = null
        var returnedPrefilledEmail: String? = null

        val fakeRepo = FakeUiAuthRepository(
            onRegisterHandler = { username, email, _ ->
                submittedUsername = username
                submittedEmail = email
                ApiResult.Success(
                    Account(id = "uuid-reg", username = username, email = email),
                    "Registrasi Berhasil"
                )
            }
        )
        val viewModel = AuthViewModel(authRepository = fakeRepo, dispatcher = Dispatchers.Unconfined)

        composeRule.setContent {
            TernakKUTheme {
                RegisterScreen(
                    authViewModel = viewModel,
                    onNavigateToLogin = { email -> returnedPrefilledEmail = email }
                )
            }
        }

        composeRule.onNodeWithTag(AuthTestTags.REGISTER_USERNAME_FIELD)
            .performScrollTo()
            .performTextInput("peternak_baru")
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_EMAIL_FIELD)
            .performScrollTo()
            .performTextInput("baru@ternakku.local")
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_PASSWORD_FIELD)
            .performScrollTo()
            .performTextInput("PasswordAman123")
        composeRule.onNodeWithTag(AuthTestTags.REGISTER_SUBMIT_BUTTON)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertEquals("peternak_baru", submittedUsername)
        assertEquals("baru@ternakku.local", submittedEmail)
        composeRule.onNodeWithTag(AuthTestTags.AUTH_SUCCESS_BANNER)
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag(AuthTestTags.REGISTER_NAVIGATE_LOGIN)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertEquals("baru@ternakku.local", returnedPrefilledEmail)
    }

    private class FakeUiAuthRepository(
        private val onRegisterHandler: suspend (String, String, String) -> ApiResult<Account> = { _, _, _ ->
            ApiResult.Error("Not configured")
        }
    ) : AuthRepository {
        private val token = MutableStateFlow<String?>(null)
        private val account = MutableStateFlow<Account?>(null)

        override val tokenFlow: Flow<String?> = token
        override val currentAccountFlow: Flow<Account?> = account

        override suspend fun register(username: String, email: String, password: String): ApiResult<Account> =
            onRegisterHandler(username, email, password)

        override suspend fun login(email: String, password: String): ApiResult<Account> =
            ApiResult.Error("Not configured")

        override suspend fun logout(): ApiResult<Unit> = ApiResult.Success(Unit)

        override suspend fun hasActiveSession(): Boolean = false
    }
}
