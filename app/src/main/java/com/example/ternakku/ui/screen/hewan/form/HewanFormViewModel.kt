package com.example.ternakku.ui.screen.hewan.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.domain.repository.HewanRepository
import com.example.ternakku.domain.validation.HewanValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HewanFormMode {
    CREATE,
    EDIT
}

data class HewanFormUiState(
    val mode: HewanFormMode = HewanFormMode.CREATE,
    val editingId: Int? = null,
    val isLoadingInitialData: Boolean = false,
    val isInitialDataLoaded: Boolean = false,
    val nama: String = "",
    val jenis: String = "",
    val hargaInput: String = "",
    val tanggalLahirInput: String = "",
    val status: StatusHewan = StatusHewan.TERSEDIA,
    val namaError: String? = null,
    val jenisError: String? = null,
    val hargaError: String? = null,
    val tanggalLahirError: String? = null,
    val statusError: String? = null,
    val isSubmitting: Boolean = false,
    val isSubmitSuccess: Boolean = false,
    val submittedHewan: Hewan? = null,
    val successMessage: String? = null,
    val errorMessage: String? = null,
    val isUnauthorized: Boolean = false
)

class HewanFormViewModel : ViewModel {

    private val hewanRepository: HewanRepository
    private val dispatcher: CoroutineDispatcher

    private val _uiState = MutableStateFlow(HewanFormUiState())
    val uiState: StateFlow<HewanFormUiState> = _uiState.asStateFlow()

    private var activeLoadJob: Job? = null
    private var activeSubmitJob: Job? = null
    private var formSessionGeneration: Long = 0L
    private var submitGeneration: Long = 0L

    constructor(
        hewanRepository: HewanRepository,
        dispatcher: CoroutineDispatcher = Dispatchers.Default
    ) : super() {
        this.hewanRepository = hewanRepository
        this.dispatcher = dispatcher
    }

    internal constructor(
        hewanRepository: HewanRepository,
        dispatcher: CoroutineDispatcher,
        viewModelScope: CoroutineScope
    ) : super(viewModelScope) {
        this.hewanRepository = hewanRepository
        this.dispatcher = dispatcher
    }

    fun initializeForCreate() {
        formSessionGeneration++
        submitGeneration++
        activeLoadJob?.cancel()
        activeSubmitJob?.cancel()
        _uiState.value = HewanFormUiState(mode = HewanFormMode.CREATE)
    }

    fun initializeForEdit(hewanId: Int) {
        val sessionGen = ++formSessionGeneration
        submitGeneration++
        activeLoadJob?.cancel()
        activeSubmitJob?.cancel()

        if (hewanId <= 0) {
            _uiState.value = HewanFormUiState(
                mode = HewanFormMode.EDIT,
                editingId = null,
                isLoadingInitialData = false,
                isInitialDataLoaded = false,
                errorMessage = "ID hewan tidak valid untuk pembaruan."
            )
            return
        }

        _uiState.value = HewanFormUiState(
            mode = HewanFormMode.EDIT,
            editingId = hewanId,
            isLoadingInitialData = true,
            isInitialDataLoaded = false
        )

        activeLoadJob = viewModelScope.launch(dispatcher) {
            try {
                when (val result = hewanRepository.getHewanById(hewanId)) {
                    is ApiResult.Success -> {
                        if (formSessionGeneration != sessionGen) return@launch
                        val hewan = result.data
                        _uiState.update { state ->
                            state.copy(
                                isLoadingInitialData = false,
                                isInitialDataLoaded = true,
                                nama = hewan.nama,
                                jenis = hewan.jenis,
                                hargaInput = hewan.harga.toString(),
                                tanggalLahirInput = hewan.tanggalLahir.orEmpty(),
                                status = hewan.status,
                                errorMessage = null,
                                isUnauthorized = false
                            )
                        }
                    }
                    is ApiResult.Error -> {
                        if (formSessionGeneration != sessionGen) return@launch
                        _uiState.update { state ->
                            state.copy(
                                isLoadingInitialData = false,
                                isInitialDataLoaded = false,
                                errorMessage = result.message,
                                isUnauthorized = result.isUnauthorized
                            )
                        }
                    }
                    ApiResult.Loading -> Unit
                }
            } catch (cancellation: CancellationException) {
                if (formSessionGeneration == sessionGen) {
                    _uiState.update { it.copy(isLoadingInitialData = false, isInitialDataLoaded = false) }
                }
                throw cancellation
            } catch (_: Exception) {
                if (formSessionGeneration == sessionGen) {
                    _uiState.update { state ->
                        state.copy(
                            isLoadingInitialData = false,
                            isInitialDataLoaded = false,
                            errorMessage = UNEXPECTED_ERROR_MESSAGE
                        )
                    }
                }
            }
        }
    }

    fun onNamaChange(value: String) {
        _uiState.update { it.copy(nama = value, namaError = null, errorMessage = null) }
    }

