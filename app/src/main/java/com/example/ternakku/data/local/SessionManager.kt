package com.example.ternakku.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ternakku.domain.model.Account
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ternakku_session_preferences"
)

/**
 * Pengelola sesi autentikasi berbasis Preferences DataStore.
 *
 * Jaminan konsistensi, reliabilitas, & keamanan:
 * - Tidak pernah menggunakan `runBlocking`.
 * - Menyediakan cache token in-memory ([AtomicReference]) untuk pembacaan non-blocking di OkHttp Interceptor.
 * - Menggunakan [CompletableDeferred] (`initialLoadBarrier`) dalam blok `try/finally` (`NonCancellable`)
 *   sehingga barrier selalu selesai meskipun pembacaan awal DataStore gagal oleh exception apa pun.
 * - Apabila pembacaan awal DataStore gagal (mis. `IOException`, `CorruptionException`, atau runtime error),
 *   sistem menggunakan fallback aman `null` (dianggap belum login) dan tidak pernah mengasumsikan token valid.
 * - Mempropagasikan [CancellationException] dengan benar tanpa menelannya.
 * - Perubahan `cachedTokenRef` dan `mutationVersion` pada [saveToken], [saveSession], dan [clearToken]
 *   selalu dilakukan **setelah** operasi `dataStore.edit` berhasil agar cache dan persisted state tetap konsisten.
 * - Tidak pernah menyimpan password dan tidak pernah mencetak token ke log.
 */
