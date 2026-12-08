package com.example.ternakku.ui.screen.hewan.list

import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.ui.FakeHewanRepository
import com.example.ternakku.ui.ManualQueueDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HewanListViewModelTest {

    private val sampleList = listOf(
        Hewan(1, "Domba Garut", "Domba", "2024-01-15", 3750000, StatusHewan.TERJUAL),
        Hewan(2, "Sapi Limousin", "Sapi", "2023-08-10", 25000000, StatusHewan.TERSEDIA),
        Hewan(3, "Kambing Etawa", "Kambing", null, 4500000, StatusHewan.TERSEDIA)
    )

    @Test
    fun initialState_isEmptyAndNotLoading() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val viewModel = HewanListViewModel(FakeHewanRepository(), dispatcher, scope)

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.isRefreshing)
        assertFalse(state.hasLoaded)
        assertTrue(state.allItems.isEmpty())
        assertTrue(state.filteredItems.isEmpty())
        assertNull(state.errorMessage)
        scope.cancel()
    }

    @Test
    fun loadHewan_transitionsLoadingToSuccessAndSupportsSearchAndStatusFilterKeepingOriginalData() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val gate = CompletableDeferred<ApiResult<List<Hewan>>>()
        fakeRepo.onGetAll = { gate.await() }

        val viewModel = HewanListViewModel(fakeRepo, dispatcher, scope)
        viewModel.loadHewan()
        assertTrue(viewModel.uiState.value.isLoading)

        dispatcher.drain()
        gate.complete(ApiResult.Success(sampleList, "Data berhasil diambil!"))
        dispatcher.drain()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.hasLoaded)
        assertEquals(3, viewModel.uiState.value.allItems.size)
        assertEquals(3, viewModel.uiState.value.filteredItems.size)

        // Search berdasarkan jenis (case-insensitive)
        viewModel.onSearchQueryChange("sapi")
        assertEquals(3, viewModel.uiState.value.allItems.size)
        assertEquals(1, viewModel.uiState.value.filteredItems.size)
        assertEquals("Sapi Limousin", viewModel.uiState.value.filteredItems.first().nama)

        // Filter status saja
        viewModel.onSearchQueryChange("")
        viewModel.onStatusFilterChange(StatusHewan.TERSEDIA)
        assertEquals(3, viewModel.uiState.value.allItems.size)
        assertEquals(2, viewModel.uiState.value.filteredItems.size)

        // Kombinasi search + status filter
        viewModel.onSearchQueryChange("etawa")
        assertEquals(1, viewModel.uiState.value.filteredItems.size)
        assertEquals(3, viewModel.uiState.value.filteredItems.first().id)

        // Clear filters mengembalikan seluruh data asli
        viewModel.clearFilters()
        assertEquals(3, viewModel.uiState.value.filteredItems.size)
        assertEquals("", viewModel.uiState.value.searchQuery)
        assertNull(viewModel.uiState.value.selectedStatus)
        scope.cancel()
    }

    @Test
    fun refresh_setsRefreshingFlagPreservesExistingDataAndUpdatesList() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        fakeRepo.onGetAll = { ApiResult.Success(sampleList.take(1)) }

        val viewModel = HewanListViewModel(fakeRepo, dispatcher, scope)
        viewModel.loadHewan()
        dispatcher.drain()
        assertEquals(1, viewModel.uiState.value.allItems.size)

        val refreshGate = CompletableDeferred<ApiResult<List<Hewan>>>()
        fakeRepo.onGetAll = { refreshGate.await() }

        viewModel.refresh()
        assertTrue(viewModel.uiState.value.isRefreshing)
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(1, viewModel.uiState.value.allItems.size)

        dispatcher.drain()
        refreshGate.complete(ApiResult.Success(sampleList))
        dispatcher.drain()

        assertFalse(viewModel.uiState.value.isRefreshing)
        assertEquals(3, viewModel.uiState.value.allItems.size)
        scope.cancel()
    }

    @Test
    fun loadHewan_repositoryErrorAndCancellation_updatesStateCorrectly() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        fakeRepo.onGetAll = { ApiResult.Error("Token tidak valid atau kadaluarsa", 403, isUnauthorized = true) }

        val viewModel = HewanListViewModel(fakeRepo, dispatcher, scope)
        viewModel.loadHewan()
        dispatcher.drain()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Token tidak valid atau kadaluarsa", viewModel.uiState.value.errorMessage)
        assertTrue(viewModel.uiState.value.isUnauthorized)

        // Uji cancellation saat load sedang berlangsung
        val suspendedGate = CompletableDeferred<ApiResult<List<Hewan>>>()
        fakeRepo.onGetAll = { suspendedGate.await() }
        viewModel.loadHewan()
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isLoading)

        scope.cancel()
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun overlappingLoadRequests_staleNonCancellableResultCannotOverwriteNewerResult() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val gate1 = CompletableDeferred<ApiResult<List<Hewan>>>()
        val gate2 = CompletableDeferred<ApiResult<List<Hewan>>>()
        var callIndex = 0

        fakeRepo.onGetAll = {
            callIndex++
            if (callIndex == 1) {
                // Request 1 disimulasikan non-cancellable agar benar-benar selesai belakangan
                withContext(NonCancellable) { gate1.await() }
            } else {
                gate2.await()
            }
        }

        val viewModel = HewanListViewModel(fakeRepo, dispatcher, scope)

        // Mulai Request 1
        viewModel.loadHewan()
        dispatcher.drain()

        // Mulai Request 2 sebelum Request 1 selesai
        viewModel.loadHewan()
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isLoading)

        // Request 2 selesai lebih dulu dengan data terbaru
        val newerList = listOf(Hewan(99, "Sapi Terbaru", "Sapi", "2025-01-01", 30000000, StatusHewan.TERSEDIA))
        gate2.complete(ApiResult.Success(newerList))
        dispatcher.drain()
        assertEquals(newerList, viewModel.uiState.value.allItems)
        assertFalse(viewModel.uiState.value.isLoading)

        // Request 1 selesai belakangan dengan data lama -> TIDAK BOLEH menimpa state Request 2
        val staleList = listOf(Hewan(1, "Data Lama", "Domba", null, 1000000, StatusHewan.TERJUAL))
        gate1.complete(ApiResult.Success(staleList))
        dispatcher.drain()

        assertEquals(newerList, viewModel.uiState.value.allItems)
        assertEquals(newerList, viewModel.uiState.value.filteredItems)
        scope.cancel()
    }

    @Test
    fun cancellingOldLoadRequest_doesNotClearLoadingOrRefreshingStateOfNewerRequest() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val gate1 = CompletableDeferred<ApiResult<List<Hewan>>>()
        val gate2 = CompletableDeferred<ApiResult<List<Hewan>>>()
        var callIndex = 0

        fakeRepo.onGetAll = {
            callIndex++
            if (callIndex == 1) gate1.await() else gate2.await()
        }

        val viewModel = HewanListViewModel(fakeRepo, dispatcher, scope)
        viewModel.loadHewan()
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isLoading)

        // Mulai refresh baru -> membatalkan Request 1
        viewModel.refresh()
        dispatcher.drain()

        // Setelah cancellation Request 1 diproses, isRefreshing milik Request 2 WAJIB tetap true
        assertTrue("Request 2 refreshing state must stay active", viewModel.uiState.value.isRefreshing)
        assertFalse(viewModel.uiState.value.isLoading)

        gate2.complete(ApiResult.Success(sampleList))
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isRefreshing)
        assertEquals(3, viewModel.uiState.value.allItems.size)
        scope.cancel()
    }

    @Test
    fun refreshFailure_keepsPreviouslyLoadedDataIntact() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        fakeRepo.onGetAll = { ApiResult.Success(sampleList) }

        val viewModel = HewanListViewModel(fakeRepo, dispatcher, scope)
        viewModel.loadHewan()
        dispatcher.drain()
        assertEquals(3, viewModel.uiState.value.allItems.size)

        fakeRepo.onGetAll = { ApiResult.Error("Koneksi ke server habis waktu (timeout).") }
        viewModel.refresh()
        dispatcher.drain()

        val state = viewModel.uiState.value
        assertFalse(state.isRefreshing)
        assertEquals("Koneksi ke server habis waktu (timeout).", state.errorMessage)
        assertEquals("Existing items must be preserved on failed refresh", 3, state.allItems.size)
        assertEquals(3, state.filteredItems.size)
        scope.cancel()
    }

    @Test
    fun searchByJenisWithoutMatchingNama_andUnexpectedExceptionRecovery() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val distinctList = listOf(
            Hewan(10, "Si Belang", "Kambing", null, 3200000, StatusHewan.TERSEDIA),
            Hewan(11, "Bima", "Kerbau", null, 22000000, StatusHewan.TERJUAL)
        )
        fakeRepo.onGetAll = { ApiResult.Success(distinctList) }

        val viewModel = HewanListViewModel(fakeRepo, dispatcher, scope)
        viewModel.loadHewan()
        dispatcher.drain()

        // Cocok jenis ("Kerbau") tanpa cocok nama ("Bima")
        viewModel.onSearchQueryChange("kerbau")
        assertEquals(1, viewModel.uiState.value.filteredItems.size)
        assertEquals(11, viewModel.uiState.value.filteredItems.first().id)

        // Cocok nama ("Belang") tanpa cocok jenis ("Kambing")
        viewModel.onSearchQueryChange("belang")
        assertEquals(1, viewModel.uiState.value.filteredItems.size)
        assertEquals(10, viewModel.uiState.value.filteredItems.first().id)

        // Unexpected exception tidak boleh meninggalkan isLoading aktif
        fakeRepo.onGetAll = { throw IllegalStateException("Unexpected repository crash") }
        viewModel.loadHewan()
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isLoading)
        assertNotNull(viewModel.uiState.value.errorMessage)
        scope.cancel()
    }
}
