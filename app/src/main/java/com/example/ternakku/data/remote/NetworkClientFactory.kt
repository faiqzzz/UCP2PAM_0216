package com.example.ternakku.data.remote

import com.example.ternakku.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Factory pembuat konfigurasi [Json], [OkHttpClient], dan [Retrofit].
 *
 * Kebijakan keamanan logging:
 * - Hanya aktif apabila `isDebug == true` (default mengikuti [BuildConfig.DEBUG]).
 * - Menggunakan maksimum [HttpLoggingInterceptor.Level.HEADERS] (TIDAK PERNAH `Level.BODY`)
 *   agar password di request login/register, JWT di response login, maupun nilai sensitif
 *   `errors[].value` di response validasi tidak pernah tercetak ke Logcat.
 * - Menyensor header `Authorization`, `Cookie`, `Set-Cookie`, dan `Proxy-Authorization`
 *   menggunakan `redactHeader(...)`.
 */
object NetworkClientFactory {

    private const val JSON_MEDIA_TYPE = "application/json"
    private const val CONNECT_TIMEOUT_SECONDS = 15L
    private const val READ_TIMEOUT_SECONDS = 15L
    private const val WRITE_TIMEOUT_SECONDS = 15L
    private const val CALL_TIMEOUT_SECONDS = 30L

    val defaultJson: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = true
    }

    fun createLoggingInterceptor(
        isDebug: Boolean = BuildConfig.DEBUG,
        logger: HttpLoggingInterceptor.Logger = HttpLoggingInterceptor.Logger.DEFAULT
    ): HttpLoggingInterceptor {
        return HttpLoggingInterceptor(logger).apply {
            level = if (isDebug) {
                HttpLoggingInterceptor.Level.HEADERS
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
            redactHeader("Authorization")
            redactHeader("Proxy-Authorization")
            redactHeader("Cookie")
            redactHeader("Set-Cookie")
        }
    }

    fun createOkHttpClient(
        authInterceptor: AuthInterceptor,
        isDebug: Boolean = BuildConfig.DEBUG,
        logger: HttpLoggingInterceptor.Logger = HttpLoggingInterceptor.Logger.DEFAULT
    ): OkHttpClient {
        val loggingInterceptor = createLoggingInterceptor(
            isDebug = isDebug,
            logger = logger
        )

        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    fun createRetrofit(
        okHttpClient: OkHttpClient,
        json: Json = defaultJson,
        baseUrl: String = BuildConfig.BASE_URL
    ): Retrofit {
        val contentType = JSON_MEDIA_TYPE.toMediaType()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }
}
