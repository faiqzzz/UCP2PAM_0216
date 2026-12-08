package com.example.ternakku.data.remote

import com.example.ternakku.data.remote.dto.response.ApiErrorResponseDto
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Hasil terstruktur parsing error HTTP maupun kegagalan jaringan.
 *
 * @property message Pesan yang telah disanitasi dan aman ditampilkan kepada pengguna.
 * @property httpCode Kode status HTTP bila tersedia.
 * @property isSessionExpired Bernilai `true` hanya apabila respons mengindikasikan sesi/JWT
 * tidak terautentikasi atau kedaluwarsa pada endpoint terproteksi (bukan kegagalan login/register
 * dan bukan HTTP 403 akibat pembatasan izin akses/forbidden umum).
 */
data class ParsedApiError(
    val message: String,
    val httpCode: Int? = null,
    val isSessionExpired: Boolean = false
)

/**
 * Parser terpusat untuk menerjemahkan error JSON backend serta exception jaringan/serialisasi
 * menjadi pesan aman bagi pengguna tanpa membocorkan detail internal database, SQL, atau stack trace.
 *
 * Urutan prioritas ekstraksi pesan JSON:
 * 1. Root `message` (disanitasi)
 * 2. `errors[].msg` (disanitasi, tanpa pernah membaca `errors[].value`)
 * 3. Pesan fallback aman berdasarkan kode HTTP.
 */
