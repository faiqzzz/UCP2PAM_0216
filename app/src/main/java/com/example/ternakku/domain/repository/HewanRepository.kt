package com.example.ternakku.domain.repository

import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.validation.ValidatedHewanData
import kotlinx.coroutines.flow.Flow

/**
 * Abstraksi repository untuk seluruh operasi katalog hewan ternak (`/api/v1/hewan`).
 */
interface HewanRepository {

    suspend fun getAllHewan(): ApiResult<List<Hewan>>

    suspend fun getHewanById(id: Int): ApiResult<Hewan>

    suspend fun createHewan(input: ValidatedHewanData): ApiResult<Hewan>

    suspend fun updateHewan(id: Int, input: ValidatedHewanData): ApiResult<Hewan>

    suspend fun deleteHewan(id: Int): ApiResult<Unit>

    fun observeAllHewan(): Flow<ApiResult<List<Hewan>>>

    fun observeHewanById(id: Int): Flow<ApiResult<Hewan>>
}
