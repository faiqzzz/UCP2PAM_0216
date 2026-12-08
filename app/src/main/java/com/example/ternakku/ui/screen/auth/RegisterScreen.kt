package com.example.ternakku.ui.screen.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ternakku.R
import com.example.ternakku.ui.screen.auth.components.AuthBrandHero
import com.example.ternakku.ui.screen.auth.components.AuthErrorMessage
import com.example.ternakku.ui.screen.auth.components.AuthHeader
import com.example.ternakku.ui.screen.auth.components.AuthPrimaryButton
import com.example.ternakku.ui.screen.auth.components.AuthSuccessMessage
import com.example.ternakku.ui.screen.auth.components.AuthTestTags
import com.example.ternakku.ui.screen.auth.components.AuthTextField
import com.example.ternakku.ui.screen.auth.components.PasswordTextField
import com.example.ternakku.ui.theme.TernakKUTheme

@Composable
fun RegisterScreen(
    viewModelFactory: ViewModelProvider.Factory,
    onNavigateToLogin: (prefilledEmail: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val authViewModel: AuthViewModel = viewModel(factory = viewModelFactory)
    RegisterScreen(
        authViewModel = authViewModel,
        onNavigateToLogin = onNavigateToLogin,
        modifier = modifier
    )
}

@Composable
fun RegisterScreen(
    authViewModel: AuthViewModel,
    onNavigateToLogin: (prefilledEmail: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()
    var username by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    RegisterContent(
        uiState = uiState,
        username = username,
        email = email,
        password = password,
        onUsernameChange = { newValue ->
            username = newValue
            if (uiState.usernameError != null || uiState.emailError != null || uiState.passwordError != null) {
                authViewModel.clearFieldErrors()
            }
            if (uiState.errorMessage != null) {
                authViewModel.clearMessages()
            }
        },
        onEmailChange = { newValue ->
            email = newValue
            if (uiState.usernameError != null || uiState.emailError != null || uiState.passwordError != null) {
                authViewModel.clearFieldErrors()
            }
            if (uiState.errorMessage != null) {
                authViewModel.clearMessages()
            }
        },
        onPasswordChange = { newValue ->
            password = newValue
            if (uiState.usernameError != null || uiState.emailError != null || uiState.passwordError != null) {
                authViewModel.clearFieldErrors()
            }
            if (uiState.errorMessage != null) {
                authViewModel.clearMessages()
            }
        },
        onRegisterClick = {
            authViewModel.register(
                username = username,
                email = email,
                password = password
            )
        },
        onNavigateToLogin = {
            val emailToCarry = if (uiState.isRegisterSuccess) email.trim() else ""
            authViewModel.consumeRegisterSuccess()
            authViewModel.clearFieldErrors()
            authViewModel.clearMessages()
            onNavigateToLogin(emailToCarry)
        },
        modifier = modifier
    )
}

@Composable
fun RegisterContent(
    uiState: AuthUiState,
    username: String,
    email: String,
    password: String,
    onUsernameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onRegisterClick: () -> Unit,
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    val hasGmailDotWarning = remember(email) {
        val trimmed = email.trim().lowercase()
        val atIndex = trimmed.indexOf('@')
        atIndex > 0 &&
            trimmed.substring(atIndex) == "@gmail.com" &&
            trimmed.substring(0, atIndex).contains('.')
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxSize()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                AuthBrandHero(
                    tagline = "Mulai kelola katalog ternakmu\ndengan lebih teratur",
                    showPastureIllustration = false
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        AuthHeader(
                            title = "Buat Akun Baru",
                            subtitle = "Daftarkan akun untuk mulai mengelola katalog hewan ternak Anda."
                        )

                        uiState.errorMessage?.let { message ->
                            AuthErrorMessage(message = message)
                        }

                        if (uiState.isRegisterSuccess) {
                            AuthSuccessMessage(
                                message = uiState.successMessage
                                    ?: "Registrasi berhasil. Silakan masuk menggunakan akun Anda."
                            )
                        }

                        AuthTextField(
                            value = username,
                            onValueChange = onUsernameChange,
                            label = "Username",
                            placeholder = "Minimal 3 karakter tanpa spasi",
                            errorMessage = uiState.usernameError,
                            enabled = !uiState.isLoading,
                            leadingIconRes = R.drawable.ic_person,
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            fieldTestTag = AuthTestTags.REGISTER_USERNAME_FIELD
                        )

                        AuthTextField(
                            value = email,
                            onValueChange = onEmailChange,
                            label = "Email",
                            placeholder = "contoh@email.com",
                            errorMessage = uiState.emailError,
                            helperText = if (hasGmailDotWarning) {
                                "Catatan: alamat @gmail.com akan disimpan tanpa titik oleh server."
                            } else {
                                null
                            },
                            enabled = !uiState.isLoading,
                            leadingIconRes = R.drawable.ic_email,
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            fieldTestTag = AuthTestTags.REGISTER_EMAIL_FIELD
                        )

                        PasswordTextField(
                            value = password,
                            onValueChange = onPasswordChange,
                            label = "Password",
                            placeholder = "Minimal 8 karakter",
                            errorMessage = uiState.passwordError,
                            helperText = "Minimal 8 karakter",
                            enabled = !uiState.isLoading,
                            leadingIconRes = R.drawable.ic_lock,
                            imeAction = ImeAction.Done,
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    if (!uiState.isLoading) {
                                        onRegisterClick()
                                    }
                                }
                            ),
                            fieldTestTag = AuthTestTags.REGISTER_PASSWORD_FIELD
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        AuthPrimaryButton(
                            text = "Daftar",
                            loadingText = "Mendaftarkan...",
                            isLoading = uiState.isLoading,
                            onClick = {
                                focusManager.clearFocus()
                                onRegisterClick()
                            },
                            buttonTestTag = AuthTestTags.REGISTER_SUBMIT_BUTTON
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (uiState.isRegisterSuccess) {
                                    "Akun siap digunakan."
                                } else {
                                    "Sudah punya akun?"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = onNavigateToLogin,
                                enabled = !uiState.isLoading,
                                modifier = Modifier.testTag(AuthTestTags.REGISTER_NAVIGATE_LOGIN)
                            ) {
                                Text(
                                    text = "Masuk",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RegisterContentPreview() {
    TernakKUTheme {
        RegisterContent(
            uiState = AuthUiState(sessionStatus = SessionStatus.UNAUTHENTICATED),
            username = "peternak01",
            email = "peternak@ternakku.id",
            password = "",
            onUsernameChange = {},
            onEmailChange = {},
            onPasswordChange = {},
            onRegisterClick = {},
            onNavigateToLogin = {}
        )
    }
}
