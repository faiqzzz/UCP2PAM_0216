package com.example.ternakku.data.remote.api

import com.example.ternakku.data.remote.dto.request.LoginRequestDto
import com.example.ternakku.data.remote.dto.request.RegisterRequestDto
import com.example.ternakku.data.remote.dto.response.HealthResponseDto
import com.example.ternakku.data.remote.dto.response.LoginResponseDto
import com.example.ternakku.data.remote.dto.response.RegisterResponseDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/**
 * Kontrak Retrofit untuk endpoint Authentication (`/api/v1/auth`) dan Health (`/health`).
 *
 * Catatan:
 * - Path relatif `auth/register` dan `auth/login` (tanpa leading `/`) di-resolve terhadap
 *   `BuildConfig.BASE_URL` (debug: `http://127.0.0.1:3000/api/v1/` via `adb reverse tcp:3000 tcp:3000`).
 * - Path absolut `/health` (dengan leading `/`) di-resolve ke root host (debug: `http://127.0.0.1:3000/health`).
 */
interface AuthApiService {

    @POST("auth/register")
    suspend fun register(
        @Body request: RegisterRequestDto
    ): Response<RegisterResponseDto>

    @POST("auth/login")
    suspend fun login(
        @Body request: LoginRequestDto
    ): Response<LoginResponseDto>

    @GET("/health")
    suspend fun checkHealth(): Response<HealthResponseDto>
}
