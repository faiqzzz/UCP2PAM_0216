package com.example.ternakku.ui.screen.hewan.detail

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

class HewanDetailViewModelTest {

    private val sampleHewan = Hewan(
        id = 1,
        nama = "Domba Garut",
        jenis = "Domba",
        tanggalLahir = "2024-01-15",
        harga = 3750000,
        status = StatusHewan.TERSEDIA
    )

    private val secondHewan = Hewan(
        id = 2,
        nama = "Sapi Limousin",
        jenis = "Sapi",
        tanggalLahir = "2023-08-10",
        harga = 25000000,
        status = StatusHewan.TERJUAL
    )

    @Test
    fun initialState_hasNoHewanAndIsNotLoading() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val viewModel = HewanDetailViewModel(FakeHewanRepository(), dispatcher, scope)

        val state = viewModel.uiState.value
        assertNull(state.hewanId)
        assertNull(state.hewan)
        assertFalse(state.isLoading)
        assertFalse(state.isRefreshing)
        assertNull(state.errorMessage)
        scope.cancel()
    }

    @Test
    fun loadDetailAndRefresh_transitionsStatesAndUpdatesHewan() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val loadGate = CompletableDeferred<ApiResult<Hewan>>()
        fakeRepo.onGetById = { id ->
            assertEquals(1, id)
            loadGate.await()
        }

        val viewModel = HewanDetailViewModel(fakeRepo, dispatcher, scope)
        viewModel.loadDetail(1)
        assertTrue(viewModel.uiState.value.isLoading)
        assertEquals(1, viewModel.uiState.value.hewanId)

        dispatcher.drain()
        loadGate.complete(ApiResult.Success(sampleHewan))
        dispatcher.drain()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(sampleHewan, viewModel.uiState.value.hewan)

        // Refresh detail
        val updated = sampleHewan.copy(harga = 4000000, status = StatusHewan.TERJUAL)
        val refreshGate = CompletableDeferred<ApiResult<Hewan>>()
        fakeRepo.onGetById = { refreshGate.await() }

        viewModel.refresh()
        assertTrue(viewModel.uiState.value.isRefreshing)
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(sampleHewan, viewModel.uiState.value.hewan)

        dispatcher.drain()
        refreshGate.complete(ApiResult.Success(updated))
        dispatcher.drain()

        assertFalse(viewModel.uiState.value.isRefreshing)
        assertEquals(4000000, viewModel.uiState.value.hewan?.harga)
        assertEquals(StatusHewan.TERJUAL, viewModel.uiState.value.hewan?.status)
        scope.cancel()
    }

    @Test
    fun loadDetail_404NotFoundAndDeleteDuplicateGuardAndCancellation() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        fakeRepo.onGetById = { ApiResult.Error("Hewan tidak ditemukan", httpCode = 404) }

        val viewModel = HewanDetailViewModel(fakeRepo, dispatcher, scope)
        viewModel.loadDetail(999)
        dispatcher.drain()

        assertTrue(viewModel.uiState.value.isNotFound)
        assertEquals("Hewan tidak ditemukan", viewModel.uiState.value.errorMessage)

        // Delete saat 404 / data null harus ditolak tanpa memanggil repository
        viewModel.deleteHewan()
        dispatcher.drain()
        assertEquals(0, fakeRepo.deleteCallCount)

        // Muat detail valid terlebih dahulu sebelum menguji delete + duplicate submission guard
        fakeRepo.onGetById = { ApiResult.Success(sampleHewan) }
        viewModel.loadDetail(1)
        dispatcher.drain()
        assertEquals(sampleHewan, viewModel.uiState.value.hewan)

        val deleteGate = CompletableDeferred<ApiResult<Unit>>()
        fakeRepo.onDelete = { deleteGate.await() }
        viewModel.deleteHewan()
        viewModel.deleteHewan()
        dispatcher.drain()
        assertEquals(1, fakeRepo.deleteCallCount)
        assertTrue(viewModel.uiState.value.isDeleting)

        deleteGate.complete(ApiResult.Success(Unit, "Data hewan berhasil dihapus"))
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isDeleting)
        assertTrue(viewModel.uiState.value.isDeleted)

        // Cancellation saat loadDetail
        val cancelledGate = CompletableDeferred<ApiResult<Hewan>>()
        fakeRepo.onGetById = { cancelledGate.await() }
        viewModel.loadDetail(1)
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isLoading)

        scope.cancel()
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun switchingIdWhileFirstRequestInFlight_staleResponseCannotOverwriteNewDetailAndCancellationKeepsLoading() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val gateId1 = CompletableDeferred<ApiResult<Hewan>>()
        val gateId2 = CompletableDeferred<ApiResult<Hewan>>()

        fakeRepo.onGetById = { id ->
            if (id == 1) {
                withContext(NonCancellable) { gateId1.await() }
            } else {
                gateId2.await()
            }
        }

        val viewModel = HewanDetailViewModel(fakeRepo, dispatcher, scope)

        // Mulai load ID 1
        viewModel.loadDetail(1)
        dispatcher.drain()
        assertEquals(1, viewModel.uiState.value.hewanId)

        // Ganti ke ID 2 sebelum ID 1 selesai
        viewModel.loadDetail(2)
        dispatcher.drain()
        assertEquals(2, viewModel.uiState.value.hewanId)
        assertTrue("New ID 2 loading state must stay active", viewModel.uiState.value.isLoading)

        // ID 2 selesai lebih dulu
        gateId2.complete(ApiResult.Success(secondHewan))
        dispatcher.drain()
        assertEquals(secondHewan, viewModel.uiState.value.hewan)
        assertFalse(viewModel.uiState.value.isLoading)

        // ID 1 selesai belakangan -> TIDAK BOLEH menimpa detail ID 2
        gateId1.complete(ApiResult.Success(sampleHewan))
        dispatcher.drain()
        assertEquals(2, viewModel.uiState.value.hewanId)
        assertEquals(secondHewan, viewModel.uiState.value.hewan)
        scope.cancel()
    }

    @Test
    fun concurrentLoadAndDelete_delayedLoadCannotResurrectDetailAfterDeleteSucceeds() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val delayedRefreshGate = CompletableDeferred<ApiResult<Hewan>>()
        var deletedId: Int? = null

        // 1. Muat detail awal hingga sukses agar delete diizinkan
        fakeRepo.onGetById = { ApiResult.Success(sampleHewan) }
        fakeRepo.onDelete = { id ->
            deletedId = id
            ApiResult.Success(Unit, "Data hewan berhasil dihapus")
        }

        val viewModel = HewanDetailViewModel(fakeRepo, dispatcher, scope)
        viewModel.loadDetail(1)
        dispatcher.drain()
        assertEquals(sampleHewan, viewModel.uiState.value.hewan)

        // 2. Jalankan refresh (detail tetap ada, request getHewanById tertunda non-cancellable)
        fakeRepo.onGetById = { withContext(NonCancellable) { delayedRefreshGate.await() } }
        viewModel.refresh()
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isRefreshing)

        // 3. Delete dijalankan saat refresh ID 1 masih tertunda
        viewModel.deleteHewan()
        dispatcher.drain()

        assertEquals(1, deletedId)
        assertTrue(viewModel.uiState.value.isDeleted)
        assertNull(viewModel.uiState.value.hewan)

        // 4. Refresh ID 1 yang tertunda akhirnya selesai -> TIDAK BOLEH menghidupkan kembali detail
        delayedRefreshGate.complete(ApiResult.Success(sampleHewan))
        dispatcher.drain()

        assertTrue(viewModel.uiState.value.isDeleted)
        assertNull(viewModel.uiState.value.hewan)
        scope.cancel()
    }

    @Test
    fun deleteHewan_blockedBeforeLoadWhileLoadingOnErrorAndOnNotFound_allowedOnlyAfterDetailLoaded() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val viewModel = HewanDetailViewModel(fakeRepo, dispatcher, scope)

        // 1. Sebelum loadDetail dipanggil
        viewModel.deleteHewan()
        dispatcher.drain()
        assertEquals(0, fakeRepo.deleteCallCount)

        // 2. Saat loadDetail masih loading (data null)
        val loadingGate = CompletableDeferred<ApiResult<Hewan>>()
        fakeRepo.onGetById = { loadingGate.await() }
        viewModel.loadDetail(1)
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.deleteHewan()
        dispatcher.drain()
        assertEquals(0, fakeRepo.deleteCallCount)

        // 3. Saat loadDetail gagal (error / 404)
        loadingGate.complete(ApiResult.Error("Hewan tidak ditemukan", httpCode = 404))
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isNotFound)

        viewModel.deleteHewan()
        dispatcher.drain()
        assertEquals(0, fakeRepo.deleteCallCount)

        // 4. Setelah detail berhasil dimuat -> delete diizinkan
        fakeRepo.onGetById = { ApiResult.Success(sampleHewan) }
        viewModel.loadDetail(1)
        dispatcher.drain()
        assertEquals(sampleHewan, viewModel.uiState.value.hewan)

        viewModel.deleteHewan()
        dispatcher.drain()
        assertEquals(1, fakeRepo.deleteCallCount)
        assertTrue(viewModel.uiState.value.isDeleted)
        scope.cancel()
    }

    @Test
    fun switchingIdWhileDeleteInFlight_staleDeleteResultCannotMarkNewIdAsDeleted() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val staleDeleteGate = CompletableDeferred<ApiResult<Unit>>()

        fakeRepo.onGetById = { id ->
            ApiResult.Success(if (id == 1) sampleHewan else secondHewan)
        }
        fakeRepo.onDelete = { _ ->
            withContext(NonCancellable) { staleDeleteGate.await() }
        }

        val viewModel = HewanDetailViewModel(fakeRepo, dispatcher, scope)
        viewModel.loadDetail(1)
        dispatcher.drain()

        // Mulai delete untuk ID 1
        viewModel.deleteHewan()
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isDeleting)

        // Pindah ke ID 2 sebelum delete ID 1 selesai
        viewModel.loadDetail(2)
        dispatcher.drain()
        assertEquals(2, viewModel.uiState.value.hewanId)
        assertEquals(secondHewan, viewModel.uiState.value.hewan)
        assertFalse(viewModel.uiState.value.isDeleting)
        assertFalse(viewModel.uiState.value.isDeleted)

        // Delete ID 1 selesai belakangan -> TIDAK BOLEH menandai ID 2 sebagai deleted
        staleDeleteGate.complete(ApiResult.Success(Unit, "Data hewan berhasil dihapus"))
        dispatcher.drain()

        assertEquals(2, viewModel.uiState.value.hewanId)
        assertEquals(secondHewan, viewModel.uiState.value.hewan)
        assertFalse("Stale delete for ID 1 must not mark ID 2 as deleted", viewModel.uiState.value.isDeleted)
        scope.cancel()
    }

    @Test
    fun deleteErrorUnauthorizedInvalidIdAndUnexpectedExceptions_handledConsistently() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val viewModel = HewanDetailViewModel(fakeRepo, dispatcher, scope)

        // Invalid ID tidak memanggil repository
        viewModel.loadDetail(0)
        dispatcher.drain()
        assertEquals(0, fakeRepo.getByIdCallCount)
        assertNotNull(viewModel.uiState.value.errorMessage)

        // Load ID valid lalu uji delete error 403 unauthorized
        fakeRepo.onGetById = { ApiResult.Success(sampleHewan) }
        viewModel.loadDetail(1)
        dispatcher.drain()

        fakeRepo.onDelete = { ApiResult.Error("Token tidak valid atau kadaluarsa", 403, isUnauthorized = true) }
        viewModel.deleteHewan()
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isDeleting)
        assertFalse(viewModel.uiState.value.isDeleted)
        assertTrue(viewModel.uiState.value.isUnauthorized)
        assertEquals("Token tidak valid atau kadaluarsa", viewModel.uiState.value.errorMessage)

        // Unexpected exception pada delete dan load tetap memulihkan loading/deleting
        fakeRepo.onDelete = { throw IllegalStateException("Unexpected delete crash") }
        viewModel.deleteHewan()
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isDeleting)
        assertNotNull(viewModel.uiState.value.errorMessage)

        fakeRepo.onGetById = { throw IllegalStateException("Unexpected load crash") }
        viewModel.loadDetail(1)
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isLoading)
        assertNotNull(viewModel.uiState.value.errorMessage)
        scope.cancel()
    }
}
