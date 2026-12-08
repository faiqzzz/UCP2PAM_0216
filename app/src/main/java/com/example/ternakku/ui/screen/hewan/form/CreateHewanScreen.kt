package com.example.ternakku.ui.screen.hewan.form

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.ui.theme.TernakKUTheme

@Composable
fun CreateHewanScreen(
    viewModelFactory: ViewModelProvider.Factory,
    onNavigateBack: () -> Unit,
    onCreateSuccess: (Hewan?) -> Unit,
    modifier: Modifier = Modifier,
    onUnauthorized: () -> Unit = {}
) {
    val formViewModel: HewanFormViewModel = viewModel(factory = viewModelFactory)
    CreateHewanScreen(
        hewanFormViewModel = formViewModel,
        onNavigateBack = onNavigateBack,
        onCreateSuccess = onCreateSuccess,
        modifier = modifier,
        onUnauthorized = onUnauthorized
    )
}

@Composable
fun CreateHewanScreen(
    hewanFormViewModel: HewanFormViewModel,
    onNavigateBack: () -> Unit,
    onCreateSuccess: (Hewan?) -> Unit,
    modifier: Modifier = Modifier,
    onUnauthorized: () -> Unit = {}
) {
    val uiState by hewanFormViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        hewanFormViewModel.initializeForCreate()
    }

    LaunchedEffect(uiState.isSubmitSuccess) {
        if (uiState.isSubmitSuccess) {
            val createdHewan = uiState.submittedHewan
            hewanFormViewModel.consumeSubmitSuccess()
            onCreateSuccess(createdHewan)
        }
    }

    LaunchedEffect(uiState.isUnauthorized) {
        if (uiState.isUnauthorized) {
            onUnauthorized()
        }
    }

    HewanFormContent(
        uiState = uiState,
        title = "Tambah Hewan",
        submitButtonText = "Simpan Hewan",
        onNavigateBack = onNavigateBack,
        onNamaChange = hewanFormViewModel::onNamaChange,
        onJenisChange = hewanFormViewModel::onJenisChange,
        onHargaChange = hewanFormViewModel::onHargaChange,
        onTanggalLahirChange = hewanFormViewModel::onTanggalLahirChange,
        onClearTanggalLahir = hewanFormViewModel::onClearTanggalLahir,
        onStatusChange = hewanFormViewModel::onStatusChange,
        onSubmit = hewanFormViewModel::submit,
        onDismissError = hewanFormViewModel::clearError,
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
private fun CreateHewanScreenPreview() {
    TernakKUTheme {
        HewanFormContent(
            uiState = HewanFormUiState(mode = HewanFormMode.CREATE),
            title = "Tambah Hewan",
            submitButtonText = "Simpan Hewan",
            onNavigateBack = {},
            onNamaChange = {},
            onJenisChange = {},
            onHargaChange = {},
            onTanggalLahirChange = {},
            onClearTanggalLahir = {},
            onStatusChange = {},
            onSubmit = {},
            onDismissError = {}
        )
    }
}