class ApiErrorParser(
    private val json: Json = NetworkClientFactory.defaultJson
) {

    fun parseHttpError(
        httpCode: Int,
        rawErrorBody: String?,
        isAuthEndpoint: Boolean = false
    ): ParsedApiError {
        val parsedDto = decodeErrorDtoOrNull(rawErrorBody)
        val rawRootMessage = parsedDto?.message?.trim()?.takeIf { it.isNotEmpty() }

        val isSessionExpired = determineIsSessionExpired(
            httpCode = httpCode,
            rawRootMessage = rawRootMessage,
            isAuthEndpoint = isAuthEndpoint
        )

        val extractedMessage = extractSanitizedMessage(parsedDto)
            ?: fallbackHttpMessage(
                httpCode = httpCode,
                isAuthEndpoint = isAuthEndpoint,
                isSessionExpired = isSessionExpired
            )

        return ParsedApiError(
            message = extractedMessage,
            httpCode = httpCode,
            isSessionExpired = isSessionExpired
        )
    }

    fun parseMessage(
        httpCode: Int,
        rawErrorBody: String?,
        isAuthEndpoint: Boolean = false
    ): String = parseHttpError(
        httpCode = httpCode,
        rawErrorBody = rawErrorBody,
        isAuthEndpoint = isAuthEndpoint
    ).message

    /**
     * Memetakan [Exception] jaringan dan serialisasi tanpa menangkap `Throwable`/`Error` JVM secara luas,
     * serta selalu meneruskan [CancellationException] agar pembatalan coroutine tidak tertelan.
     */
    fun parseException(exception: Exception): ParsedApiError {
        if (exception is CancellationException) {
            throw exception
        }

        val safeMessage = when (exception) {
            is SocketTimeoutException,
            is InterruptedIOException -> {
                "Waktu koneksi ke server habis (timeout). Periksa apakah server backend sedang berjalan."
            }
            is ConnectException,
            is UnknownHostException -> {
                "Tidak dapat terhubung ke server. Pastikan server backend aktif."
            }
            is IOException -> {
                "Terjadi gangguan jaringan saat menghubungi server. Silakan coba lagi."
            }
            is SerializationException -> {
                "Format respons dari server tidak valid."
            }
            else -> {
                "Terjadi kesalahan yang tidak terduga. Silakan coba lagi."
            }
        }

        return ParsedApiError(
            message = safeMessage,
            httpCode = null,
            isSessionExpired = false
        )
    }

    private fun decodeErrorDtoOrNull(rawErrorBody: String?): ApiErrorResponseDto? {
        val trimmedBody = rawErrorBody?.trim()
        if (trimmedBody.isNullOrEmpty()) return null

        return try {
            json.decodeFromString<ApiErrorResponseDto>(trimmedBody)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun extractSanitizedMessage(parsed: ApiErrorResponseDto?): String? {
        if (parsed == null) return null

        // Prioritas 1: Root-level `message`
        val rootMessage = parsed.message?.trim()
        if (!rootMessage.isNullOrEmpty()) {
            return sanitizeBackendMessage(rootMessage)
        }

        // Prioritas 2: `errors[].msg` (disanitasi per item, tanpa pernah menyentuh `errors[].value`)
        val validationMessages = parsed.errors
            ?.mapNotNull { fieldError ->
                fieldError.msg
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let(::sanitizeBackendMessage)
            }
            ?.distinct()

        if (!validationMessages.isNullOrEmpty()) {
            return validationMessages.joinToString(separator = "\n")
        }

        return null
    }

    /**
     * Menentukan apakah error HTTP menandakan sesi JWT berakhir berdasarkan kontrak `auth.middleware.js`:
     * - Endpoint autentikasi (`login`/`register`) tidak pernah dianggap session expired.
     * - HTTP 401 pada endpoint terproteksi berarti header token tidak ada / sesi tidak terautentikasi.
     * - HTTP 403 pada backend `auth.middleware.js` secara spesifik mengembalikan
     *   `"Token tidak valid atau kadaluarsa"` saat verifikasi JWT gagal; HTTP 403 lainnya
     *   (misalnya pembatasan izin akses / forbidden) tidak dianggap sebagai session expired.
     */
    private fun determineIsSessionExpired(
        httpCode: Int,
        rawRootMessage: String?,
        isAuthEndpoint: Boolean
    ): Boolean {
        if (isAuthEndpoint) return false

        return when (httpCode) {
            401 -> true
            403 -> isTokenInvalidOrExpiredMessage(rawRootMessage)
            else -> false
        }
    }

    private fun isTokenInvalidOrExpiredMessage(rawMessage: String?): Boolean {
        if (rawMessage.isNullOrBlank()) return false
        val hasTokenKeyword = rawMessage.contains("token", ignoreCase = true) ||
            rawMessage.contains("jwt", ignoreCase = true)
        val hasExpiryOrInvalidKeyword = rawMessage.contains("tidak valid", ignoreCase = true) ||
            rawMessage.contains("kadaluarsa", ignoreCase = true) ||
            rawMessage.contains("kedaluwarsa", ignoreCase = true) ||
            rawMessage.contains("expired", ignoreCase = true) ||
            rawMessage.contains("invalid", ignoreCase = true)

        return hasTokenKeyword && hasExpiryOrInvalidKeyword
    }

    private fun sanitizeBackendMessage(rawMessage: String): String {
        val singleLine = rawMessage.trim()

        return when {
            singleLine.contains("notNull Violation", ignoreCase = true) -> {
                "Mohon lengkapi seluruh data wajib dengan benar."
            }
            singleLine.contains("UniqueConstraint", ignoreCase = true) ||
                singleLine.contains("ER_DUP_ENTRY", ignoreCase = true) ||
                singleLine.contains("Duplicate entry", ignoreCase = true) -> {
                "Data sudah terdaftar. Gunakan data yang berbeda."
            }
            singleLine.contains("WHERE parameter", ignoreCase = true) ||
                singleLine.contains("Incorrect integer value", ignoreCase = true) ||
                singleLine.contains("Incorrect date value", ignoreCase = true) ||
                singleLine.contains("Data truncated", ignoreCase = true) ||
                singleLine.contains("Data too long for column", ignoreCase = true) ||
                singleLine.contains("ER_TRUNCATED", ignoreCase = true) ||
                singleLine.contains("ER_DATA_TOO_LONG", ignoreCase = true) -> {
                "Permintaan tidak valid. Periksa kembali input Anda."
            }
            containsInternalTechnicalLeak(singleLine) -> {
                "Terjadi kesalahan pada server. Silakan coba beberapa saat lagi."
            }
            else -> singleLine
        }
    }

    private fun containsInternalTechnicalLeak(message: String): Boolean {
        if (STACK_TRACE_FRAME_REGEX.containsMatchIn(message)) return true
        if (SERVER_FILE_PATH_REGEX.containsMatchIn(message)) return true
        if (SQL_STATEMENT_LEAK_REGEX.containsMatchIn(message)) return true

        return TECHNICAL_LEAK_MARKERS.any { marker ->
            message.contains(marker, ignoreCase = true)
        }
    }

    private fun fallbackHttpMessage(
        httpCode: Int,
        isAuthEndpoint: Boolean,
        isSessionExpired: Boolean
    ): String {
        return when (httpCode) {
            400 -> "Permintaan tidak valid (400)."
            401 -> if (isAuthEndpoint) {
                "Email atau password salah (401)."
            } else {
                "Sesi tidak terautentikasi. Silakan login kembali (401)."
            }
            403 -> if (isSessionExpired) {
                "Sesi berakhir atau token tidak valid. Silakan login kembali (403)."
            } else {
                "Akses ditolak. Anda tidak memiliki izin untuk melakukan operasi ini (403)."
            }
            404 -> "Data tidak ditemukan (404)."
            500 -> "Terjadi kesalahan pada server (500)."
            503 -> "Layanan server atau database sedang tidak tersedia (503)."
            else -> "Terjadi kesalahan layanan (HTTP $httpCode)."
        }
    }

    companion object {
        private val STACK_TRACE_FRAME_REGEX = Regex("""(?m)^\s*at\s+\S+\s*\(""")
        private val SERVER_FILE_PATH_REGEX = Regex("""([A-Za-z]:\\[^\s]+|/usr/[^\s]+|/var/[^\s]+|/home/[^\s]+|\b[\w.-]+\.js:\d+)""")
        private val SQL_STATEMENT_LEAK_REGEX = Regex("""\b(SELECT\s+.+\s+FROM|INSERT\s+INTO|UPDATE\s+\S+\s+SET|DELETE\s+FROM)\b""", RegexOption.IGNORE_CASE)

        private val TECHNICAL_LEAK_MARKERS = listOf(
            "Sequelize",
            "SQLSTATE",
            "SQL syntax",
            "Unknown column",
            "Table '",
            "ER_NO_REFERENCED_ROW",
            "ER_ROW_IS_REFERENCED",
            "ER_BAD_FIELD_ERROR",
            "ER_PARSE_ERROR",
            "ECONNREFUSED",
            "ETIMEDOUT",
            "ENOTFOUND",
            "node_modules",
            "TypeError:",
            "ReferenceError:",
            "SyntaxError:",
            "RangeError:",
            "JsonWebTokenError",
            "TokenExpiredError"
        )
    }
}
