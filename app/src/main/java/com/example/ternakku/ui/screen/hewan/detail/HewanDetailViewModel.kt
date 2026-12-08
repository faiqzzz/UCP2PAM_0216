package com.example.ternakku.ui.screen.hewan.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.repository.HewanRepository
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

data class HewanDetailUiState(
    val hewanId: Int? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isDeleting: Boolean = false,
    val isDeleted: Boolean = false,
    val hewan: Hewan? = null,
    val errorMessage: String? = null,
    val isNotFound: Boolean = false,
    val isUnauthorized: Boolean = false,
    val successMessage: String? = null
)

class HewanDetailViewModel : ViewModel {

    private val hewanRepository: HewanRepository
    private val dispatcher: CoroutineDispatcher

    private val _uiState = MutableStateFlow(HewanDetailUiState())
    val uiState: StateFlow<HewanDetailUiState> = _uiState.asStateFlow()

    private var activeLoadJob: Job? = null
    private var activeDeleteJob: Job? = null
    private var loadGeneration: Long = 0L
    private var deleteGeneration: Long = 0L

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

    fun loadDetail(id: Int) {
        if (id <= 0) {
            loadGeneration++
            deleteGeneration++
            activeLoadJob?.cancel()
            activeDeleteJob?.cancel()
            _uiState.value = HewanDetailUiState(
                hewanId = null,
                errorMessage = "ID hewan tidak valid."
            )
            return
        }
        fetchDetail(id = id, isRefresh = false)
    }

    fun refresh() {
        val currentState = _uiState.value
        val currentId = currentState.hewanId ?: return
        if (currentId <= 0 || currentState.isDeleted) return
        fetchDetail(id = currentId, isRefresh = true)
    }

    fun deleteHewan() {
        val currentState = _uiState.value
        val targetId = currentState.hewanId ?: return
        val loadedHewan = currentState.hewan
        if (targetId <= 0 ||
            currentState.isLoading ||
            currentState.isNotFound ||
            loadedHewan == null ||
            loadedHewan.id != targetId ||
            currentState.isDeleting ||
            currentState.isDeleted ||
            activeDeleteJob?.isActive == true
        ) {
            return
        }

        // Batalkan request load yang sedang berjalan agar hasil load tertunda tidak menghidupkan detail
        loadGeneration++
        activeLoadJob?.cancel()

        val requestDeleteGen = ++deleteGeneration

        _uiState.update { state ->
            state.copy(
                isLoading = false,
                isRefreshing = false,
                isDeleting = true,
                errorMessage = null,
                successMessage = null
            )
        }

        activeDeleteJob = viewModelScope.launch(dispatcher) {
            try {
                when (val result = hewanRepository.deleteHewan(targetId)) {
                    is ApiResult.Success -> {
                        if (!isCurrentDeleteRequest(requestDeleteGen, targetId)) return@launch
                        loadGeneration++
                        activeLoadJob?.cancel()
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                isRefreshing = false,
                                isDeleting = false,
                                isDeleted = true,
                                hewan = null,
                                successMessage = result.message,
                                errorMessage = null,
                                isUnauthorized = false
                            )
                        }
                    }
                    is ApiResult.Error -> {
                        if (!isCurrentDeleteRequest(requestDeleteGen, targetId)) return@launch
                        _uiState.update { state ->
                            state.copy(
                                isDeleting = false,
                                errorMessage = result.message,
                                isUnauthorized = result.isUnauthorized
                            )
                        }
                    }
                    ApiResult.Loading -> Unit
                }
            } catch (cancellation: CancellationException) {
                if (isCurrentDeleteRequest(requestDeleteGen, targetId)) {
                    _uiState.update { it.copy(isDeleting = false) }
                }
                throw cancellation
            } catch (_: Exception) {
                if (isCurrentDeleteRequest(requestDeleteGen, targetId)) {
                    _uiState.update { state ->
                        state.copy(
                            isDeleting = false,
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

    private fun fetchDetail(id: Int, isRefresh: Boolean) {
        val isSwitchingId = _uiState.value.hewanId != id
        val requestLoadGen = ++loadGeneration
        activeLoadJob?.cancel()

        if (isSwitchingId) {
            deleteGeneration++
            activeDeleteJob?.cancel()
        }

        _uiState.update { state ->
            state.copy(
                hewanId = id,
                hewan = if (isSwitchingId) null else state.hewan,
                isLoading = !isRefresh,
                isRefreshing = isRefresh,
                isDeleting = if (isSwitchingId) false else state.isDeleting,
                isDeleted = if (isSwitchingId) false else state.isDeleted,
                errorMessage = null,
                successMessage = if (isSwitchingId) null else state.successMessage,
                isNotFound = false,
                isUnauthorized = false
            )
        }

        activeLoadJob = viewModelScope.launch(dispatcher) {
            try {
                when (val result = hewanRepository.getHewanById(id)) {
                    is ApiResult.Success -> {
                        if (!isCurrentLoadRequest(requestLoadGen, id)) return@launch
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                isRefreshing = false,
                                hewan = result.data,
                                errorMessage = null,
                                isNotFound = false,
                                isUnauthorized = false
                            )
                        }
                    }
                    is ApiResult.Error -> {
                        if (!isCurrentLoadRequest(requestLoadGen, id)) return@launch
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                isRefreshing = false,
                                errorMessage = result.message,
                                isNotFound = result.httpCode == 404,
                                isUnauthorized = result.isUnauthorized
                            )
                        }
                    }
                    ApiResult.Loading -> Unit
                }
            } catch (cancellation: CancellationException) {
                if (loadGeneration == requestLoadGen && _uiState.value.hewanId == id) {
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
                }
                throw cancellation
            } catch (_: Exception) {
                if (isCurrentLoadRequest(requestLoadGen, id)) {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = UNEXPECTED_ERROR_MESSAGE
                        )
                    }
                }
            }
        }
    }

    private fun isCurrentLoadRequest(requestLoadGen: Long, targetId: Int): Boolean {
        val state = _uiState.value
        return loadGeneration == requestLoadGen &&
            state.hewanId == targetId &&
            !state.isDeleted
    }

    private fun isCurrentDeleteRequest(requestDeleteGen: Long, targetId: Int): Boolean {
        return deleteGeneration == requestDeleteGen && _uiState.value.hewanId == targetId
    }

    companion object {
        private const val UNEXPECTED_ERROR_MESSAGE =
            "Terjadi kesalahan yang tidak terduga. Silakan coba lagi."
    }
}
