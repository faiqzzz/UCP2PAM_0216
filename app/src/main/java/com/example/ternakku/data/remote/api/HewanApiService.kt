package com.example.ternakku.data.remote.api

import com.example.ternakku.data.remote.dto.request.HewanRequestDto
import com.example.ternakku.data.remote.dto.response.ApiResponseDto
import com.example.ternakku.data.remote.dto.response.HewanDto
import kotlinx.serialization.json.JsonElement
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * Kontrak Retrofit untuk endpoint katalog hewan (`/api/v1/hewan`).
 * Seluruh endpoint pada interface ini diproteksi oleh JWT middleware di backend.
 */
interface HewanApiService {

    @GET("hewan")
    suspend fun getAllHewan(): Response<ApiResponseDto<List<HewanDto>>>

    @GET("hewan/{id}")
    suspend fun getHewanById(
        @Path("id") id: Int
    ): Response<ApiResponseDto<HewanDto>>

    @POST("hewan")
    suspend fun createHewan(
        @Body request: HewanRequestDto
    ): Response<ApiResponseDto<HewanDto>>

    @PUT("hewan/{id}")
    suspend fun updateHewan(
        @Path("id") id: Int,
        @Body request: HewanRequestDto
    ): Response<ApiResponseDto<HewanDto>>

    @DELETE("hewan/{id}")
    suspend fun deleteHewan(
        @Path("id") id: Int
    ): Response<ApiResponseDto<JsonElement>>
}
