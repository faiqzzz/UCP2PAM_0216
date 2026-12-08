package com.example.ternakku.ui.screen.hewan.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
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

/**
 * UI state daftar katalog hewan yang memisahkan data asli ([allItems])
 * dari hasil pencarian dan penyaringan ([filteredItems]).
 */
data class HewanListUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasLoaded: Boolean = false,
    val allItems: List<Hewan> = emptyList(),
    val filteredItems: List<Hewan> = emptyList(),
    val searchQuery: String = "",
    val selectedStatus: StatusHewan? = null,
    val errorMessage: String? = null,
    val isUnauthorized: Boolean = false
)

class HewanListViewModel : ViewModel {

    private val hewanRepository: HewanRepository
    private val dispatcher: CoroutineDispatcher

    private val _uiState = MutableStateFlow(HewanListUiState())
    val uiState: StateFlow<HewanListUiState> = _uiState.asStateFlow()

    private var activeLoadJob: Job? = null
    private var loadGeneration: Long = 0L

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

    fun loadHewan() {
        fetchHewan(isRefresh = false)
    }

    fun refresh() {
        fetchHewan(isRefresh = true)
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                filteredItems = applyFilters(
                    items = state.allItems,
                    query = query,
                    status = state.selectedStatus
                )
            )
        }
    }

    fun onStatusFilterChange(status: StatusHewan?) {
        _uiState.update { state ->
            state.copy(
                selectedStatus = status,
                filteredItems = applyFilters(
                    items = state.allItems,
                    query = state.searchQuery,
                    status = status
                )
            )
        }
    }

    fun clearFilters() {
        _uiState.update { state ->
            state.copy(
                searchQuery = "",
                selectedStatus = null,
                filteredItems = state.allItems
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun fetchHewan(isRefresh: Boolean) {
        val requestGeneration = ++loadGeneration
        activeLoadJob?.cancel()

        _uiState.update { state ->
            state.copy(
                isLoading = !isRefresh,
                isRefreshing = isRefresh,
                errorMessage = null,
                isUnauthorized = false
            )
        }

        activeLoadJob = viewModelScope.launch(dispatcher) {
            try {
                when (val result = hewanRepository.getAllHewan()) {
                    is ApiResult.Success -> {
                        if (loadGeneration != requestGeneration) return@launch
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                isRefreshing = false,
                                hasLoaded = true,
                                allItems = result.data,
                                filteredItems = applyFilters(
                                    items = result.data,
                                    query = state.searchQuery,
                                    status = state.selectedStatus
                                ),
                                errorMessage = null,
                                isUnauthorized = false
                            )
                        }
                    }
                    is ApiResult.Error -> {
                        if (loadGeneration != requestGeneration) return@launch
                        // Refresh/load gagal tetap mempertahankan allItems & filteredItems sebelumnya
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                isRefreshing = false,
                                errorMessage = result.message,
                                isUnauthorized = result.isUnauthorized
                            )
                        }
                    }
                    ApiResult.Loading -> Unit
                }
            } catch (cancellation: CancellationException) {
                // Hanya reset loading jika tidak ada request lebih baru yang sedang aktif
                if (loadGeneration == requestGeneration) {
                    _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
                }
                throw cancellation
            } catch (_: Exception) {
                if (loadGeneration == requestGeneration) {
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

    private fun applyFilters(
        items: List<Hewan>,
        query: String,
        status: StatusHewan?
    ): List<Hewan> {
        val normalizedQuery = query.trim()
        if (normalizedQuery.isEmpty() && status == null) {
            return items
        }

        return items.filter { hewan ->
            val matchesQuery = normalizedQuery.isEmpty() ||
                hewan.nama.contains(normalizedQuery, ignoreCase = true) ||
                hewan.jenis.contains(normalizedQuery, ignoreCase = true)
            val matchesStatus = status == null || hewan.status == status
            matchesQuery && matchesStatus
        }
    }

    companion object {
        private const val UNEXPECTED_ERROR_MESSAGE =
            "Terjadi kesalahan yang tidak terduga. Silakan coba lagi."
    }
}
