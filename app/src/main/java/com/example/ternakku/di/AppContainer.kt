package com.example.ternakku.di

import android.content.Context
import com.example.ternakku.BuildConfig
import com.example.ternakku.data.local.SessionManager
import com.example.ternakku.data.remote.ApiErrorParser
import com.example.ternakku.data.remote.AuthInterceptor
import com.example.ternakku.data.remote.NetworkClientFactory
import com.example.ternakku.data.remote.api.AuthApiService
import com.example.ternakku.data.remote.api.HewanApiService
import com.example.ternakku.data.repository.AuthRepositoryImpl
import com.example.ternakku.data.repository.HewanRepositoryImpl
import com.example.ternakku.domain.repository.AuthRepository
import com.example.ternakku.domain.repository.HewanRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/**
 * Kontrak Manual Dependency Injection untuk menyediakan komponen tunggal (singleton)
 * lapisan data di seluruh siklus hidup aplikasi.
 */
interface AppContainer {
    val json: Json
    val sessionManager: SessionManager
    val authInterceptor: AuthInterceptor
    val apiErrorParser: ApiErrorParser
    val okHttpClient: OkHttpClient
    val retrofit: Retrofit
    val authApiService: AuthApiService
    val hewanApiService: HewanApiService
    val authRepository: AuthRepository
    val hewanRepository: HewanRepository
}

/**
 * Implementasi default [AppContainer] yang memastikan setiap komponen penting
 * hanya diinstansiasi satu kali dan digunakan secara konsisten.
 */
class DefaultAppContainer(
    context: Context,
    appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : AppContainer {

    private val appContext: Context = context.applicationContext

    override val json: Json = NetworkClientFactory.defaultJson

    override val sessionManager: SessionManager by lazy {
        SessionManager(
            context = appContext,
            appScope = appScope
        )
    }

    override val authInterceptor: AuthInterceptor by lazy {
        AuthInterceptor(
            sessionManager = sessionManager,
            backendBaseUrl = BuildConfig.BASE_URL
        )
    }

    override val apiErrorParser: ApiErrorParser by lazy {
        ApiErrorParser(json = json)
    }

    override val okHttpClient: OkHttpClient by lazy {
        NetworkClientFactory.createOkHttpClient(
            authInterceptor = authInterceptor,
            isDebug = BuildConfig.DEBUG
        )
    }

    override val retrofit: Retrofit by lazy {
        NetworkClientFactory.createRetrofit(
            okHttpClient = okHttpClient,
            json = json,
            baseUrl = BuildConfig.BASE_URL
        )
    }

    override val authApiService: AuthApiService by lazy {
        retrofit.create(AuthApiService::class.java)
    }

    override val hewanApiService: HewanApiService by lazy {
        retrofit.create(HewanApiService::class.java)
    }

    override val authRepository: AuthRepository by lazy {
        AuthRepositoryImpl(
            authApiService = authApiService,
            sessionManager = sessionManager,
            apiErrorParser = apiErrorParser
        )
    }

    override val hewanRepository: HewanRepository by lazy {
        HewanRepositoryImpl(
            hewanApiService = hewanApiService,
            sessionManager = sessionManager,
            apiErrorParser = apiErrorParser
        )
    }
}
