package com.example.ternakku.ui

import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Account
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.repository.AuthRepository
import com.example.ternakku.domain.repository.HewanRepository
import com.example.ternakku.domain.validation.ValidatedHewanData
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.CoroutineContext

/**
 * Dispatcher antrean deterministik untuk pengujian ViewModel di JVM
 * tanpa `Thread.sleep`, tanpa `runBlocking`, dan tanpa ketergantungan `Dispatchers.Main`.
 */
class ManualQueueDispatcher : CoroutineDispatcher() {
    private val queue = ConcurrentLinkedQueue<Runnable>()

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        queue.add(block)
    }

    fun drain() {
        while (true) {
            val next = queue.poll() ?: break
            next.run()
        }
    }
}

class FakeAuthRepository(
    initialToken: String? = null,
    initialAccount: Account? = null
) : AuthRepository {

    val tokenState = MutableStateFlow(initialToken)
    val accountState = MutableStateFlow(initialAccount)

    override val tokenFlow: Flow<String?> = tokenState
    override val currentAccountFlow: Flow<Account?> = accountState

    var loginCallCount = 0
        private set
    var registerCallCount = 0
        private set
    var logoutCallCount = 0
        private set

    var onLogin: suspend (String, String) -> ApiResult<Account> = { _, _ ->
        error("onLogin handler not configured")
    }
    var onRegister: suspend (String, String, String) -> ApiResult<Account> = { _, _, _ ->
        error("onRegister handler not configured")
    }
    var onLogout: suspend () -> ApiResult<Unit> = {
        tokenState.value = null
        accountState.value = null
        ApiResult.Success(Unit, "Logout berhasil")
    }

    override suspend fun register(
        username: String,
        email: String,
        password: String
    ): ApiResult<Account> {
        registerCallCount++
        return onRegister(username, email, password)
    }

    override suspend fun login(email: String, password: String): ApiResult<Account> {
        loginCallCount++
        return onLogin(email, password)
    }

    override suspend fun logout(): ApiResult<Unit> {
        logoutCallCount++
        return onLogout()
    }

    override suspend fun hasActiveSession(): Boolean = !tokenState.value.isNullOrBlank()
}

class FakeHewanRepository : HewanRepository {

    var getAllCallCount = 0
        private set
    var getByIdCallCount = 0
        private set
    var createCallCount = 0
        private set
    var updateCallCount = 0
        private set
    var deleteCallCount = 0
        private set

    var onGetAll: suspend () -> ApiResult<List<Hewan>> = { ApiResult.Success(emptyList()) }
    var onGetById: suspend (Int) -> ApiResult<Hewan> = { error("onGetById not configured") }
    var onCreate: suspend (ValidatedHewanData) -> ApiResult<Hewan> = { error("onCreate not configured") }
    var onUpdate: suspend (Int, ValidatedHewanData) -> ApiResult<Hewan> = { _, _ -> error("onUpdate not configured") }
    var onDelete: suspend (Int) -> ApiResult<Unit> = { ApiResult.Success(Unit, "Data hewan berhasil dihapus") }

    override suspend fun getAllHewan(): ApiResult<List<Hewan>> {
        getAllCallCount++
        return onGetAll()
    }

    override suspend fun getHewanById(id: Int): ApiResult<Hewan> {
        getByIdCallCount++
        return onGetById(id)
    }

    override suspend fun createHewan(input: ValidatedHewanData): ApiResult<Hewan> {
        createCallCount++
        return onCreate(input)
    }

    override suspend fun updateHewan(id: Int, input: ValidatedHewanData): ApiResult<Hewan> {
        updateCallCount++
        return onUpdate(id, input)
    }

    override suspend fun deleteHewan(id: Int): ApiResult<Unit> {
        deleteCallCount++
        return onDelete(id)
    }

    override fun observeAllHewan(): Flow<ApiResult<List<Hewan>>> = flow {
        emit(ApiResult.Loading)
        emit(getAllHewan())
    }

    override fun observeHewanById(id: Int): Flow<ApiResult<Hewan>> = flow {
        emit(ApiResult.Loading)
        emit(getHewanById(id))
    }
}
