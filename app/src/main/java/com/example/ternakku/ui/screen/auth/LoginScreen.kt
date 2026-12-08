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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ternakku.ui.screen.auth.components.AuthErrorMessage
import com.example.ternakku.ui.screen.auth.components.AuthHeader
import com.example.ternakku.ui.screen.auth.components.AuthPrimaryButton
import com.example.ternakku.ui.screen.auth.components.AuthTestTags
import com.example.ternakku.ui.screen.auth.components.AuthTextField
import com.example.ternakku.ui.screen.auth.components.PasswordTextField
import com.example.ternakku.ui.theme.TernakKUTheme

@Composable
fun LoginScreen(
    viewModelFactory: ViewModelProvider.Factory,
    onNavigateToRegister: () -> Unit,
    modifier: Modifier = Modifier,
    initialEmail: String = ""
) {
    val authViewModel: AuthViewModel = viewModel(factory = viewModelFactory)
    LoginScreen(
        authViewModel = authViewModel,
        onNavigateToRegister = onNavigateToRegister,
        modifier = modifier,
        initialEmail = initialEmail
    )
}

@Composable
fun LoginScreen(
    authViewModel: AuthViewModel,
    onNavigateToRegister: () -> Unit,
    modifier: Modifier = Modifier,
    initialEmail: String = ""
) {
    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()
    var email by rememberSaveable(initialEmail) { mutableStateOf(initialEmail) }
    var password by remember { mutableStateOf("") }

    LoginContent(
        uiState = uiState,
        email = email,
        password = password,
        onEmailChange = { newValue ->
            email = newValue
            if (uiState.emailError != null || uiState.passwordError != null) {
                authViewModel.clearFieldErrors()
            }
            if (uiState.errorMessage != null) {
                authViewModel.clearMessages()
            }
        },
        onPasswordChange = { newValue ->
            password = newValue
            if (uiState.emailError != null || uiState.passwordError != null) {
                authViewModel.clearFieldErrors()
            }
            if (uiState.errorMessage != null) {
                authViewModel.clearMessages()
            }
        },
        onLoginClick = {
            authViewModel.login(email = email, password = password)
        },
        onNavigateToRegister = {
            authViewModel.clearFieldErrors()
            authViewModel.clearMessages()
            onNavigateToRegister()
        },
        modifier = modifier
    )
}

@Composable
fun LoginContent(
    uiState: AuthUiState,
    email: String,
    password: String,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onLoginClick: () -> Unit,
    onNavigateToRegister: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()

    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AuthHeader(
                    title = "Masuk ke Akun",
                    subtitle = "Kelola data dan katalog hewan ternak TernakKU Anda."
                )

                Spacer(modifier = Modifier.height(4.dp))

                uiState.errorMessage?.let { message ->
                    AuthErrorMessage(message = message)
                }

                AuthTextField(
                    value = email,
                    onValueChange = onEmailChange,
                    label = "Email",
                    placeholder = "contoh@email.com",
                    errorMessage = uiState.emailError,
                    enabled = !uiState.isLoading,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    fieldTestTag = AuthTestTags.LOGIN_EMAIL_FIELD
                )

                PasswordTextField(
                    value = password,
                    onValueChange = onPasswordChange,
                    label = "Password",
                    placeholder = "Masukkan password Anda",
                    errorMessage = uiState.passwordError,
                    enabled = !uiState.isLoading,
                    imeAction = ImeAction.Done,
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            if (!uiState.isLoading) {
                                onLoginClick()
                            }
                        }
                    ),
                    fieldTestTag = AuthTestTags.LOGIN_PASSWORD_FIELD
                )

                Spacer(modifier = Modifier.height(4.dp))

                AuthPrimaryButton(
                    text = "Masuk",
                    loadingText = "Memproses...",
                    isLoading = uiState.isLoading,
                    onClick = {
                        focusManager.clearFocus()
                        onLoginClick()
                    },
                    buttonTestTag = AuthTestTags.LOGIN_SUBMIT_BUTTON
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Belum punya akun?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onNavigateToRegister,
                        enabled = !uiState.isLoading,
                        modifier = Modifier.testTag(AuthTestTags.LOGIN_NAVIGATE_REGISTER)
                    ) {
                        Text(text = "Daftar")
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginContentPreview() {
    TernakKUTheme {
        LoginContent(
            uiState = AuthUiState(sessionStatus = SessionStatus.UNAUTHENTICATED),
            email = "peternak@ternakku.id",
            password = "",
            onEmailChange = {},
            onPasswordChange = {},
            onLoginClick = {},
            onNavigateToRegister = {}
        )
    }
}
