package com.example.ternakku.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException

class ApiErrorParserTest {

    private val parser = ApiErrorParser(NetworkClientFactory.defaultJson)

    @Test
    fun parseHttpError_rootMessageOnly_returnsRootMessage() {
        val rawJson = """{"message":"Email sudah digunakan"}"""
        val parsed = parser.parseHttpError(
            httpCode = 400,
            rawErrorBody = rawJson,
            isAuthEndpoint = true
        )

        assertEquals("Email sudah digunakan", parsed.message)
        assertEquals(400, parsed.httpCode)
        assertFalse(parsed.isSessionExpired)
    }

    @Test
    fun parseHttpError_hewanEnvelopeError_returnsEnvelopeMessage() {
        val rawJson = """{"success":false,"message":"Hewan tidak ditemukan"}"""
        val parsed = parser.parseHttpError(
            httpCode = 400,
            rawErrorBody = rawJson,
            isAuthEndpoint = false
        )

        assertEquals("Hewan tidak ditemukan", parsed.message)
        assertEquals(400, parsed.httpCode)
        assertFalse(parsed.isSessionExpired)
    }

    @Test
    fun parseHttpError_validationErrorsArray_extractsMsgsAndNeverLeaksSensitiveValue() {
        val sensitiveReflectedInput = "ReflectedPlaintextInput123!"
        val rawJson = """
            {
              "success": false,
              "errors": [
                {
                  "type": "field",
                  "value": "a b",
                  "msg": "Username tidak boleh mengandung spasi",
                  "path": "username",
                  "location": "body"
                },
                {
                  "type": "field",
                  "value": "$sensitiveReflectedInput",
                  "msg": "Password minimal 8 karakter",
                  "path": "password",
                  "location": "body"
                }
              ]
            }
        """.trimIndent()

        val parsed = parser.parseHttpError(
            httpCode = 400,
            rawErrorBody = rawJson,
            isAuthEndpoint = true
        )

        assertEquals(
            "Username tidak boleh mengandung spasi\nPassword minimal 8 karakter",
            parsed.message
        )
        assertFalse(parsed.message.contains(sensitiveReflectedInput))
        assertFalse(parsed.toString().contains(sensitiveReflectedInput))
    }

    @Test
    fun parseHttpError_bothRootMessageAndErrorsPresent_prioritizesRootMessage() {
        val rawJson = """
            {
              "success": false,
              "message": "Pesan utama dari server",
              "errors": [
                { "msg": "Pesan detail validator" }
              ]
            }
        """.trimIndent()

        val parsed = parser.parseHttpError(httpCode = 400, rawErrorBody = rawJson)
        assertEquals("Pesan utama dari server", parsed.message)
    }

    @Test
    fun parseHttpError_http401OnLoginVsProtectedEndpoint_distinguishesSessionExpiry() {
        val login401 = parser.parseHttpError(
            httpCode = 401,
            rawErrorBody = """{"message":"Password salah"}""",
            isAuthEndpoint = true
        )
        assertEquals("Password salah", login401.message)
        assertFalse("401 on login must NOT mark session expired", login401.isSessionExpired)

        val register401 = parser.parseHttpError(
            httpCode = 401,
            rawErrorBody = """{"message":"Tidak diizinkan"}""",
            isAuthEndpoint = true
        )
        assertFalse("401 on register must NOT mark session expired", register401.isSessionExpired)

        val protected401 = parser.parseHttpError(
            httpCode = 401,
            rawErrorBody = """{"message":"Akses ditolak, token tidak ada"}""",
            isAuthEndpoint = false
        )
        assertEquals("Akses ditolak, token tidak ada", protected401.message)
        assertTrue("401 on protected endpoint MUST mark session expired", protected401.isSessionExpired)

        val protectedToken403 = parser.parseHttpError(
            httpCode = 403,
            rawErrorBody = """{"message":"Token tidak valid atau kadaluarsa"}""",
            isAuthEndpoint = false
        )
        assertEquals("Token tidak valid atau kadaluarsa", protectedToken403.message)
        assertTrue(
            "403 from auth.middleware.js token invalid/expired MUST mark session expired",
            protectedToken403.isSessionExpired
        )
    }

    @Test
    fun parseHttpError_http403PermissionDenied_isNotTreatedAsSessionExpired() {
        val permissionDenied403 = parser.parseHttpError(
            httpCode = 403,
            rawErrorBody = """{"success":false,"message":"Anda tidak memiliki izin untuk menghapus data ini"}""",
            isAuthEndpoint = false
        )
        assertEquals("Anda tidak memiliki izin untuk menghapus data ini", permissionDenied403.message)
        assertFalse(
            "Permission-denied 403 must NOT be treated as session expired",
            permissionDenied403.isSessionExpired
        )

        val emptyBody403 = parser.parseHttpError(
            httpCode = 403,
            rawErrorBody = "",
            isAuthEndpoint = false
        )
        assertFalse(
            "Generic empty-body 403 must NOT assume session expired",
            emptyBody403.isSessionExpired
        )
        assertTrue(emptyBody403.message.contains("403"))
    }

