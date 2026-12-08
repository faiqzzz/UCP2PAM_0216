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
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.ui.theme.TernakKUTheme

@Composable
fun EditHewanScreen(
    hewanId: Int,
    viewModelFactory: ViewModelProvider.Factory,
    onNavigateBack: () -> Unit,
    onEditSuccess: (Hewan?) -> Unit,
    modifier: Modifier = Modifier,
    onUnauthorized: () -> Unit = {}
) {
    val formViewModel: HewanFormViewModel = viewModel(factory = viewModelFactory)
    EditHewanScreen(
        hewanId = hewanId,
        hewanFormViewModel = formViewModel,
        onNavigateBack = onNavigateBack,
        onEditSuccess = onEditSuccess,
        modifier = modifier,
        onUnauthorized = onUnauthorized
    )
}

@Composable
fun EditHewanScreen(
    hewanId: Int,
    hewanFormViewModel: HewanFormViewModel,
    onNavigateBack: () -> Unit,
    onEditSuccess: (Hewan?) -> Unit,
    modifier: Modifier = Modifier,
    onUnauthorized: () -> Unit = {}
) {
    val uiState by hewanFormViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(hewanId) {
        hewanFormViewModel.initializeForEdit(hewanId)
    }

    LaunchedEffect(uiState.isSubmitSuccess) {
        if (uiState.isSubmitSuccess) {
            val updatedHewan = uiState.submittedHewan
            hewanFormViewModel.consumeSubmitSuccess()
            onEditSuccess(updatedHewan)
        }
    }

    LaunchedEffect(uiState.isUnauthorized) {
        if (uiState.isUnauthorized) {
            onUnauthorized()
        }
    }

    HewanFormContent(
        uiState = uiState,
        title = "Edit Hewan",
        submitButtonText = "Simpan Perubahan",
        onNavigateBack = onNavigateBack,
        onNamaChange = hewanFormViewModel::onNamaChange,
        onJenisChange = hewanFormViewModel::onJenisChange,
        onHargaChange = hewanFormViewModel::onHargaChange,
        onTanggalLahirChange = hewanFormViewModel::onTanggalLahirChange,
        onClearTanggalLahir = hewanFormViewModel::onClearTanggalLahir,
        onStatusChange = hewanFormViewModel::onStatusChange,
        onSubmit = hewanFormViewModel::submit,
        onDismissError = hewanFormViewModel::clearError,
        onRetryInitialLoad = { hewanFormViewModel.initializeForEdit(hewanId) },
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
private fun EditHewanScreenPreview() {
    TernakKUTheme {
        HewanFormContent(
            uiState = HewanFormUiState(
                mode = HewanFormMode.EDIT,
                editingId = 1,
                isInitialDataLoaded = true,
                nama = "Sapi Limosin Unggul",
                jenis = "Sapi",
                hargaInput = "25000000",
                tanggalLahirInput = "2023-05-15",
                status = StatusHewan.TERSEDIA
            ),
            title = "Edit Hewan",
            submitButtonText = "Simpan Perubahan",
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