class SessionManager(
    private val dataStore: DataStore<Preferences>,
    appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    constructor(
        context: Context,
        appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    ) : this(
        dataStore = context.applicationContext.sessionDataStore,
        appScope = appScope
    )

    private val cachedTokenRef = AtomicReference<String?>(null)
    private val initialLoadBarrier = CompletableDeferred<Unit>()
    private val writeMutex = Mutex()
    private var mutationVersion: Long = 0L

    /**
     * Aliran reaktif nilai token dari DataStore (`null` jika belum login, sesi dihapus, atau gagal baca).
     */
    val tokenFlow: Flow<String?> = dataStore.data
        .catch { throwable ->
            if (throwable is CancellationException) throw throwable
            if (throwable is Exception) {
                emit(emptyPreferences())
            } else {
                throw throwable
            }
        }
        .map { prefs ->
            prefs[KEY_AUTH_TOKEN]?.trim()?.takeIf { it.isNotEmpty() }
        }

    /**
     * Aliran reaktif metadata akun yang sedang login (tanpa password dan tanpa token).
     */
    val accountFlow: Flow<Account?> = dataStore.data
        .catch { throwable ->
            if (throwable is CancellationException) throw throwable
            if (throwable is Exception) {
                emit(emptyPreferences())
            } else {
                throw throwable
            }
        }
        .map { prefs ->
            val id = prefs[KEY_USER_ID]?.trim()?.takeIf { it.isNotEmpty() }
            val username = prefs[KEY_USERNAME]?.trim()?.takeIf { it.isNotEmpty() }
            if (id != null && username != null) {
                Account(
                    id = id,
                    username = username,
                    email = prefs[KEY_USER_EMAIL]?.trim()?.takeIf { it.isNotEmpty() }
                )
            } else {
                null
            }
        }

    val isInitialized: Boolean
        get() = initialLoadBarrier.isCompleted

    init {
        val initJob = appScope.launch {
            var startVersion: Long? = null
            var loadedPrefs: Preferences? = null
            try {
                startVersion = writeMutex.withLock { mutationVersion }
                loadedPrefs = dataStore.data.first()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // Fallback aman: kegagalan baca DataStore tidak pernah dianggap memiliki token valid.
                loadedPrefs = null
            } finally {
                withContext(NonCancellable) {
                    writeMutex.withLock {
                        if (startVersion != null && mutationVersion == startVersion) {
                            val loadedToken = loadedPrefs
                                ?.get(KEY_AUTH_TOKEN)
                                ?.trim()
                                ?.takeIf { it.isNotEmpty() }
                            cachedTokenRef.set(loadedToken)
                        } else if (startVersion == null && mutationVersion == 0L) {
                            // Dibatalkan sebelum sempat memperoleh startVersion dan belum ada mutasi:
                            // pastikan fallback aman null (jangan pernah asumsikan token valid).
                            cachedTokenRef.set(null)
                        }
                        initialLoadBarrier.complete(Unit)
                    }
                }
            }
        }
        // Jaring pengaman jika appScope sudah berstatus cancelled sebelum blok coroutine dijalankan.
        initJob.invokeOnCompletion {
            initialLoadBarrier.complete(Unit)
        }
    }

    /**
     * Menyimpan JWT token ke DataStore. Cache in-memory hanya diperbarui setelah penulisan DataStore berhasil.
     */
    suspend fun saveToken(token: String) {
        val normalizedToken = token.trim()
        require(normalizedToken.isNotEmpty()) { "Token tidak boleh kosong" }

        writeMutex.withLock {
            dataStore.edit { prefs ->
                prefs[KEY_AUTH_TOKEN] = normalizedToken
            }
            mutationVersion++
            cachedTokenRef.set(normalizedToken)
            initialLoadBarrier.complete(Unit)
        }
    }

    /**
     * Menyimpan JWT token beserta profil dasar [Account] secara atomik.
     * Cache in-memory hanya diperbarui setelah penulisan DataStore berhasil.
     */
    suspend fun saveSession(token: String, account: Account) {
        val normalizedToken = token.trim()
        val normalizedId = account.id.trim()
        val normalizedUsername = account.username.trim()
        val normalizedEmail = account.email?.trim()

        require(normalizedToken.isNotEmpty()) { "Token tidak boleh kosong" }
        require(normalizedId.isNotEmpty()) { "User ID tidak boleh kosong" }
        require(normalizedUsername.isNotEmpty()) { "Username tidak boleh kosong" }

        writeMutex.withLock {
            dataStore.edit { prefs ->
                prefs[KEY_AUTH_TOKEN] = normalizedToken
                prefs[KEY_USER_ID] = normalizedId
                prefs[KEY_USERNAME] = normalizedUsername
                if (!normalizedEmail.isNullOrEmpty()) {
                    prefs[KEY_USER_EMAIL] = normalizedEmail
                } else {
                    prefs.remove(KEY_USER_EMAIL)
                }
            }
            mutationVersion++
            cachedTokenRef.set(normalizedToken)
            initialLoadBarrier.complete(Unit)
        }
    }

    /**
     * Menunggu hingga pembacaan awal DataStore selesai, lalu mengembalikan token aktif.
     */
    suspend fun getToken(): String? {
        initialLoadBarrier.await()
        return cachedTokenRef.get()
    }

    /**
     * Alias eksplisit untuk memastikan barrier inisialisasi DataStore telah tuntas.
     */
    suspend fun awaitInitialization(): String? = getToken()

    /**
     * Membaca token dari cache in-memory secara non-blocking (O(1)).
     * Khusus dipanggil oleh OkHttp [com.example.ternakku.data.remote.AuthInterceptor].
     */
    fun getCachedToken(): String? = cachedTokenRef.get()

    /**
     * Menghapus JWT token dan seluruh metadata sesi dari DataStore, lalu mengosongkan cache in-memory
     * hanya setelah operasi penghapusan DataStore berhasil.
     */
    suspend fun clearToken() {
        writeMutex.withLock {
            dataStore.edit { prefs ->
                prefs.remove(KEY_AUTH_TOKEN)
                prefs.remove(KEY_USER_ID)
                prefs.remove(KEY_USERNAME)
                prefs.remove(KEY_USER_EMAIL)
            }
            mutationVersion++
            cachedTokenRef.set(null)
            initialLoadBarrier.complete(Unit)
        }
    }

    companion object {
        private val KEY_AUTH_TOKEN = stringPreferencesKey("auth_jwt_token")
        private val KEY_USER_ID = stringPreferencesKey("auth_user_id")
        private val KEY_USERNAME = stringPreferencesKey("auth_username")
        private val KEY_USER_EMAIL = stringPreferencesKey("auth_user_email")
    }
}