    @Test
    fun parseHttpError_emptyOrInvalidJsonBody_returnsSafeFallbackMessages() {
        val empty404 = parser.parseHttpError(httpCode = 404, rawErrorBody = "")
        assertEquals("Data tidak ditemukan (404).", empty404.message)

        val null500 = parser.parseHttpError(httpCode = 500, rawErrorBody = null)
        assertEquals("Terjadi kesalahan pada server (500).", null500.message)

        val htmlBody = parser.parseHttpError(
            httpCode = 404,
            rawErrorBody = "<!DOCTYPE html><html><body>Cannot GET /unknown</body></html>"
        )
        assertEquals("Data tidak ditemukan (404).", htmlBody.message)

        val malformedJson = parser.parseHttpError(
            httpCode = 503,
            rawErrorBody = "{broken_json"
        )
        assertEquals("Layanan server atau database sedang tidak tersedia (503).", malformedJson.message)
    }

    @Test
    fun parseHttpError_sequelizeNotNullViolation_sanitizesMessageForUser() {
        val rawJson = """{"success":false,"message":"notNull Violation: Hewan.nama cannot be null"}"""
        val parsed = parser.parseHttpError(httpCode = 400, rawErrorBody = rawJson)
        assertEquals("Mohon lengkapi seluruh data wajib dengan benar.", parsed.message)
    }

    @Test
    fun parseHttpError_sanitizesSqlStackTraceAndInternalDetailsInRootAndValidationErrors() {
        val rawSqlError = """{"success":false,"message":"SequelizeDatabaseError: Unknown column 'secret_col' in 'field list' SELECT * FROM Hewans"}"""
        val parsedSql = parser.parseHttpError(httpCode = 500, rawErrorBody = rawSqlError)
        assertFalse(parsedSql.message.contains("SequelizeDatabaseError", ignoreCase = true))
        assertFalse(parsedSql.message.contains("SELECT", ignoreCase = true))
        assertFalse(parsedSql.message.contains("secret_col", ignoreCase = true))
        assertEquals("Terjadi kesalahan pada server. Silakan coba beberapa saat lagi.", parsedSql.message)

        val rawStackTrace = """{"message":"TypeError: Cannot read properties of undefined\n    at HewanService.create (/var/app/src/services/hewan.service.js:12:5)"}"""
        val parsedStack = parser.parseHttpError(httpCode = 500, rawErrorBody = rawStackTrace)
        assertFalse(parsedStack.message.contains("TypeError", ignoreCase = true))
        assertFalse(parsedStack.message.contains("/var/app", ignoreCase = true))
        assertFalse(parsedStack.message.contains("hewan.service.js", ignoreCase = true))

        val validationLeakJson = """
            {
              "success": false,
              "errors": [
                {
                  "msg": "ER_DUP_ENTRY: Duplicate entry 'peternak' for key 'Accounts.username'",
                  "path": "username"
                },
                {
                  "msg": "SequelizeConnectionError: connect ECONNREFUSED 127.0.0.1:3306",
                  "path": "email"
                }
              ]
            }
        """.trimIndent()
        val parsedValidationLeak = parser.parseHttpError(httpCode = 400, rawErrorBody = validationLeakJson)
        assertFalse(parsedValidationLeak.message.contains("ER_DUP_ENTRY", ignoreCase = true))
        assertFalse(parsedValidationLeak.message.contains("Accounts.username", ignoreCase = true))
        assertFalse(parsedValidationLeak.message.contains("ECONNREFUSED", ignoreCase = true))
        assertFalse(parsedValidationLeak.message.contains("3306"))
    }

    @Test
    fun parseException_timeoutAndNetworkExceptions_returnsSafeUserMessages() {
        val timeoutError = parser.parseException(SocketTimeoutException("Read timed out"))
        assertTrue(timeoutError.message.contains("timeout", ignoreCase = true))
        assertFalse(timeoutError.isSessionExpired)

        val connectError = parser.parseException(ConnectException("Failed to connect"))
        assertTrue(connectError.message.contains("Tidak dapat terhubung", ignoreCase = true))

        val ioError = parser.parseException(IOException("Broken pipe"))
        assertTrue(ioError.message.contains("gangguan jaringan", ignoreCase = true))

        val serializationError = parser.parseException(SerializationException("Unexpected token"))
        assertTrue(serializationError.message.contains("Format respons", ignoreCase = true))
    }

    @Test
    fun parseException_cancellationException_isRethrown() {
        try {
            parser.parseException(CancellationException("Cancelled coroutine"))
            fail("Expected CancellationException to be rethrown")
        } catch (_: CancellationException) {
            // Expected
        }
    }
}
