package com.example.ternakku.ui.screen.hewan.form

import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.domain.validation.ValidatedHewanData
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

class HewanFormViewModelTest {

    @Test
    fun initialState_defaultsToCreateModeAndValidationErrorsPreventRepositoryCall() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val viewModel = HewanFormViewModel(fakeRepo, dispatcher, scope)

        assertEquals(HewanFormMode.CREATE, viewModel.uiState.value.mode)
        assertEquals(StatusHewan.TERSEDIA, viewModel.uiState.value.status)

        // Submit dengan input tidak valid
        viewModel.onNamaChange("   ")
        viewModel.onJenisChange("")
        viewModel.onHargaChange("0")
        viewModel.onTanggalLahirChange("15-01-2024")
        viewModel.submit()
        dispatcher.drain()

        assertEquals(0, fakeRepo.createCallCount)
        val state = viewModel.uiState.value
        assertNotNull(state.namaError)
        assertNotNull(state.jenisError)
        assertNotNull(state.hargaError)
        assertNotNull(state.tanggalLahirError)
        assertFalse(state.isSubmitting)
        scope.cancel()
    }

    @Test
    fun createMode_validSubmit_preventsDuplicateSubmissionAndSucceeds() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val submitGate = CompletableDeferred<ApiResult<Hewan>>()
        var capturedInput: ValidatedHewanData? = null

        fakeRepo.onCreate = { input ->
            capturedInput = input
            submitGate.await()
        }

        val viewModel = HewanFormViewModel(fakeRepo, dispatcher, scope)
        viewModel.onNamaChange("  Domba Garut  ")
        viewModel.onJenisChange(" Domba ")
        viewModel.onHargaChange("3500000")
        viewModel.onTanggalLahirChange("2024-01-15")
        viewModel.onStatusChange(StatusHewan.TERSEDIA)

        // Submit dua kali berturut-turut saat request masih berjalan
        viewModel.submit()
        viewModel.submit()
        dispatcher.drain()

        assertEquals(1, fakeRepo.createCallCount)
        assertTrue(viewModel.uiState.value.isSubmitting)
        assertEquals("Domba Garut", capturedInput?.nama)
        assertEquals(3500000, capturedInput?.harga)
        assertEquals("2024-01-15", capturedInput?.tanggalLahir)

        val createdHewan = Hewan(10, "Domba Garut", "Domba", "2024-01-15", 3500000, StatusHewan.TERSEDIA)
        submitGate.complete(ApiResult.Success(createdHewan, "Data berhasil ditambahkan!"))
        dispatcher.drain()

        val finalState = viewModel.uiState.value
        assertFalse(finalState.isSubmitting)
        assertTrue(finalState.isSubmitSuccess)
        assertEquals(createdHewan, finalState.submittedHewan)
        assertEquals("Data berhasil ditambahkan!", finalState.successMessage)
        scope.cancel()
    }

    @Test
    fun editMode_loadsInitialDataAndSubmitsUpdateAndPreservesInputOnError() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val existing = Hewan(5, "Sapi Bali", "Sapi", "2023-06-01", 18000000, StatusHewan.TERSEDIA)
        fakeRepo.onGetById = { ApiResult.Success(existing) }

        val viewModel = HewanFormViewModel(fakeRepo, dispatcher, scope)
        viewModel.initializeForEdit(5)
        dispatcher.drain()

        val loadedState = viewModel.uiState.value
        assertEquals(HewanFormMode.EDIT, loadedState.mode)
        assertEquals(5, loadedState.editingId)
        assertEquals("Sapi Bali", loadedState.nama)
        assertEquals("18000000", loadedState.hargaInput)
        assertEquals("2023-06-01", loadedState.tanggalLahirInput)

        // Update gagal dari backend -> input pengguna tidak boleh hilang
        fakeRepo.onUpdate = { _, _ -> ApiResult.Error("Hewan tidak ditemukan", httpCode = 400) }
        viewModel.onHargaChange("19500000")
        viewModel.onClearTanggalLahir()
        viewModel.onStatusChange(StatusHewan.TERJUAL)
        viewModel.submit()
        dispatcher.drain()

        assertEquals(1, fakeRepo.updateCallCount)
        assertEquals("Hewan tidak ditemukan", viewModel.uiState.value.errorMessage)
        assertEquals("19500000", viewModel.uiState.value.hargaInput)
        assertEquals("", viewModel.uiState.value.tanggalLahirInput)

        // Update berhasil pada percobaan berikutnya
        val updated = existing.copy(harga = 19500000, tanggalLahir = null, status = StatusHewan.TERJUAL)
        fakeRepo.onUpdate = { id, input ->
            assertEquals(5, id)
            assertNull(input.tanggalLahir)
            assertEquals(StatusHewan.TERJUAL, input.status)
            ApiResult.Success(updated, "Update berhasil")
        }
        viewModel.submit()
        dispatcher.drain()

        assertTrue(viewModel.uiState.value.isSubmitSuccess)
        assertEquals("Update berhasil", viewModel.uiState.value.successMessage)
        scope.cancel()
    }

    @Test
    fun submit_cancellationDuringInFlightRequest_resetsSubmittingFlag() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val gate = CompletableDeferred<ApiResult<Hewan>>()
        fakeRepo.onCreate = { gate.await() }

        val viewModel = HewanFormViewModel(fakeRepo, dispatcher, scope)
        viewModel.onNamaChange("Kambing Boer")
        viewModel.onJenisChange("Kambing")
        viewModel.onHargaChange("4200000")

        viewModel.submit()
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isSubmitting)

        scope.cancel()
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isSubmitting)
    }

    @Test
    fun switchingBetweenEditAndCreateWhileRequestsInFlight_ignoresStaleResults() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val staleEditLoadGate = CompletableDeferred<ApiResult<Hewan>>()
        val staleCreateSubmitGate = CompletableDeferred<ApiResult<Hewan>>()

        fakeRepo.onGetById = { id ->
            if (id == 5) {
                withContext(NonCancellable) { staleEditLoadGate.await() }
            } else {
                ApiResult.Success(Hewan(id, "Sapi Baru", "Sapi", null, 20000000, StatusHewan.TERSEDIA))
            }
        }
        fakeRepo.onCreate = { withContext(NonCancellable) { staleCreateSubmitGate.await() } }

        val viewModel = HewanFormViewModel(fakeRepo, dispatcher, scope)

        // 1. EDIT(5) sedang loading, lalu pindah ke CREATE
        viewModel.initializeForEdit(5)
        dispatcher.drain()
        viewModel.initializeForCreate()
        dispatcher.drain()

        // Stale load EDIT(5) selesai belakangan -> TIDAK BOLEH menimpa form CREATE
        staleEditLoadGate.complete(
            ApiResult.Success(Hewan(5, "Data Lama", "Domba", "2023-01-01", 3000000, StatusHewan.TERJUAL))
        )
        dispatcher.drain()
        assertEquals(HewanFormMode.CREATE, viewModel.uiState.value.mode)
        assertEquals("", viewModel.uiState.value.nama)

        // 2. CREATE submit sedang berjalan, lalu pindah ke EDIT(7)
        viewModel.onNamaChange("Kambing Baru")
        viewModel.onJenisChange("Kambing")
        viewModel.onHargaChange("4500000")
        viewModel.submit()
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isSubmitting)

        viewModel.initializeForEdit(7)
        dispatcher.drain()
        assertEquals(HewanFormMode.EDIT, viewModel.uiState.value.mode)
        assertEquals(7, viewModel.uiState.value.editingId)
        assertEquals("Sapi Baru", viewModel.uiState.value.nama)

        // Stale submit CREATE selesai belakangan -> TIDAK BOLEH menandai EDIT(7) sebagai submit sukses
        staleCreateSubmitGate.complete(
            ApiResult.Success(Hewan(99, "Kambing Baru", "Kambing", null, 4500000, StatusHewan.TERSEDIA))
        )
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isSubmitSuccess)
        assertEquals(7, viewModel.uiState.value.editingId)
        scope.cancel()
    }

    @Test
    fun switchingEditIdWhilePreviousLoadInFlight_staleEditLoadCannotOverwriteNewEditForm() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val gateId1 = CompletableDeferred<ApiResult<Hewan>>()
        val gateId2 = CompletableDeferred<ApiResult<Hewan>>()

        fakeRepo.onGetById = { id ->
            if (id == 1) withContext(NonCancellable) { gateId1.await() } else gateId2.await()
        }

        val viewModel = HewanFormViewModel(fakeRepo, dispatcher, scope)
        viewModel.initializeForEdit(1)
        dispatcher.drain()

        // Ganti ke EDIT ID 2 sebelum ID 1 selesai
        viewModel.initializeForEdit(2)
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isLoadingInitialData)
        assertEquals(2, viewModel.uiState.value.editingId)

        gateId2.complete(ApiResult.Success(Hewan(2, "Sapi Dua", "Sapi", "2024-03-03", 21000000, StatusHewan.TERSEDIA)))
        dispatcher.drain()
        assertEquals("Sapi Dua", viewModel.uiState.value.nama)
        assertFalse(viewModel.uiState.value.isLoadingInitialData)

        // ID 1 selesai belakangan -> TIDAK BOLEH menimpa form ID 2
        gateId1.complete(ApiResult.Success(Hewan(1, "Domba Satu", "Domba", "2022-01-01", 2500000, StatusHewan.TERJUAL)))
        dispatcher.drain()
        assertEquals(2, viewModel.uiState.value.editingId)
        assertEquals("Sapi Dua", viewModel.uiState.value.nama)
        assertEquals("21000000", viewModel.uiState.value.hargaInput)
        scope.cancel()
    }

    @Test
    fun editMode_preventsDuplicateSubmissionAndRejectsInvalidEditId() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val viewModel = HewanFormViewModel(fakeRepo, dispatcher, scope)

        // ID edit tidak valid (<= 0) langsung ditolak tanpa memanggil repository
        viewModel.initializeForEdit(0)
        dispatcher.drain()
        assertEquals(0, fakeRepo.getByIdCallCount)
        assertNotNull(viewModel.uiState.value.errorMessage)
        assertNull(viewModel.uiState.value.editingId)

        // Duplicate submission pada EDIT mode
        val existing = Hewan(5, "Domba Garut", "Domba", "2024-01-15", 3500000, StatusHewan.TERSEDIA)
        val updateGate = CompletableDeferred<ApiResult<Hewan>>()
        fakeRepo.onGetById = { ApiResult.Success(existing) }
        fakeRepo.onUpdate = { _, _ -> updateGate.await() }

        viewModel.initializeForEdit(5)
        dispatcher.drain()

        viewModel.submit()
        viewModel.submit()
        dispatcher.drain()

        assertEquals(1, fakeRepo.updateCallCount)
        assertTrue(viewModel.uiState.value.isSubmitting)

        updateGate.complete(ApiResult.Success(existing, "Update berhasil"))
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isSubmitting)
        assertTrue(viewModel.uiState.value.isSubmitSuccess)
        scope.cancel()
    }

    @Test
    fun submit_snapshotsInputAtSubmitTimeAndRecoversFromUnexpectedExceptions() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        val createGate = CompletableDeferred<ApiResult<Hewan>>()
        var submittedName: String? = null

        fakeRepo.onCreate = { input ->
            submittedName = input.nama
            createGate.await()
        }

        val viewModel = HewanFormViewModel(fakeRepo, dispatcher, scope)
        viewModel.onNamaChange("Sapi Snapshot")
        viewModel.onJenisChange("Sapi")
        viewModel.onHargaChange("18000000")

        viewModel.submit()
        // Ubah teks sesudah submit dimulai -> payload yang dikirim tetap snapshot saat submit
        viewModel.onNamaChange("Sapi Diubah Saat Loading")
        dispatcher.drain()
        assertEquals("Sapi Snapshot", submittedName)

        createGate.complete(ApiResult.Success(Hewan(12, "Sapi Snapshot", "Sapi", null, 18000000, StatusHewan.TERSEDIA)))
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isSubmitSuccess)

        // Unexpected exception pada initializeForEdit & submit tetap memulihkan state dan menjaga input
        fakeRepo.onGetById = { throw IllegalStateException("Unexpected init crash") }
        viewModel.initializeForEdit(8)
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isLoadingInitialData)
        assertNotNull(viewModel.uiState.value.errorMessage)

        viewModel.initializeForCreate()
        viewModel.onNamaChange("Domba Tetap Ada")
        viewModel.onJenisChange("Domba")
        viewModel.onHargaChange("3000000")
        fakeRepo.onCreate = { throw IllegalStateException("Unexpected submit crash") }
        viewModel.submit()
        dispatcher.drain()

        assertFalse(viewModel.uiState.value.isSubmitting)
        assertNotNull(viewModel.uiState.value.errorMessage)
        assertEquals("Domba Tetap Ada", viewModel.uiState.value.nama)
        assertEquals("3000000", viewModel.uiState.value.hargaInput)
        scope.cancel()
    }

    @Test
    fun editMode_blocksSubmitWhenInitialLoadFails_clearsErrorOnClearTanggalLahir_andAllowsSubmitAfterLoadSucceeds() {
        val dispatcher = ManualQueueDispatcher()
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val fakeRepo = FakeHewanRepository()
        fakeRepo.onGetById = { ApiResult.Error("Gagal memuat detail hewan", httpCode = 500) }

        val viewModel = HewanFormViewModel(fakeRepo, dispatcher, scope)

        // 1. Initial load EDIT gagal -> isInitialDataLoaded harus false
        viewModel.initializeForEdit(5)
        dispatcher.drain()
        assertFalse(viewModel.uiState.value.isInitialDataLoaded)
        assertEquals("Gagal memuat detail hewan", viewModel.uiState.value.errorMessage)

        // 2. onClearTanggalLahir membersihkan errorMessage secara konsisten
        viewModel.onClearTanggalLahir()
        assertNull(viewModel.uiState.value.errorMessage)

        // 3. Meski user mengisi seluruh field valid, submit EDIT harus ditolak karena initial load belum berhasil
        viewModel.onNamaChange("Sapi Valid")
        viewModel.onJenisChange("Sapi")
        viewModel.onHargaChange("20000000")
        viewModel.submit()
        dispatcher.drain()

        assertEquals("Update repository must NOT be called when initial load failed", 0, fakeRepo.updateCallCount)
        assertNotNull(viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isSubmitSuccess)

        // 4. Initial load EDIT berhasil -> isInitialDataLoaded menjadi true dan submit diizinkan
        val existing = Hewan(5, "Sapi Bali", "Sapi", "2024-01-10", 19000000, StatusHewan.TERSEDIA)
        fakeRepo.onGetById = { ApiResult.Success(existing) }
        fakeRepo.onUpdate = { id, input ->
            assertEquals(5, id)
            ApiResult.Success(existing.copy(nama = input.nama), "Update berhasil")
        }

        viewModel.initializeForEdit(5)
        dispatcher.drain()
        assertTrue(viewModel.uiState.value.isInitialDataLoaded)

        viewModel.onNamaChange("Sapi Bali Unggul")
        viewModel.submit()
        dispatcher.drain()

        assertEquals(1, fakeRepo.updateCallCount)
        assertTrue(viewModel.uiState.value.isSubmitSuccess)

        // 5. Pindah kembali ke CREATE me-reset isInitialDataLoaded menjadi false
        viewModel.initializeForCreate()
        assertEquals(HewanFormMode.CREATE, viewModel.uiState.value.mode)
        assertFalse(viewModel.uiState.value.isInitialDataLoaded)
        scope.cancel()
    }
}
