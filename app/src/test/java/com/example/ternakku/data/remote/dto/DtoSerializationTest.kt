package com.example.ternakku.data.remote.dto

import com.example.ternakku.data.remote.NetworkClientFactory
import com.example.ternakku.data.remote.api.HewanApiService
import com.example.ternakku.data.remote.dto.request.HewanRequestDto
import com.example.ternakku.data.remote.dto.request.LoginRequestDto
import com.example.ternakku.data.remote.dto.request.RegisterRequestDto
import com.example.ternakku.data.remote.dto.request.toRequestDto
import com.example.ternakku.data.remote.dto.response.ApiErrorResponseDto
import com.example.ternakku.data.remote.dto.response.ApiResponseDto
import com.example.ternakku.data.remote.dto.response.HealthResponseDto
import com.example.ternakku.data.remote.dto.response.HewanDto
import com.example.ternakku.data.remote.dto.response.LoginResponseDto
import com.example.ternakku.data.remote.dto.response.RegisterResponseDto
import com.example.ternakku.domain.model.StatusHewan
import com.example.ternakku.domain.validation.ValidatedHewanData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

class DtoSerializationTest {

    private val json = NetworkClientFactory.defaultJson

    @Test
    fun authDtos_serializeAndDeserializeMatchingBackendContract() {
        val registerReq = RegisterRequestDto(
            username = "peternak_01",
            email = "peternak01@ternakku.local",
            password = "SampleInput123"
        )
        val registerReqJson = json.encodeToString(registerReq)
        assertTrue(registerReqJson.contains(""""username":"peternak_01""""))
        assertTrue(registerReqJson.contains(""""email":"peternak01@ternakku.local""""))

        val registerResRaw = """
            {
              "message": "Registrasi Berhasil",
              "data": {
                "id": "b4d33efb-0fe4-46af-a86c-7bc5cf4a5eb5",
                "username": "peternak_01",
                "email": "peternak01@ternakku.local",
                "updatedAt": "2026-12-08T01:26:52.836Z",
                "createdAt": "2026-12-08T01:26:52.836Z",
                "extra_unknown_field": "ignored"
              }
            }
        """.trimIndent()
        val registerRes = json.decodeFromString<RegisterResponseDto>(registerResRaw)
        val registeredDomainAccount = registerRes.data.toDomain()
        assertEquals("Registrasi Berhasil", registerRes.message)
        assertEquals("b4d33efb-0fe4-46af-a86c-7bc5cf4a5eb5", registeredDomainAccount.id)
        assertEquals("peternak_01", registeredDomainAccount.username)
        assertEquals("peternak01@ternakku.local", registeredDomainAccount.email)

        val loginReq = LoginRequestDto(
            email = "peternak01@ternakku.local",
            password = "SampleInput123"
        )
        val loginReqJson = json.encodeToString(loginReq)
        assertTrue(loginReqJson.contains(""""email":"peternak01@ternakku.local""""))

        val loginResRaw = """
            {
              "message": "Login Berhasil",
              "token": "placeholder-session-token-for-test",
              "user": {
                "id": "b4d33efb-0fe4-46af-a86c-7bc5cf4a5eb5",
                "username": "peternak_01"
              }
            }
        """.trimIndent()
        val loginRes = json.decodeFromString<LoginResponseDto>(loginResRaw)
        val loginDomainAccount = loginRes.user.toDomain()
        assertEquals("Login Berhasil", loginRes.message)
        assertEquals("placeholder-session-token-for-test", loginRes.token)
        assertEquals("b4d33efb-0fe4-46af-a86c-7bc5cf4a5eb5", loginDomainAccount.id)
        assertEquals("peternak_01", loginDomainAccount.username)
        assertNull(loginDomainAccount.email)
    }

    @Test
    fun hewanRequestDto_serializesSnakeCaseTanggalLahirIncludingNull() {
        val validated = ValidatedHewanData(
            nama = "Domba Garut",
            jenis = "Domba",
            harga = 3500000,
            tanggalLahir = "2024-01-15",
            status = StatusHewan.TERSEDIA
        )
        val requestDto = validated.toRequestDto()
        val encoded = json.encodeToString(requestDto)

        assertTrue(encoded.contains(""""tanggal_lahir":"2024-01-15""""))
        assertTrue(encoded.contains(""""harga":3500000"""))
        assertTrue(encoded.contains(""""status":"tersedia""""))

        val nullDateDto = HewanRequestDto(
            nama = "Sapi Bali",
            jenis = "Sapi",
            tanggalLahir = null,
            harga = 18000000,
            status = StatusHewan.TERJUAL.apiValue
        )
        val encodedNullDate = json.encodeToString(nullDateDto)
        assertTrue(encodedNullDate.contains(""""tanggal_lahir":null"""))
        assertTrue(encodedNullDate.contains(""""status":"terjual""""))
    }

    @Test
    fun hewanResponseAndEnvelopeDtos_deserializeListDetailNullDateAndDeleteWithoutData() {
        val listJson = """
            {
              "success": true,
              "message": "Data berhasil diambil!",
              "data": [
                {
                  "id": 1,
                  "nama": "Domba Garut",
                  "jenis": "Domba",
                  "tanggal_lahir": "2024-01-15",
                  "harga": 3750000,
                  "status": "terjual",
                  "createdAt": "2026-12-08T01:35:07.000Z",
                  "updatedAt": "2026-12-08T01:35:09.000Z",
                  "futureBackendField": 123
                },
                {
                  "id": 2,
                  "nama": "Kambing Boer",
                  "jenis": "Kambing",
                  "tanggal_lahir": null,
                  "harga": 4200000,
                  "status": "tersedia",
                  "createdAt": "2026-12-08T02:00:00.000Z",
                  "updatedAt": "2026-12-08T02:00:00.000Z"
                }
              ]
            }
        """.trimIndent()

        val parsedList = json.decodeFromString<ApiResponseDto<List<HewanDto>>>(listJson)
        assertTrue(parsedList.success)
        assertEquals(2, parsedList.data?.size)

        val firstDomain = parsedList.data!![0].toDomain()
        assertEquals(1, firstDomain.id)
        assertEquals("2024-01-15", firstDomain.tanggalLahir)
        assertEquals(3750000, firstDomain.harga)
        assertEquals(StatusHewan.TERJUAL, firstDomain.status)

        val secondDomain = parsedList.data!![1].toDomain()
        assertEquals(2, secondDomain.id)
        assertNull(secondDomain.tanggalLahir)
        assertEquals(StatusHewan.TERSEDIA, secondDomain.status)

        val deleteJson = """{"success":true,"message":"Data hewan berhasil dihapus"}"""
        val parsedDelete = json.decodeFromString<ApiResponseDto<JsonElement>>(deleteJson)
        assertTrue(parsedDelete.success)
        assertEquals("Data hewan berhasil dihapus", parsedDelete.message)
        assertNull(parsedDelete.data)
    }

    @Test
    fun healthAndErrorDtos_ignoreUnknownAndSensitiveValueField() {
        val healthJson = """
            {
              "status": "UP",
              "message": "Server and Database are running smoothly",
              "timestamp": "2026-12-08T01:33:54.782Z",
              "database": "Connected"
            }
        """.trimIndent()
        val health = json.decodeFromString<HealthResponseDto>(healthJson)
        assertEquals("UP", health.status)
        assertEquals("Connected", health.database)

        val sensitiveValue = "SensitiveFieldInputDoNotMap"
        val errorJson = """
            {
              "success": false,
              "errors": [
                {
                  "type": "field",
                  "value": "$sensitiveValue",
                  "msg": "Password minimal 8 karakter",
                  "path": "password",
                  "location": "body"
                }
              ]
            }
        """.trimIndent()
        val errorDto = json.decodeFromString<ApiErrorResponseDto>(errorJson)
        assertEquals("Password minimal 8 karakter", errorDto.errors?.firstOrNull()?.msg)
        assertFalse(errorDto.toString().contains(sensitiveValue))
    }

    @Test
    fun hewanApiService_resolvesExactPathsMethodsAndResponseTypesAgainstBaseUrl() {
        val recordedCalls = mutableListOf<Pair<String, String>>()
        val mockTransportClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                recordedCalls.add(req.method to req.url.encodedPath)
                val bodyJson = when {
                    req.method == "GET" && req.url.encodedPath == "/api/v1/hewan" ->
                        """{"success":true,"message":"Data berhasil diambil!","data":[]}"""
                    req.method == "DELETE" ->
                        """{"success":true,"message":"Data hewan berhasil dihapus"}"""
                    else ->
                        """{"success":true,"message":"OK","data":{"id":7,"nama":"Sapi","jenis":"Sapi","tanggal_lahir":null,"harga":15000000,"status":"tersedia"}}"""
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(if (req.method == "POST") 201 else 200)
                    .message("OK")
                    .body(bodyJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val retrofit = NetworkClientFactory.createRetrofit(
            okHttpClient = mockTransportClient,
            json = json,
            baseUrl = "http://10.0.2.2:3000/api/v1/"
        )
        val service = retrofit.create(HewanApiService::class.java)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val future = CompletableFuture<Unit>()
        scope.launch {
            try {
                val sampleReq = HewanRequestDto("Sapi", "Sapi", null, 15000000, "tersedia")
                assertTrue(service.getAllHewan().isSuccessful)
                assertTrue(service.getHewanById(7).isSuccessful)
                assertEquals(201, service.createHewan(sampleReq).code())
                assertTrue(service.updateHewan(7, sampleReq).isSuccessful)
                val delRes = service.deleteHewan(7)
                assertTrue(delRes.isSuccessful)
                assertEquals("Data hewan berhasil dihapus", delRes.body()?.message)
                future.complete(Unit)
            } catch (t: Throwable) {
                future.completeExceptionally(t)
            }
        }

        try {
            future.get(10, TimeUnit.SECONDS)
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        } finally {
            scope.cancel()
        }

        assertEquals(
            listOf(
                "GET" to "/api/v1/hewan",
                "GET" to "/api/v1/hewan/7",
                "POST" to "/api/v1/hewan",
                "PUT" to "/api/v1/hewan/7",
                "DELETE" to "/api/v1/hewan/7"
            ),
            recordedCalls
        )
    }
}
