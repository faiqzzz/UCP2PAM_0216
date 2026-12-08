package com.example.ternakku.data.remote

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.ternakku.data.local.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

class AuthInterceptorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val configuredBackendBaseUrl = "http://10.0.2.2:3000/api/v1/"

    private fun withSessionManager(
        initialToken: String? = null,
        block: (SessionManager) -> Unit
    ) {
        val file: File = tempFolder.newFile("interceptor_${UUID.randomUUID()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val future = CompletableFuture<SessionManager>()

        scope.launch {
            try {
                val dataStore = PreferenceDataStoreFactory.create(
                    scope = scope,
                    produceFile = { file }
                )
                val manager = SessionManager(dataStore = dataStore, appScope = scope)
                manager.awaitInitialization()
                if (initialToken != null) {
                    manager.saveToken(initialToken)
                }
                future.complete(manager)
            } catch (t: Throwable) {
                future.completeExceptionally(t)
            }
        }

        try {
            val manager = future.get(10, TimeUnit.SECONDS)
            block(manager)
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun intercept_protectedHewanEndpointsWithToken_addsBearerAuthorizationHeader() {
        val testToken = "test-protected-token-123"
        withSessionManager(initialToken = testToken) { sessionManager ->
            val interceptor = AuthInterceptor(
                sessionManager = sessionManager,
                backendBaseUrl = configuredBackendBaseUrl
            )

            val protectedUrls = listOf(
                "http://10.0.2.2:3000/api/v1/hewan",
                "http://10.0.2.2:3000/api/v1/hewan/",
                "http://10.0.2.2:3000/api/v1/hewan/1",
                "http://10.0.2.2:3000/api/v1/hewan/42",
                "http://10.0.2.2:3000/api/v1/hewan/42/riwayat"
            )

            for (url in protectedUrls) {
                val chain = FakeInterceptorChain(
                    initialRequest = Request.Builder().url(url).get().build()
                )
                interceptor.intercept(chain)

                assertEquals(
                    "Expected Bearer header on allowed protected URL $url",
                    "Bearer $testToken",
                    chain.proceededRequest?.header("Authorization")
                )
            }
        }
    }

    @Test
    fun intercept_protectedEndpointWithoutToken_doesNotAddAuthorizationHeader() {
        withSessionManager(initialToken = null) { sessionManager ->
            val interceptor = AuthInterceptor(
                sessionManager = sessionManager,
                backendBaseUrl = configuredBackendBaseUrl
            )
            val chain = FakeInterceptorChain(
                initialRequest = Request.Builder()
                    .url("http://10.0.2.2:3000/api/v1/hewan")
                    .get()
                    .build()
            )

            interceptor.intercept(chain)

            assertNull(chain.proceededRequest?.header("Authorization"))
        }
    }

    @Test
    fun intercept_publicAuthAndHealthEndpoints_neverAddsAuthorizationHeader() {
        withSessionManager(initialToken = "existing-session-token") { sessionManager ->
            val interceptor = AuthInterceptor(
                sessionManager = sessionManager,
                backendBaseUrl = configuredBackendBaseUrl
            )
            val jsonMedia = "application/json".toMediaType()

            val publicRequests = listOf(
                Request.Builder()
                    .url("http://10.0.2.2:3000/api/v1/auth/login")
                    .post("{}".toRequestBody(jsonMedia))
                    .build(),
                Request.Builder()
                    .url("http://10.0.2.2:3000/api/v1/auth/register")
                    .post("{}".toRequestBody(jsonMedia))
                    .build(),
                Request.Builder()
                    .url("http://10.0.2.2:3000/health")
                    .get()
                    .build()
            )

            for (req in publicRequests) {
                val chain = FakeInterceptorChain(initialRequest = req)
                interceptor.intercept(chain)

                assertNull(
                    "Public endpoint ${req.url} must not carry Authorization header",
                    chain.proceededRequest?.header("Authorization")
                )
            }
        }
    }

    @Test
    fun intercept_differentHostPortOrScheme_neverLeaksJwtToUntrustedOrigins() {
        withSessionManager(initialToken = "confidential-session-token") { sessionManager ->
            val interceptor = AuthInterceptor(
                sessionManager = sessionManager,
                backendBaseUrl = configuredBackendBaseUrl
            )

            val untrustedOriginUrls = listOf(
                "https://api.external-service.example/api/v1/hewan",
                "http://evil.example.com:3000/api/v1/hewan/1",
                "http://localhost:3000/api/v1/hewan",
                "http://127.0.0.1:3000/api/v1/hewan",
                "http://10.0.2.2:8080/api/v1/hewan",
                "https://10.0.2.2:3000/api/v1/hewan"
            )

            for (url in untrustedOriginUrls) {
                val chain = FakeInterceptorChain(
                    initialRequest = Request.Builder().url(url).get().build()
                )
                interceptor.intercept(chain)

                assertNull(
                    "JWT must NOT be sent to foreign/mismatched origin: $url",
                    chain.proceededRequest?.header("Authorization")
                )
            }
        }
    }

    @Test
    fun intercept_nonProtectedEndpointsAndSegmentBoundaryNeighbors_neverSendsJwt() {
        withSessionManager(initialToken = "confidential-session-token") { sessionManager ->
            val interceptor = AuthInterceptor(
                sessionManager = sessionManager,
                backendBaseUrl = configuredBackendBaseUrl
            )

            val nonProtectedUrls = listOf(
                "http://10.0.2.2:3000/",
                "http://10.0.2.2:3000/api/v1/users",
                "http://10.0.2.2:3000/api/v1/auth/logout",
                "http://10.0.2.2:3000/api/v1/auth/refresh",
                "http://10.0.2.2:3000/prefix/api/v1/hewan",
                "http://10.0.2.2:3000/api/v1/hewans",
                "http://10.0.2.2:3000/api/v1/hewan-publik",
                "http://10.0.2.2:3000/api/v1/hewan//1"
            )

            for (url in nonProtectedUrls) {
                val chain = FakeInterceptorChain(
                    initialRequest = Request.Builder().url(url).get().build()
                )
                interceptor.intercept(chain)

                assertNull(
                    "JWT must NOT be attached outside strict /api/v1/hewan allowlist: $url",
                    chain.proceededRequest?.header("Authorization")
                )
            }

            // Pastikan pencocokan public endpoint juga bersifat exact (bukan contains/endsWith longgar)
            val nonPublicLookalike = Request.Builder()
                .url("http://10.0.2.2:3000/custom/api/v1/auth/login")
                .get()
                .build()
            assertFalse(interceptor.isPublicEndpoint(nonPublicLookalike.url))
        }
    }

    @Test
    fun intercept_http401FromLogin_doesNotClearExistingSessionToken() {
        val activeToken = "preserved-token-after-login-401"
        withSessionManager(initialToken = activeToken) { sessionManager ->
            val interceptor = AuthInterceptor(
                sessionManager = sessionManager,
                backendBaseUrl = configuredBackendBaseUrl
            )
            val loginRequest = Request.Builder()
                .url("http://10.0.2.2:3000/api/v1/auth/login")
                .post("{}".toRequestBody("application/json".toMediaType()))
                .build()

            val chain = FakeInterceptorChain(
                initialRequest = loginRequest,
                responseCode = 401,
                responseBodyJson = """{"message":"Password salah"}"""
            )

            val response = interceptor.intercept(chain)

            assertEquals(401, response.code)
            assertEquals(activeToken, sessionManager.getCachedToken())
        }
    }

    @Test
    fun loggingInterceptor_redactsAuthorizationHeaderAndNeverLogsSensitiveBody() {
        val capturedLogs = mutableListOf<String>()
        val loggingInterceptor = NetworkClientFactory.createLoggingInterceptor(
            isDebug = true,
            logger = { line -> capturedLogs.add(line) }
        )

        val sensitiveToken = "secret-bearer-token-do-not-log"
        val sensitiveBodySecret = "SensitiveBodyValueDoNotLog99"
        val request = Request.Builder()
            .url("http://10.0.2.2:3000/api/v1/hewan")
            .header("Authorization", "Bearer $sensitiveToken")
            .post("""{"secret":"$sensitiveBodySecret"}""".toRequestBody("application/json".toMediaType()))
            .build()

        val chain = FakeInterceptorChain(
            initialRequest = request,
            responseCode = 200,
            responseBodyJson = """{"token":"$sensitiveToken","value":"$sensitiveBodySecret"}"""
        )

        loggingInterceptor.intercept(chain)

        val joinedLogs = capturedLogs.joinToString("\n")
        assertTrue(capturedLogs.isNotEmpty())
        assertFalse("Token must be redacted from logs", joinedLogs.contains(sensitiveToken))
        assertFalse("Request/response body must not be logged", joinedLogs.contains(sensitiveBodySecret))
    }

    private class FakeInterceptorChain(
        private val initialRequest: Request,
        private val responseCode: Int = 200,
        private val responseBodyJson: String = """{"success":true}"""
    ) : Interceptor.Chain {

        var proceededRequest: Request? = null
            private set

        override fun request(): Request = initialRequest

        override fun proceed(request: Request): Response {
            proceededRequest = request
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(responseCode)
                .message("MockResponse")
                .body(responseBodyJson.toResponseBody("application/json".toMediaType()))
                .build()
        }

        override fun connection(): Connection? = null
        override fun call(): Call = throw UnsupportedOperationException("Not used in unit test")
        override fun connectTimeoutMillis(): Int = 15_000
        override fun withConnectTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun readTimeoutMillis(): Int = 15_000
        override fun withReadTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun writeTimeoutMillis(): Int = 15_000
        override fun withWriteTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
    }
}
