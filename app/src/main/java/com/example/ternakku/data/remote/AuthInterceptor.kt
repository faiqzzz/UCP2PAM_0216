package com.example.ternakku.data.remote

import com.example.ternakku.BuildConfig
import com.example.ternakku.data.local.SessionManager
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.Response

/**
 * OkHttp Interceptor yang menyisipkan header `Authorization: Bearer <token>`
 * secara ketat hanya ke origin backend yang dikonfigurasi dan endpoint dalam allowlist terproteksi.
 *
 * Jaminan keamanan:
 * - Validasi origin (`scheme`, `host`, dan `port`) terhadap [backendBaseUrl] agar JWT tidak pernah
 *   bocor ke host/port eksternal meskipun menggunakan URL absolut.
 * - Public endpoint (`/health`, `/api/v1/auth/login`, `/api/v1/auth/register`) dicocokkan secara exact.
 * - Protected endpoint menggunakan explicit allowlist berbasis batas segmen path:
 *   hanya `/api/v1/hewan` serta `/api/v1/hewan/` beserta seluruh turunannya.
 * - Membaca token secara non-blocking dari [SessionManager.getCachedToken].
 * - Tidak pernah mencetak token ke log dan tidak menghapus sesi pada interceptor.
 */
class AuthInterceptor(
    private val sessionManager: SessionManager,
    backendBaseUrl: String = BuildConfig.BASE_URL
) : Interceptor {

    private val configuredBackendUrl: HttpUrl = backendBaseUrl.toHttpUrl()

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val requestUrl = originalRequest.url

        if (!isTargetBackendOrigin(requestUrl)) {
            return chain.proceed(originalRequest)
        }

        if (isPublicEndpoint(requestUrl)) {
            return chain.proceed(originalRequest)
        }

        if (!isProtectedEndpoint(requestUrl)) {
            return chain.proceed(originalRequest)
        }

        val token = sessionManager.getCachedToken()?.trim()
        if (token.isNullOrEmpty()) {
            return chain.proceed(originalRequest)
        }

        val authenticatedRequest = originalRequest.newBuilder()
            .header(HEADER_AUTHORIZATION, "$BEARER_PREFIX$token")
            .build()

        return chain.proceed(authenticatedRequest)
    }

    internal fun isTargetBackendOrigin(requestUrl: HttpUrl): Boolean {
        return requestUrl.scheme.equals(configuredBackendUrl.scheme, ignoreCase = true) &&
            requestUrl.host.equals(configuredBackendUrl.host, ignoreCase = true) &&
            requestUrl.port == configuredBackendUrl.port
    }

    internal fun isPublicEndpoint(requestUrl: HttpUrl): Boolean {
        val encodedPath = requestUrl.encodedPath
        if (hasSuspiciousPathSyntax(encodedPath)) return false

        val normalizedPath = normalizeTrailingSlash(encodedPath)
        return normalizedPath in EXACT_PUBLIC_PATHS
    }

    internal fun isProtectedEndpoint(requestUrl: HttpUrl): Boolean {
        val encodedPath = requestUrl.encodedPath
        if (hasSuspiciousPathSyntax(encodedPath)) return false

        val segments = requestUrl.pathSegments
        // Memastikan kecocokan segmen secara eksak:
        // - ["api", "v1", "hewan"]            -> /api/v1/hewan
        // - ["api", "v1", "hewan", ""]        -> /api/v1/hewan/
        // - ["api", "v1", "hewan", "{id}", …] -> /api/v1/hewan/...
        // Menolak path seperti `/api/v1/hewans` atau `/api/v1/hewan-lain`.
        return segments.size >= 3 &&
            segments[0] == "api" &&
            segments[1] == "v1" &&
            segments[2] == "hewan"
    }

    private fun hasSuspiciousPathSyntax(encodedPath: String): Boolean {
        if (!encodedPath.startsWith("/") || encodedPath.contains("//")) return true
        val rawSegments = encodedPath.split('/')
        return rawSegments.any { segment ->
            segment == "." ||
                segment == ".." ||
                segment.equals("%2e", ignoreCase = true) ||
                segment.equals("%2e%2e", ignoreCase = true)
        }
    }

    private fun normalizeTrailingSlash(encodedPath: String): String {
        return if (encodedPath.length > 1 && encodedPath.endsWith("/")) {
            encodedPath.dropLast(1)
        } else {
            encodedPath
        }
    }

    companion object {
        internal const val HEADER_AUTHORIZATION = "Authorization"
        private const val BEARER_PREFIX = "Bearer "

        private val EXACT_PUBLIC_PATHS = setOf(
            "/health",
            "/api/v1/auth/login",
            "/api/v1/auth/register"
        )
    }
}
