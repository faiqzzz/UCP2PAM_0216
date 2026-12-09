package com.example.ternakku.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.ternakku.domain.model.Account
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import okio.Path.Companion.toPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext

class SessionManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun runSuspendTest(block: suspend (File, CoroutineScope) -> Unit) {
        val testFile = File(tempFolder.root, "session_${UUID.randomUUID()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val future = CompletableFuture<Unit>()

        scope.launch {
            try {
                block(testFile, scope)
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
    }

    @Test
    fun initialEmptyDataStore_completesBarrierAndReturnsNullToken() = runSuspendTest { file, scope ->
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file }
        )
        val sessionManager = SessionManager(dataStore = dataStore, appScope = scope)

        val token = sessionManager.getToken()
        assertTrue(sessionManager.isInitialized)
        assertNull(token)
        assertNull(sessionManager.getCachedToken())
    }

    @Test
    fun saveToken_persistsTokenAndUpdatesInMemoryCacheImmediately() = runSuspendTest { file, scope ->
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file }
        )
        val sessionManager = SessionManager(dataStore = dataStore, appScope = scope)

        val sampleToken = "sample-session-token-01"
        sessionManager.saveToken("  $sampleToken  ")

        assertEquals(sampleToken, sessionManager.getCachedToken())
        assertEquals(sampleToken, sessionManager.getToken())
        assertEquals(sampleToken, sessionManager.tokenFlow.first())
    }

    @Test
    fun prePopulatedDataStore_loadsTokenBeforeAwaitInitializationReturns() = runSuspendTest { file, scope ->
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file }
        )
        val persistedToken = "persisted-token-from-previous-launch"
        dataStore.edit { prefs ->
            prefs[stringPreferencesKey("auth_jwt_token")] = persistedToken
        }

        val freshSessionManager = SessionManager(dataStore = dataStore, appScope = scope)
        val loaded = freshSessionManager.awaitInitialization()

        assertTrue(freshSessionManager.isInitialized)
        assertEquals(persistedToken, loaded)
        assertEquals(persistedToken, freshSessionManager.getCachedToken())
    }

    @Test
    fun saveSessionAndClearToken_managesAccountAndClearsEverythingCleanly() = runSuspendTest { file, scope ->
        val dataStore = PreferenceDataStoreFactory.createWithPath(
            scope = scope,
            produceFile = { file.absolutePath.toPath() }
        )
        val sessionManager = SessionManager(dataStore = dataStore, appScope = scope)

        val sampleAccount = Account(
            id = "b4d33efb-0fe4-46af-a86c-7bc5cf4a5eb5",
            username = "peternak_uji",
            email = "peternak@ternakku.local"
        )
        sessionManager.saveSession(token = "active-token-xyz", account = sampleAccount)

        assertEquals("active-token-xyz", sessionManager.getToken())
        val storedAccount = sessionManager.accountFlow.first()
        assertEquals(sampleAccount.id, storedAccount?.id)
        assertEquals(sampleAccount.username, storedAccount?.username)
        assertEquals(sampleAccount.email, storedAccount?.email)

        sessionManager.clearToken()

        assertNull(sessionManager.getCachedToken())
        assertNull(sessionManager.getToken())
        assertNull(sessionManager.tokenFlow.first())
        assertNull(sessionManager.accountFlow.first())
    }

    @Test(expected = IllegalArgumentException::class)
    fun saveToken_blankInput_throwsIllegalArgumentException() = runSuspendTest { file, scope ->
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file }
        )
        val sessionManager = SessionManager(dataStore = dataStore, appScope = scope)
        sessionManager.saveToken("   ")
    }

    @Test
    fun initialDataStoreLoadFailure_nonIoException_completesBarrierAndFallsBackToNull() =
        runSuspendTest { _, scope ->
            val failingLoadDataStore = FaultInjectableDataStore(
                failInitialReadWith = IllegalStateException("Simulated corrupted preferences failure")
            )
            val sessionManager = SessionManager(dataStore = failingLoadDataStore, appScope = scope)

            val loadedToken = sessionManager.getToken()
            assertTrue("Barrier must still complete when initial load fails", sessionManager.isInitialized)
            assertNull("Failed initial load must safely fall back to null token", loadedToken)
            assertNull(sessionManager.getCachedToken())
        }

    @Test
    fun saveTokenAndSaveSessionFailure_doesNotMutateCachedTokenBeforePersistSucceeds() =
        runSuspendTest { _, scope ->
            val controllableDataStore = FaultInjectableDataStore()
            val sessionManager = SessionManager(dataStore = controllableDataStore, appScope = scope)
            sessionManager.awaitInitialization()

            // Kegagalan save pertama saat cache masih null
            controllableDataStore.nextUpdateFailure = IOException("Simulated disk write error")
            try {
                sessionManager.saveToken("unpersisted-token")
                fail("Expected IOException from saveToken")
            } catch (_: IOException) {
                // Expected
            }
            assertNull("Cache must stay null when saveToken fails", sessionManager.getCachedToken())

            // Simpan token awal yang berhasil
            sessionManager.saveToken("persisted-stable-token")
            assertEquals("persisted-stable-token", sessionManager.getCachedToken())

            // Kegagalan saveSession berikutnya tidak boleh menimpa token lama yang masih sah di DataStore
            controllableDataStore.nextUpdateFailure = IOException("Simulated session write error")
            try {
                sessionManager.saveSession(
                    token = "failed-new-token",
                    account = Account(id = "uuid-1", username = "user1")
                )
                fail("Expected IOException from saveSession")
            } catch (_: IOException) {
                // Expected
            }
            assertEquals(
                "Cache must retain previous persisted token when saveSession fails",
                "persisted-stable-token",
                sessionManager.getCachedToken()
            )
        }

    @Test
    fun clearTokenFailure_preservesCachedTokenConsistentWithPersistedDataStore() =
        runSuspendTest { _, scope ->
            val controllableDataStore = FaultInjectableDataStore()
            val sessionManager = SessionManager(dataStore = controllableDataStore, appScope = scope)
            sessionManager.awaitInitialization()

            sessionManager.saveToken("active-persisted-token")
            assertEquals("active-persisted-token", sessionManager.getCachedToken())

            controllableDataStore.nextUpdateFailure = IOException("Simulated disk failure during clear")
            try {
                sessionManager.clearToken()
                fail("Expected IOException from clearToken")
            } catch (_: IOException) {
                // Expected
            }

            assertEquals(
                "Cached token must not be cleared when DataStore clear fails",
                "active-persisted-token",
                sessionManager.getCachedToken()
            )
            assertEquals("active-persisted-token", sessionManager.getToken())
        }

    @Test
    fun cancellationExceptionDuringDataStoreWrite_isPropagatedAndLeavesCacheIntact() =
        runSuspendTest { _, scope ->
            val controllableDataStore = FaultInjectableDataStore()
            val sessionManager = SessionManager(dataStore = controllableDataStore, appScope = scope)
            sessionManager.awaitInitialization()
            sessionManager.saveToken("token-before-cancel")

            controllableDataStore.nextUpdateFailure = CancellationException("Simulated coroutine cancellation")
            try {
                sessionManager.clearToken()
                fail("Expected CancellationException to be propagated")
            } catch (_: CancellationException) {
                // Expected
            }

            assertEquals("token-before-cancel", sessionManager.getCachedToken())
        }

    @Test
    fun initCancelledWhileWaitingForWriteMutex_completesBarrierAndFallsBackToNull() =
        runSuspendTest { _, callerScope ->
            val manualDispatcher = ManualQueueDispatcher()
            val initScope = CoroutineScope(SupervisorJob() + manualDispatcher)
            val mutexHeldSignal = CompletableDeferred<Unit>()
            val releaseWriteSignal = CompletableDeferred<Unit>()

            val blockingDataStore = FaultInjectableDataStore(
                onUpdateStart = {
                    mutexHeldSignal.complete(Unit)
                    releaseWriteSignal.await()
                    throw IOException("Simulated failed write while holding mutex")
                }
            )

            // 1. Buat SessionManager; coroutine init antre di manualDispatcher dan belum berjalan
            val sessionManager = SessionManager(dataStore = blockingDataStore, appScope = initScope)

            // 2. Coroutine lain menahan writeMutex lewat saveToken()
            val failingWriteJob = callerScope.launch {
                try {
                    sessionManager.saveToken("unpersisted-token")
                } catch (_: IOException) {
                    // Expected
                }
            }
            mutexHeldSignal.await()

            // 3. Jalankan init hingga mencapai writeMutex.withLock { mutationVersion } dan tersuspensi
            manualDispatcher.drain()

            // 4. Batalkan initScope SAAT init sedang menunggu writeMutex
            initScope.cancel()

            // 5. Lepaskan writeMutex dan habiskan antrean finalizer NonCancellable
            releaseWriteSignal.complete(Unit)
            failingWriteJob.join()
            manualDispatcher.drain()

            assertTrue("Barrier must complete even if cancelled while waiting on writeMutex", sessionManager.isInitialized)
            assertNull("Cancelled init without successful write must fall back safely to null", sessionManager.getToken())
            assertNull(sessionManager.getCachedToken())
        }

    @Test
    fun initCancelledWhileWaitingForWriteMutex_whenConcurrentSaveSucceeds_preservesSavedToken() =
        runSuspendTest { _, callerScope ->
            val manualDispatcher = ManualQueueDispatcher()
            val initScope = CoroutineScope(SupervisorJob() + manualDispatcher)
            val mutexHeldSignal = CompletableDeferred<Unit>()
            val releaseWriteSignal = CompletableDeferred<Unit>()

            val blockingDataStore = FaultInjectableDataStore(
                onUpdateStart = {
                    mutexHeldSignal.complete(Unit)
                    releaseWriteSignal.await()
                }
            )

            val sessionManager = SessionManager(dataStore = blockingDataStore, appScope = initScope)

            val saveJob = callerScope.launch {
                sessionManager.saveToken("saved-while-init-waiting")
            }
            mutexHeldSignal.await()

            // Init masuk ke try lalu tersuspensi menunggu writeMutex
            manualDispatcher.drain()

            // Batalkan initScope saat menunggu writeMutex
            initScope.cancel()

            // Biarkan saveToken selesai sukses lalu habiskan finalizer init
            releaseWriteSignal.complete(Unit)
            saveJob.join()
            manualDispatcher.drain()

            assertTrue(sessionManager.isInitialized)
            assertEquals("saved-while-init-waiting", sessionManager.getToken())
            assertEquals("saved-while-init-waiting", sessionManager.getCachedToken())
        }

    @Test
    fun initWithAlreadyCancelledScope_completesBarrierAndFallsBackToNull() =
        runSuspendTest { _, _ ->
            val cancelledScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            cancelledScope.cancel()

            val dataStore = FaultInjectableDataStore()
            val sessionManager = SessionManager(dataStore = dataStore, appScope = cancelledScope)

            val token = sessionManager.getToken()
            assertTrue("Barrier must complete even if appScope was already cancelled", sessionManager.isInitialized)
            assertNull(token)
            assertNull(sessionManager.getCachedToken())
        }

    /**
     * Dispatcher antrean manual untuk pengujian konkurensi deterministik tanpa `Thread.sleep`.
     */
    private class ManualQueueDispatcher : CoroutineDispatcher() {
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

    /**
     * In-memory [DataStore] khusus pengujian untuk menyimulasikan kegagalan baca awal
     * maupun kegagalan/penahanan tulis (`edit`/`updateData`) secara deterministik.
     */
    private class FaultInjectableDataStore(
        private val failInitialReadWith: Exception? = null,
        private val onUpdateStart: (suspend () -> Unit)? = null
    ) : DataStore<Preferences> {

        private val state = MutableStateFlow(emptyPreferences())

        @Volatile
        var nextUpdateFailure: Exception? = null

        override val data: Flow<Preferences> = if (failInitialReadWith != null) {
            flow { throw failInitialReadWith }
        } else {
            state
        }

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences
        ): Preferences {
            onUpdateStart?.invoke()
            val failure = nextUpdateFailure
            if (failure != null) {
                nextUpdateFailure = null
                throw failure
            }
            val mutable: MutablePreferences = state.value.toMutablePreferences()
            val updated = transform(mutable)
            state.value = updated
            return updated
        }
    }
}
