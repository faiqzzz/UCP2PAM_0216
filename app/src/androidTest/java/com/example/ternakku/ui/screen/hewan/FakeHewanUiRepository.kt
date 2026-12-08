package com.example.ternakku.ui.screen.hewan

import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.repository.HewanRepository
import com.example.ternakku.domain.validation.ValidatedHewanData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * In-memory fake [HewanRepository] khusus untuk Compose instrumented UI tests
 * agar pengujian layar Hewan deterministik tanpa menyentuh backend atau database.
 */
internal class FakeHewanUiRepository(
    initialItems: List<Hewan> = emptyList()
) : HewanRepository {

    private val items = initialItems.toMutableList()
    private var nextId = (initialItems.maxOfOrNull { it.id } ?: 0) + 1

    var getAllError: ApiResult.Error? = null
    var getByIdError: ApiResult.Error? = null
    var createError: ApiResult.Error? = null
    var updateError: ApiResult.Error? = null
    var deleteError: ApiResult.Error? = null

    val deletedIds = mutableListOf<Int>()
    val createdInputs = mutableListOf<ValidatedHewanData>()
    val updatedPairs = mutableListOf<Pair<Int, ValidatedHewanData>>()

    override suspend fun getAllHewan(): ApiResult<List<Hewan>> {
        getAllError?.let { return it }
        return ApiResult.Success(data = items.toList())
    }

    override suspend fun getHewanById(id: Int): ApiResult<Hewan> {
        getByIdError?.let { return it }
        val found = items.firstOrNull { it.id == id }
        return if (found != null) {
            ApiResult.Success(data = found)
        } else {
            ApiResult.Error(message = "Data hewan tidak ditemukan.", httpCode = 404)
        }
    }

    override suspend fun createHewan(input: ValidatedHewanData): ApiResult<Hewan> {
        createError?.let { return it }
        createdInputs.add(input)
        val created = Hewan(
            id = nextId++,
            nama = input.nama,
            jenis = input.jenis,
            tanggalLahir = input.tanggalLahir,
            harga = input.harga,
            status = input.status
        )
        items.add(created)
        return ApiResult.Success(data = created, message = "Data hewan berhasil ditambahkan")
    }

    override suspend fun updateHewan(id: Int, input: ValidatedHewanData): ApiResult<Hewan> {
        updateError?.let { return it }
        updatedPairs.add(id to input)
        val index = items.indexOfFirst { it.id == id }
        if (index == -1) {
            return ApiResult.Error(message = "Data hewan tidak ditemukan.", httpCode = 400)
        }
        val updated = items[index].copy(
            nama = input.nama,
            jenis = input.jenis,
            tanggalLahir = input.tanggalLahir,
            harga = input.harga,
            status = input.status
        )
        items[index] = updated
        return ApiResult.Success(data = updated, message = "Data hewan berhasil diperbarui")
    }

    override suspend fun deleteHewan(id: Int): ApiResult<Unit> {
        deleteError?.let { return it }
        deletedIds.add(id)
        items.removeAll { it.id == id }
        return ApiResult.Success(data = Unit, message = "Data hewan berhasil dihapus")
    }

    override fun observeAllHewan(): Flow<ApiResult<List<Hewan>>> {
        return flowOf(ApiResult.Success(data = items.toList()))
    }

    override fun observeHewanById(id: Int): Flow<ApiResult<Hewan>> {
        val found = items.firstOrNull { it.id == id }
        return flowOf(
            if (found != null) {
                ApiResult.Success(data = found)
            } else {
                ApiResult.Error(message = "Data hewan tidak ditemukan.", httpCode = 404)
            }
        )
    }
}