    fun onJenisChange(value: String) {
        _uiState.update { it.copy(jenis = value, jenisError = null, errorMessage = null) }
    }

    fun onHargaChange(value: String) {
        _uiState.update { it.copy(hargaInput = value, hargaError = null, errorMessage = null) }
    }

    fun onTanggalLahirChange(value: String) {
        _uiState.update { it.copy(tanggalLahirInput = value, tanggalLahirError = null, errorMessage = null) }
    }

    fun onClearTanggalLahir() {
        _uiState.update { it.copy(tanggalLahirInput = "", tanggalLahirError = null, errorMessage = null) }
    }

    fun onStatusChange(value: StatusHewan) {
        _uiState.update { it.copy(status = value, statusError = null, errorMessage = null) }
    }

    fun submit() {
        val snapshotState = _uiState.value
        if (snapshotState.isSubmitting ||
            snapshotState.isLoadingInitialData ||
            activeSubmitJob?.isActive == true
        ) {
            return
        }

        if (snapshotState.mode == HewanFormMode.EDIT) {
            val editId = snapshotState.editingId
            if (editId == null || editId <= 0) {
                _uiState.update { it.copy(errorMessage = "ID hewan tidak valid untuk pembaruan.") }
                return
            }
            if (!snapshotState.isInitialDataLoaded) {
                _uiState.update {
                    it.copy(errorMessage = "Data awal hewan belum berhasil dimuat. Muat ulang sebelum menyimpan.")
                }
                return
            }
        }

        val validation = HewanValidator.validate(
            nama = snapshotState.nama,
            jenis = snapshotState.jenis,
            hargaInput = snapshotState.hargaInput,
            tanggalLahirInput = snapshotState.tanggalLahirInput,
            statusInput = snapshotState.status.apiValue
        )

        val validatedData = validation.validatedData
        if (!validation.isValid || validatedData == null) {
            _uiState.update { state ->
                state.copy(
                    namaError = validation.namaError,
                    jenisError = validation.jenisError,
                    hargaError = validation.hargaError,
                    tanggalLahirError = validation.tanggalLahirError,
                    statusError = validation.statusError,
                    errorMessage = null,
                    isSubmitSuccess = false
                )
            }
            return
        }

        // Snapshot identitas sesi & mode pada saat submit dimulai
        val capturedSessionGen = formSessionGeneration
        val capturedSubmitGen = ++submitGeneration
        val snapshotMode = snapshotState.mode
        val snapshotEditingId = snapshotState.editingId

        _uiState.update { state ->
            state.copy(
                namaError = null,
                jenisError = null,
                hargaError = null,
                tanggalLahirError = null,
                statusError = null,
                isSubmitting = true,
                isSubmitSuccess = false,
                errorMessage = null,
                successMessage = null,
                isUnauthorized = false
            )
        }

        activeSubmitJob = viewModelScope.launch(dispatcher) {
            try {
                val result = when (snapshotMode) {
                    HewanFormMode.CREATE -> hewanRepository.createHewan(validatedData)
                    HewanFormMode.EDIT -> hewanRepository.updateHewan(
                        id = snapshotEditingId!!,
                        input = validatedData
                    )
                }

                if (!isCurrentSubmit(capturedSessionGen, capturedSubmitGen)) return@launch

                when (result) {
                    is ApiResult.Success -> {
                        _uiState.update { state ->
                            state.copy(
                                isSubmitting = false,
                                isSubmitSuccess = true,
                                submittedHewan = result.data,
                                successMessage = result.message,
                                errorMessage = null
                            )
                        }
                    }
                    is ApiResult.Error -> {
                        _uiState.update { state ->
                            state.copy(
                                isSubmitting = false,
                                isSubmitSuccess = false,
                                errorMessage = result.message,
                                isUnauthorized = result.isUnauthorized
                            )
                        }
                    }
                    ApiResult.Loading -> Unit
                }
            } catch (cancellation: CancellationException) {
                if (isCurrentSubmit(capturedSessionGen, capturedSubmitGen)) {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
                throw cancellation
            } catch (_: Exception) {
                if (isCurrentSubmit(capturedSessionGen, capturedSubmitGen)) {
                    _uiState.update { state ->
                        state.copy(
                            isSubmitting = false,
                            isSubmitSuccess = false,
                            errorMessage = UNEXPECTED_ERROR_MESSAGE
                        )
                    }
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun consumeSubmitSuccess() {
        _uiState.update { it.copy(isSubmitSuccess = false) }
    }

    private fun isCurrentSubmit(sessionGen: Long, submitGen: Long): Boolean {
        return formSessionGeneration == sessionGen && submitGeneration == submitGen
    }

    companion object {
        private const val UNEXPECTED_ERROR_MESSAGE =
            "Terjadi kesalahan yang tidak terduga. Silakan coba lagi."
    }
}
