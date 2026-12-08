# TERNAKKU ANDROID ARCHITECTURE BLUEPRINT (REVISED)

**Proyek:** TernakKU — Aplikasi Android Manajemen Katalog Hewan Ternak  
**Path Project Android:** `C:\Users\Pro Laptop\AndroidStudioProjects\TernakKU`  
**Acuan Kontrak Backend:** `TERNakku_API_INTEGRATION_SPEC.md` (Express `4.22.1`, Sequelize `6.37.8`, MariaDB/MySQL, JWT `HS256`)  
**Target Eksekusi & Pengujian:** **Android Studio Emulator Only** (`minSdk 24`, `targetSdk 37`, `compileSdk 37`)  
**Status Dokumen:** Pedoman Arsitektur Pra-Implementasi *(Revisi Review 1 — Belum ada perubahan kode sumber, dependency, maupun eksekusi Gradle Sync)*

---

## Daftar Isi

1. [Evaluasi Kesesuaian Pendekatan terhadap Project Aktual](#1-evaluasi-kesesuaian-pendekatan-terhadap-project-aktual)
2. [Konfigurasi Lingkungan Jaringan & Keamanan (Emulator-Only)](#2-konfigurasi-lingkungan-jaringan--keamanan-emulator-only)
3. [Struktur Package dan Folder Final](#3-struktur-package-dan-folder-final)
4. [Tanggung Jawab Setiap Layer dan Class](#4-tanggung-jawab-setiap-layer-dan-class)
5. [Rancangan SessionManager & Alur Authentication JWT (Bebas Race Condition)](#5-rancangan-sessionmanager--alur-authentication-jwt-bebas-race-condition)
6. [Rancangan Alur CRUD (+ Search) Hewan, Date Handling, & Protokol DELETE](#6-rancangan-alur-crud--search-hewan-date-handling--protokol-delete)
7. [Rancangan UI State dan Error Handling](#7-rancangan-ui-state-dan-error-handling)
8. [Daftar Kandidat Dependency & Prosedur Verifikasi Build](#8-daftar-kandidat-dependency--prosedur-verifikasi-build)
9. [Rancangan Konfigurasi AndroidManifest & Network Security](#9-rancangan-konfigurasi-androidmanifest--network-security)
10. [Tahapan Implementasi Final Berdasarkan Prioritas & Ketergantungan](#10-tahapan-implementasi-final-berdasarkan-prioritas--ketergantungan)

---

## 1. Evaluasi Kesesuaian Pendekatan terhadap Project Aktual

Berdasarkan inspeksi terhadap file konfigurasi aktual project (`Gradle 9.6.0`, `AGP 9.4.1`, `Kotlin 2.2.10`, `compileSdk = release(37)`, `targetSdk = 37`, `minSdk = 24`, `JavaVersion.VERSION_11`, `Compose BOM 2026.02.01`), pendekatan teknologi yang ditetapkan **selaras dengan struktur project aktual**:

| Komponen Pendekatan | Evaluasi terhadap Konfigurasi Project Aktual & Kontrak API | Kesimpulan |
| :--- | :--- | :---: |
| **Kotlin (`2.2.10`)** | Dikompilasi melalui *Built-in Kotlin* pada **AGP `9.4.1`** tanpa plugin `org.jetbrains.kotlin.android` terpisah. | Sesuai |
| **Jetpack Compose** | Sudah aktif (`buildFeatures { compose = true }`) dengan `composeBom = "2026.02.01"`, Material 3, dan `activity-compose = "1.13.0"`. | Sesuai |
| **Single-module (`:app`)** | Tepat untuk skala 2 domain utama (`Auth` dan `Hewan`). Dipadukan dengan **Manual Dependency Injection (`AppContainer`)** sehingga tidak membebani build AGP 9 dengan anotasi KSP/Hilt. | Sesuai |
| **MVVM + Repository Pattern** | Mengisolasi UI Compose dari perbedaan struktur envelope JSON backend (`/api/v1/auth/*` tanpa field `success` vs `/api/v1/hewan/*` dengan field `success`). | Sesuai |
| **Retrofit + OkHttp** | Mendukung `Response<T>` untuk inspeksi eksplisit kode HTTP (`200`, `201`, `400`, `401`, `403`, `404`, `500`, `503`) dan injeksi JWT melalui `AuthInterceptor`. | Sesuai |
| **Kotlinx Serialization** | Mendukung deserialisasi JSON ketat maupun aman (`ignoreUnknownKeys = true` untuk mengabaikan field sensitif `errors[].value`) serta *Type-Safe Routes* pada Navigation Compose. | Sesuai |
| **Coroutines + StateFlow** | Menjadi tulang punggung *Unidirectional Data Flow* (UDF) serta fitur **Search & Filter** di sisi client karena `GET /api/v1/hewan` tidak menyediakan query pencarian di server. | Sesuai |
| **DataStore Preferences** | Penyimpanan asinkron berbasis `Flow` untuk sesi JWT (`token`, `userId`, `username`) yang mendukung observasi status autentikasi secara reaktif. | Sesuai |
| **Navigation Compose** | Mengelola perpindahan layar dalam arsitektur *Single-Activity* (`MainActivity`) dengan proteksi rute berbasis status sesi. | Sesuai |

---

## 2. Konfigurasi Lingkungan Jaringan & Keamanan (Emulator-Only)

Seluruh pengembangan dan pengujian aplikasi Android dilakukan **hanya menggunakan Android Studio Emulator** (tanpa perangkat HP fisik).

### 2.1 Ketentuan `BASE_URL` & Pemisahan `BuildConfig`
- **Lingkungan Development (`debug`)**:
  - Backend Express berjalan di komputer host pada port `3000`.
  - `BASE_URL` ditetapkan secara eksklusif ke:
    ```text
    http://10.0.2.2:3000/api/v1/
    ```
  - **Larangan**:
    - **Jangan** menggunakan `localhost` atau `127.0.0.1` pada kode Android karena di dalam Android Emulator alamat tersebut mengarah ke loopback internal emulator sendiri, bukan ke komputer host.
    - **Tidak perlu** menyiapkan konfigurasi IP LAN maupun `adb reverse`.
  - Untuk endpoint `/health` yang berada di root server (`http://10.0.2.2:3000/health`), Retrofit menggunakan leading slash `@GET("/health")` agar otomatis me-*resolve* terhadap host & port dari `BuildConfig.BASE_URL`.
- **Lingkungan Produksi (`release`)**:
  - Wajib menggunakan protokol **HTTPS** (contoh placeholder konfigurasi: `https://api.ternakku.example.com/api/v1/`).
  - Tidak pernah menggunakan HTTP cleartext maupun alamat khusus emulator `10.0.2.2`.
- **Implementasi melalui `BuildConfig`**:
  - Mengingat pada AGP `9.4.1` pembuatan `BuildConfig` nonaktif secara default, `app/build.gradle.kts` nantinya perlu mengaktifkan `buildFeatures { buildConfig = true }` serta mendeklarasikan `buildConfigField("String", "BASE_URL", ...)` secara terpisah pada blok `buildTypes.debug` dan `buildTypes.release`.
  - `NetworkClientFactory` hanya membaca `BuildConfig.BASE_URL` dan `BuildConfig.DEBUG` tanpa menyimpan konstanta URL hardcoded di layer jaringan.

### 2.2 Kebijakan Network Security (Cleartext Khusus Development vs HTTPS Produksi)
- **Larangan Global Cleartext**: Atribut `android:usesCleartextTraffic="true"` **tidak digunakan** pada `AndroidManifest.xml` utama agar konfigurasi HTTP tidak terbawa ke build produksi (`release`).
- **Pemisahan Berbasis Build Variant (`src/main` vs `src/debug`)**:
  1. **Konfigurasi Produksi (`app/src/main/res/xml/network_security_config.xml`)**:
     Menolak seluruh koneksi HTTP cleartext (`cleartextTrafficPermitted="false"`), sehingga aplikasi produksi hanya mengizinkan koneksi **HTTPS**.
  2. **Konfigurasi Development (`app/src/debug/res/xml/network_security_config.xml`)**:
     Meng-override konfigurasi hanya pada build `debug`. Secara default tetap menolak cleartext untuk semua domain (`base-config cleartextTrafficPermitted="false"`), dan **hanya mengizinkan HTTP cleartext secara spesifik untuk alamat host emulator `10.0.2.2`**.

---

## 3. Struktur Package dan Folder Final

Struktur final modul tunggal `:app` di bawah package `com.example.ternakku`:

```text
app/src/
├── main/
│   ├── AndroidManifest.xml                         # Permission INTERNET, TernakKUApplication, @xml/network_security_config
│   ├── java/com/example/ternakku/
│   │   ├── TernakKUApplication.kt                  # Custom Application pemegang instance AppContainer
│   │   ├── MainActivity.kt                         # Single-Activity host untuk TernakKUNavHost
│   │   │
│   │   ├── di/
│   │   │   ├── AppContainer.kt                     # Manual DI container (DataStore, Network, Repositories)
│   │   │   └── AppViewModelProvider.kt             # Factory terpusat pembuatan seluruh ViewModel
│   │   │
│   │   ├── data/
│   │   │   ├── local/
│   │   │   │   └── SessionManager.kt               # DataStore Preferences + AtomicReference token + init barrier
│   │   │   ├── remote/
│   │   │   │   ├── AuthInterceptor.kt              # OkHttp Interceptor bebas runBlocking (baca token in-memory)
│   │   │   │   ├── ApiErrorParser.kt               # Unified parser untuk 3 format error JSON backend
│   │   │   │   ├── NetworkClientFactory.kt         # Builder Json, OkHttpClient, & Retrofit berbasis BuildConfig
│   │   │   │   ├── api/
│   │   │   │   │   ├── AuthApiService.kt           # POST auth/register, POST auth/login, GET /health
│   │   │   │   │   └── HewanApiService.kt          # GET, GET/{id}, POST, PUT/{id}, DELETE/{id} hewan
│   │   │   │   └── dto/
│   │   │   │       ├── request/
│   │   │   │       │   ├── RegisterRequestDto.kt
│   │   │   │       │   ├── LoginRequestDto.kt
│   │   │   │       │   └── HewanRequestDto.kt
│   │   │   │       └── response/
│   │   │   │           ├── AuthResponseDtos.kt     # RegisterResponseDto, RegisterUserDto, LoginResponseDto, LoginUserDto
│   │   │   │           ├── HewanResponseDtos.kt    # HewanBaseResponseDto<T>, HewanDto
│   │   │   │           ├── HealthResponseDto.kt    # HealthResponseDto
│   │   │   │           └── ApiErrorResponseDto.kt  # ApiErrorResponseDto, ValidationFieldErrorDto (tanpa 'value')
│   │   │   └── repository/
│   │   │       ├── AuthRepository.kt               # Operasi register, login, logout, checkHealth
│   │   │       └── HewanRepository.kt              # Operasi CRUD hewan + await session init + auto-clear 401/403
│   │   │
│   │   ├── domain/
│   │   │   ├── common/
│   │   │   │   ├── ApiResult.kt                    # Sealed interface Success<T> & Error
│   │   │   │   └── DateUtils.kt                    # Konversi & validasi tanggal YYYY-MM-DD kompatibel minSdk 24
│   │   │   ├── model/
│   │   │   │   ├── UserSession.kt                  # id: String (UUID), username: String, token: String
│   │   │   │   ├── Hewan.kt                        # Domain model Hewan + ekstensi mapper DTO <-> Domain
│   │   │   │   └── StatusHewan.kt                  # Enum TERSEDIA("tersedia"), TERJUAL("terjual")
│   │   │   └── validation/
│   │   │       ├── AuthValidator.kt                # Validasi input Register & Login
│   │   │       └── HewanValidator.kt               # Validasi input Hewan (nama, jenis, harga > 0, tanggal YYYY-MM-DD)
│   │   │
│   │   └── ui/
│   │       ├── navigation/
│   │       │   ├── TernakKURoutes.kt               # @Serializable route definitions
│   │       │   ├── SessionViewModel.kt             # Ekspos StateFlow<SessionUiState> untuk gerbang navigasi root
│   │       │   └── TernakKUNavHost.kt              # NavHost utama + Session Gate (Checking / Auth / Unauth)
│   │       ├── components/
│   │       │   ├── LoadingStateView.kt
│   │       │   ├── ErrorStateView.kt
│   │       │   ├── EmptyStateView.kt
│   │       │   ├── StatusBadge.kt
│   │       │   └── ConfirmDeleteDialog.kt
│   │       ├── screen/
│   │       │   ├── auth/
│   │       │   │   ├── LoginViewModel.kt
│   │       │   │   ├── LoginScreen.kt
│   │       │   │   ├── RegisterViewModel.kt
│   │       │   │   └── RegisterScreen.kt
│   │       │   └── hewan/
│   │       │       ├── list/
│   │       │       │   ├── HewanListViewModel.kt
│   │       │       │   └── HewanListScreen.kt
│   │       │       ├── detail/
│   │       │       │   ├── HewanDetailViewModel.kt
│   │       │       │   └── HewanDetailScreen.kt
│   │       │       └── form/
│   │       │           ├── HewanFormViewModel.kt
│   │       │           └── HewanFormScreen.kt
│   │       └── theme/
│   │           ├── Color.kt
│   │           ├── Theme.kt
│   │           └── Type.kt
│   └── res/
│       └── xml/
│           └── network_security_config.xml         # PRODUKSI: cleartextTrafficPermitted="false" (HTTPS Only)
│
└── debug/
    └── res/
        └── xml/
            └── network_security_config.xml         # DEVELOPMENT: cleartext diizinkan HANYA ke domain 10.0.2.2
```

---

## 4. Tanggung Jawab Setiap Layer dan Class

| Layer | Class / Komponen | Tanggung Jawab Utama & Batasan |
| :--- | :--- | :--- |
| **DI (`di/`)** | `TernakKUApplication`, `AppContainer`, `AppViewModelProvider` | Membuat dan memegang referensi *singleton* untuk `CoroutineScope` aplikasi, `DataStore`, `SessionManager`, `Retrofit`, `AuthRepository`, dan `HewanRepository`, serta menyuntikkannya ke `ViewModel`. |
| **Data - Local (`data/local/`)** | `SessionManager` | Mengelola baca/tulis sesi JWT di DataStore Preferences, menyinkronkan token ke `AtomicReference<String?>` secara deterministik sebelum mempublikasikan state sesi, serta menyediakan `suspend fun awaitInitialization()` agar tidak ada request terproteksi berjalan sebelum pembacaan awal DataStore tuntas. |
| **Data - Remote (`data/remote/`)** | `AuthInterceptor` | Membaca token dari `AtomicReference` di memori (tanpa `runBlocking`) dan menyisipkan header `Authorization: Bearer <token>` pada endpoint terproteksi (`/api/v1/hewan*`). Melewati `/api/v1/auth/*` dan `/health`. |
| **Data - Remote (`data/remote/`)** | `NetworkClientFactory`, `AuthApiService`, `HewanApiService`, `DTOs`, `ApiErrorParser` | Mengonfigurasi `Json` (`ignoreUnknownKeys = true`), `OkHttpClient` (`redactHeader("Authorization")`), dan `Retrofit` (`BuildConfig.BASE_URL`); memetakan kontrak JSON aktual backend; dan menerjemahkan error HTTP/jaringan menjadi pesan bersih tanpa membocorkan `errors[].value`. |
| **Data - Repository (`data/repository/`)** | `AuthRepository`, `HewanRepository` | Menjembatani sumber data ke `ViewModel` dalam `ApiResult<T>`. `HewanRepository` wajib menunggu inisialisasi `SessionManager` selesai sebelum memanggil API, memetakan `HewanDto` ke domain `Hewan`, dan otomatis memanggil `clearSession()` saat menerima HTTP `401`/`403`. |
| **Domain (`domain/`)** | `Hewan`, `StatusHewan`, `UserSession`, `ApiResult`, `DateUtils`, `AuthValidator`, `HewanValidator` | Menyimpan model bisnis murni bebas dependensi Retrofit/Compose, utilitas tanggal ISO `YYYY-MM-DD`, serta aturan validasi form di sisi client. |
| **UI (`ui/`)** | `SessionViewModel`, `TernakKUNavHost`, `*ViewModel`, `*Screen` | Merender tampilan Compose berbasis `StateFlow` (`collectAsStateWithLifecycle()`), menahan render rute terproteksi selama `SessionUiState.Checking`, dan meneruskan interaksi pengguna sebagai event ke `ViewModel`. |

---

## 5. Rancangan SessionManager & Alur Authentication JWT (Bebas Race Condition)

### 5.1 Arsitektur `SessionManager` untuk Mencegah Race Condition & Tanpa `runBlocking`

Masalah klasik integrasi DataStore + OkHttp Interceptor adalah:
1. Penggunaan `runBlocking { dataStore.data.first() }` di dalam `Interceptor` berpotensi memblokir thread pool OkHttp atau memicu deadlock.
2. Penggunaan variabel `@Volatile var cachedToken: String?` biasa yang diisi secara paralel oleh kolektor terpisah berisiko menimbulkan *race condition*: UI sudah bernavigasi ke `HewanListScreen` dan menembak `GET /api/v1/hewan` ketika `cachedToken` masih `null`, sehingga request terkirim tanpa header `Authorization` dan ditolak `401` oleh server.

Untuk menghilangkan kedua risiko tersebut sepenuhnya, dirancang **mekanisme sinkronisasi 3 lapis**:

```kotlin
// Gambaran rancangan kontrak SessionManager (belum diimplementasikan ke source code)
class SessionManager(
    private val dataStore: DataStore<Preferences>,
    appScope: CoroutineScope // SupervisorJob() + Dispatchers.IO
) {
    private val cachedTokenRef = AtomicReference<String?>(null)
    private val initialLoadBarrier = CompletableDeferred<Unit>()
    private val writeMutex = Mutex()

    val sessionState: StateFlow<SessionUiState> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val token = prefs[KEY_TOKEN]?.takeIf { it.isNotBlank() }
            val userId = prefs[KEY_USER_ID]?.takeIf { it.isNotBlank() }
            val username = prefs[KEY_USERNAME]?.takeIf { it.isNotBlank() }

            // URUTAN KRITIS:
            // 1. Perbarui cachedTokenRef di memori TERLEBIH DAHULU
            // 2. Lepaskan barrier inisialisasi awal
            // 3. Baru kembalikan SessionUiState ke hilir (UI / NavHost)
            if (token != null && userId != null && username != null) {
                cachedTokenRef.set(token)
                initialLoadBarrier.complete(Unit)
                SessionUiState.Authenticated(UserSession(userId, username, token))
            } else {
                cachedTokenRef.set(null)
                initialLoadBarrier.complete(Unit)
                SessionUiState.Unauthenticated
            }
        }
        .stateIn(
            scope = appScope,
            started = SharingStarted.Eagerly, // Langsung mulai baca DataStore begitu Application hidup
            initialValue = SessionUiState.Checking
        )

    // Dipanggil oleh AuthInterceptor di thread OkHttp: O(1), thread-safe, TANPA runBlocking
    fun getCachedToken(): String? = cachedTokenRef.get()

    // Dipanggil oleh HewanRepository (suspend) sebelum request terproteksi dieksekusi
    suspend fun awaitInitialization(): String? {
        initialLoadBarrier.await()
        return cachedTokenRef.get()
    }

    suspend fun saveSession(session: UserSession) = writeMutex.withLock {
        require(session.token.isNotBlank()) { "Token tidak boleh kosong" }
        dataStore.edit { prefs ->
            prefs[KEY_TOKEN] = session.token
            prefs[KEY_USER_ID] = session.id
            prefs[KEY_USERNAME] = session.username
        }
        // Pastikan cachedTokenRef sudah terisi SEBELUM saveSession() kembali ke pemanggil (AuthRepository.login)
        cachedTokenRef.set(session.token)
        initialLoadBarrier.complete(Unit)
    }

    suspend fun clearSession() = writeMutex.withLock {
        // Kosongkan memori seketika agar request berikutnya tidak memakai token lama
        cachedTokenRef.set(null)
        dataStore.edit { it.clear() }
        initialLoadBarrier.complete(Unit)
    }
}
```

#### Jaminan Keamanan Konkurensi dari Rancangan di Atas:
1. **Gerbang 1 — Startup Gate di `TernakKUNavHost`**:
   Selama `sessionState` bernilai `SessionUiState.Checking`, `NavHost` hanya menampilkan layar pemuatan awal (*splash/loading indicator*) dan **belum menyusun (`compose`) `HewanListScreen`**. `HewanListScreen` baru di-compose setelah `sessionState` berubah menjadi `Authenticated`, yang secara matematis terjadi **setelah** `cachedTokenRef.set(token)` dan `initialLoadBarrier.complete(Unit)` selesai dijalankan.
2. **Gerbang 2 — Suspend Barrier & Pre-Flight Token Check di `HewanRepository`**:
   Di dalam `HewanRepository.executeProtected(...)` (konteks `suspend`), fungsi memanggil `val token = sessionManager.awaitInitialization()` terlebih dahulu:
   - Menjamin pembacaan awal DataStore 100% telah selesai tanpa `runBlocking`.
   - Jika `token.isNullOrBlank()`, `HewanRepository` langsung membatalkan pengiriman HTTP secara lokal (`ApiResult.Error(..., isUnauthorized = true)`) sehingga **tidak pernah ada request terproteksi yang terkirim ke server tanpa token**.
3. **Gerbang 3 — Atomic Write di `saveSession()` & `clearSession()`**:
   Dilindungi oleh `Mutex` (`writeMutex`). Saat login berhasil, `saveSession()` memperbarui DataStore sekaligus menetapkan `cachedTokenRef.set(session.token)` *sebelum* fungsi `login()` mengembalikan `ApiResult.Success` ke `LoginViewModel`. Begitu navigasi berpindah ke `HewanListScreen`, token di memori sudah pasti tersedia bagi `AuthInterceptor`.

### 5.2 Alur Lengkap Authentication & Penanganan Siklus Hidup JWT

```mermaid
sequenceDiagram
    participant App as Application / NavHost
    participant SM as SessionManager
    participant Repo as Auth / Hewan Repository
    participant Int as AuthInterceptor
    participant BE as Backend (10.0.2.2:3000)

    Note over App,SM: Startup Inisialisasi Sesi
    App->>SM: Observasi sessionState (initial = Checking)
    SM->>SM: Baca DataStore -> set cachedTokenRef -> complete initialLoadBarrier
    alt Token Tersimpan
        SM-->>App: Emit Authenticated -> Tampilkan HewanListScreen
    else Belum Ada Sesi
        SM-->>App: Emit Unauthenticated -> Tampilkan LoginScreen
    end

    Note over App,BE: Login & Simpan Sesi
    App->>Repo: AuthRepository.login(email, password)
    Repo->>BE: POST /api/v1/auth/login
    BE-->>Repo: 200 {"message":"Login Berhasil","token":"<JWT>","user":{"id":"...","username":"..."}}
    Repo->>SM: saveSession() [Mutex: tulis DataStore + cachedTokenRef.set(token)]
    SM-->>App: Emit Authenticated -> Navigasi ke HewanListScreen (popUpTo Login inclusive)

    Note over App,BE: Request Terproteksi (/api/v1/hewan*)
    App->>Repo: HewanRepository.getAllHewan()
    Repo->>SM: awaitInitialization() -> pastikan token != null
    Repo->>Int: Eksekusi Retrofit call
    Int->>SM: getCachedToken() [O(1) AtomicReference, tanpa runBlocking]
    Int->>BE: GET /api/v1/hewan + Header "Authorization: Bearer <token>"
    alt HTTP 200 / 201
        BE-->>Repo: Payload sukses -> Map ke Domain Model
    else HTTP 401 atau 403 (Token Tidak Valid / Expired > 24 Jam)
        BE-->>Repo: {"message":"Token tidak valid atau kadaluarsa"}
        Repo->>SM: clearSession() [cachedTokenRef.set(null) + clear DataStore]
        SM-->>App: Emit Unauthenticated -> Redirect otomatis ke LoginScreen
    end
```

**Catatan Penting Kontrak Auth Backend:**
- **Register (`POST /api/v1/auth/register`)**: Mengembalikan `201 Created` tanpa token JWT. Setelah sukses, pengguna diarahkan ke `LoginScreen` dengan `email` terisi otomatis. Tampilkan petunjuk kecil di UI Register mengenai normalisasi titik pada alamat `@gmail.com` oleh backend.
- **Login (`POST /api/v1/auth/login`)**: Hanya menerima `email` dan `password` (bukan `username`). Kegagalan kredensial mengembalikan HTTP `401` (`"User tidak ditemukan"` atau `"Password salah"`) yang **tidak** boleh memicu mekanisme *session expired*, melainkan ditampilkan langsung pada `LoginScreen`.
- **Header JWT**: `AuthInterceptor` wajib menulis `"Authorization"` dengan nilai `"Bearer $token"` (huruf `B` kapital diikuti satu spasi sesuai `auth.middleware.js`).
- **Logout**: Tidak ada endpoint logout di server; `AuthRepository.logout()` memanggil `sessionManager.clearSession()`.

---

## 6. Rancangan Alur CRUD (+ Search) Hewan, Date Handling, & Protokol DELETE

### 6.1 Ringkasan Operasi Katalog Hewan (`/api/v1/hewan`)

| Operasi | Endpoint Backend | Method Retrofit | Request Body | HTTP Sukses | Perilaku Khusus & Sinkronisasi UI |
| :--- | :--- | :--- | :--- | :---: | :--- |
| **Read List & Search** | `GET /api/v1/hewan` | `@GET("hewan")` | Tidak ada | `200` | Mengambil seluruh daftar (`ORDER BY createdAt DESC`). Pencarian `nama`/`jenis` & filter `StatusHewan` diproses secara reaktif di `HewanListViewModel` via `StateFlow` `combine(...)`. |
| **Read Detail** | `GET /api/v1/hewan/:id` | `@GET("hewan/{id}")` | Tidak ada | `200` | Mengambil data terbaru berdasarkan `id: Int`. Jika `id` tidak ada, backend mengembalikan **HTTP `404`**. |
| **Create Hewan** | `POST /api/v1/hewan` | `@POST("hewan")` | `HewanRequestDto` | `201` | Wajib divalidasi penuh oleh `HewanValidator` sebelum dikirim (karena validator server `hewan.validation.js` belum terpasang di route). Sukses → set flag refresh list & `popBackStack()`. |
| **Update Hewan** | `PUT /api/v1/hewan/:id` | `@PUT("hewan/{id}")` | `HewanRequestDto` | `200` | Pre-load data via `GET /hewan/{id}`, validasi penuh, lalu kirim 5 field utuh. Jika `id` tidak ditemukan, backend mengembalikan **HTTP `400`** (bukan `404`) dengan pesan `"Hewan tidak ditemukan"`. |
| **Delete Hewan** | `DELETE /api/v1/hewan/:id` | `@DELETE("hewan/{id}")` | Tidak ada | `200` | Wajib didahului `ConfirmDeleteDialog`. Response sukses `{"success":true,"message":"Data hewan berhasil dihapus"}` **tidak memiliki field `data`** (`data: T? = null`). |

### 6.2 Rancangan Date Handling (`minSdk 24` & Format `YYYY-MM-DD`)

Kolom `tanggal_lahir` pada backend bertipe `DATEONLY` (`allowNull: true`) yang mengharapkan string ISO **`YYYY-MM-DD`** (contoh: `"2024-01-15"`) atau `null` (dilarang mengirim string kosong `""`).

#### Evaluasi Kompatibilitas `minSdk 24` & Core Library Desugaring:
- Project aktual memiliki **`minSdk = 24`** (Android 7.0), sedangkan class `java.time.LocalDate`, `Instant`, `ZoneOffset`, dan `DateTimeFormatter` baru tersedia secara native mulai **Android API 26** (Android 8.0). Memanggil `java.time.LocalDate` tanpa *desugaring* pada `minSdk 24` akan memicu error Lint `NewApi` dan crash `NoClassDefFoundError` pada emulator API 24–25.
- Material 3 `DatePicker` (`rememberDatePickerState()`) merepresentasikan tanggal terpilih sebagai **`selectedDateMillis: Long?` dalam zona waktu UTC tepat pukul `00:00:00Z`**.

| Pendekatan | Kebutuhan Build | Kelebihan | Risiko / Kekurangan |
| :--- | :--- | :--- | :--- |
| **Opsi A (Direkomendasikan): `java.time.LocalDate` + Core Library Desugaring** | `isCoreLibraryDesugaringEnabled = true` di `compileOptions` + dependency `com.android.tools:desugar_jdk_libs` | Immutable, thread-safe, `DateTimeFormatter.ISO_LOCAL_DATE` secara native memvalidasi dan memformat persis `YYYY-MM-DD`, serta konversi `Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()` bebas bug pergeseran hari akibat timezone lokal. | Menambah satu dependency desugaring pada Gradle (sekitar beberapa ratus KB setelah build). |
| **Opsi B (Fallback Tanpa Desugaring): `SimpleDateFormat("yyyy-MM-dd", Locale.US)` + `TimeZone.getTimeZone("UTC")`** | Tidak ada perubahan Gradle | Tidak menambah dependency apa pun, bekerja langsung di `minSdk 24`. | `SimpleDateFormat` tidak *thread-safe* (wajib instansiasi baru tiap pemanggilan), wajib memaksa `isLenient = false`, `Locale.US`, dan `TimeZone("UTC")` agar tanggal `DatePicker` tidak bergeser 1 hari. |

**Keputusan Arsitektur (`DateUtils.kt`):**
1. Menggunakan **Opsi A (`java.time.LocalDate` + Core Library Desugaring)** sebagai rancangan utama karena paling aman dari bug zona waktu dan validasi kalender kabisat, dengan verifikasi kompilasi dilakukan pada Tahap 1. Apabila pada Tahap 1 diputuskan untuk meminimalkan konfigurasi Gradle tanpa desugaring, implementasi internal `DateUtils` dapat diganti ke Opsi B tanpa mengubah tanda tangan fungsi (*method signature*) di `ViewModel` maupun UI:
   - `fun utcMillisToIsoDate(utcMillis: Long): String` → menghasilkan `"YYYY-MM-DD"`.
   - `fun isoDateToUtcMillis(isoDate: String?): Long?` → mengonversi `"YYYY-MM-DD"` kembali ke UTC millis untuk inisialisasi `DatePicker` saat mode Edit.
   - `fun isValidIsoDateOrNull(value: String?): Boolean` → memastikan `null` atau valid `YYYY-MM-DD`.
2. Di UI `HewanFormScreen`, field `tanggal_lahir` bersifat *read-only text field* yang membuka `DatePickerDialog` saat diklik, dilengkapi tombol **"Hapus Tanggal"** untuk mengembalikan nilai ke `null`. Pengguna tidak mengetik string tanggal bebas sehingga format API `YYYY-MM-DD` selalu terjaga.

### 6.3 Protokol & Batasan Ketat Pengujian `DELETE`

Untuk menjaga integritas data acuan di database MariaDB lokal selama pengembangan dan verifikasi:
1. **Proteksi Data Uji ID `1`**: **DILARANG KERAS** menghapus record pengujian backend dengan **`id = 1`** (`TEST_UCP2_Domba_Garut`).
2. **Isolasi Data Uji Hapus**: Pengujian operasi `DELETE /api/v1/hewan/:id` **hanya boleh dilakukan menggunakan record khusus sementara** yang baru dibuat untuk tujuan pengujian hapus (misalnya melalui `POST /api/v1/hewan` dengan nama berawalan `TEMP_DELETE_TEST_...`).
3. **Persetujuan Eksplisit**: Baik dalam pengujian otomatis maupun verifikasi oleh agen/pengembang, **dilarang menjalankan request `DELETE` tanpa meminta dan memperoleh persetujuan eksplisit terlebih dahulu**.

---

## 7. Rancangan UI State dan Error Handling

### 7.1 Definisi UI State per Layar

1. **`SessionUiState` (Root Navigation Gate)**
   - `Checking`: Pembacaan awal DataStore sedang berlangsung; menahan komposisi layar terproteksi.
   - `Authenticated(session: UserSession)`: Sesi valid & `cachedToken` telah siap di memori.
   - `Unauthenticated`: Belum login atau sesi telah dibersihkan; arahkan ke `LoginRoute`.

2. **`CatalogListUiState` (`HewanListScreen`)**
   - `Loading`: Pengambilan awal daftar hewan sedang berlangsung.
   - `Success(items: List<Hewan>, totalAllItems: Int, isRefreshing: Boolean = false)`:
     - Jika `totalAllItems == 0`: tampilkan `EmptyStateView` (*"Belum ada data hewan ternak"*).
     - Jika `totalAllItems > 0 && items.isEmpty()`: tampilkan `EmptyStateView` pencarian (*"Tidak ada hewan yang cocok dengan kata kunci/filter"*).
   - `Error(message: String, isUnauthorized: Boolean = false)`: Menampilkan pesan kegagalan dan tombol **Coba Lagi**.

3. **`HewanDetailUiState` (`HewanDetailScreen`)**
   - `Loading` | `Success(hewan: Hewan, showDeleteDialog: Boolean, isDeleting: Boolean)` | `NotFound(message: String)` | `Error(message: String)`.

4. **Pemisahan `FormInputState` & `SubmissionUiState` (`Login`, `Register`, `HewanForm`)**
   - `FormInputState`: memegang nilai input setiap field beserta pesan validasi spesifik field (`usernameError`, `emailError`, `passwordError` atau `namaError`, `jenisError`, `hargaError`, `tanggalLahirError`).
   - `SubmissionUiState`: `Idle` | `Submitting` | `Success(message: String)` | `Error(message: String)`.
   - Ketika server menolak submit (misal `400 Email sudah digunakan` atau `401 Password salah`), hanya `SubmissionUiState` yang berubah menjadi `Error(message)`, sehingga seluruh teks yang sudah diketik pengguna di form **tetap utuh**.

### 7.2 Matriks Error Handling (`ApiErrorParser`)

| Skenario Error | Endpoint | Kode HTTP | Struktur Body Backend Aktual | Tindakan Aplikasi Android |
| :--- | :--- | :---: | :--- | :--- |
| Validasi Register gagal | `POST /api/v1/auth/register` | `400` | `{"success":false,"errors":[{"msg":"...","path":"...","value":"..."}]}` | Ekstrak daftar `errors[].msg`. **Abaikan `errors[].value`** (tidak dideklarasikan di DTO) agar password tidak tersimpan di objek error. |
| Email / Username duplikat | `POST /api/v1/auth/register` | `400` | `{"message":"Email sudah digunakan"}` | Tampilkan `message` di Snackbar/banner form Register. |
| Kredensial Login salah | `POST /api/v1/auth/login` | `401` | `{"message":"Password salah"}` / `{"message":"User tidak ditemukan"}` | Tampilkan `message` di form Login (`isUnauthorized = false`, tidak memicu clear session global). |
| Token tidak dikirim | `/api/v1/hewan*` | `401` | `{"message":"Akses ditolak, token tidak ada"}` | Dicegah oleh `SessionManager.awaitInitialization()`; bila tetap terjadi dari server, panggil `clearSession()` → redirect ke Login. |
| Token rusak / lewat 24 jam | `/api/v1/hewan*` | `403` | `{"message":"Token tidak valid atau kadaluarsa"}` | `HewanRepository` memanggil `clearSession()` → otomatis kembali ke `LoginScreen`. |
| Detail ID tidak ditemukan | `GET /api/v1/hewan/:id` | `404` | `{"success":false,"message":"Hewan tidak ditemukan"}` | Petakan ke `HewanDetailUiState.NotFound(message)`. |
| Update / Delete ID tidak ada | `PUT` / `DELETE /api/v1/hewan/:id` | **`400`** | `{"success":false,"message":"Hewan tidak ditemukan"}` | Baca `message` melalui `ApiErrorParser` (tidak bergantung pada kode `404` semata). |
| Pelanggaran constraint DB | `POST` / `PUT /api/v1/hewan` | `400` / `500` | `{"success":false,"message":"notNull Violation..."}` | Dicegah `HewanValidator`; fallback disanitasi menjadi pesan ramah pengguna. |
| Backend mati / Timeout | Semua endpoint | *(IOException)* | — | Tampilkan *"Tidak dapat terhubung ke server (10.0.2.2:3000). Pastikan backend Express menyala."* |

---

## 8. Daftar Kandidat Dependency & Prosedur Verifikasi Build

> **Pernyataan Verifikasi Teknis:**  
> Seluruh versi di bawah ini berstatus sebagai **Versi Kandidat (*Candidate Versions*)** hasil pencocokan spesifikasi terhadap konfigurasi project aktual (`Gradle 9.6.0`, `AGP 9.4.1` *Built-in Kotlin*, `Kotlin 2.2.10`, `compileSdk 37`, `minSdk 24`, `Compose BOM 2026.02.01`, `lifecycleRuntimeKtx 2.11.1`).  
> **Kompatibilitas final TIDAK diklaim 100% sebelum seluruh dependency diverifikasi secara nyata melalui *Gradle Sync* dan kompilasi aktual (`./gradlew assembleDebug`) pada Tahap 1 implementasi.**

### 8.1 Tabel Kandidat Plugin & Dependency

#### A. Kandidat Gradle Plugin
| Alias Catalog | Plugin ID | Versi Kandidat | Catatan Konfigurasi pada AGP `9.4.1` |
| :--- | :--- | :---: | :--- |
| `kotlin-serialization` | `org.jetbrains.kotlin.plugin.serialization` | **`2.2.10`** (`version.ref = "kotlin"`) | Mengikuti versi `kotlin = "2.2.10"` di `libs.versions.toml`. **Jangan** menambahkan plugin `org.jetbrains.kotlin.android` karena Kotlin sudah built-in di AGP `9.4.1`. |

#### B. Kandidat Library Dependencies
| Kategori | Artifact (`group:name`) | Versi Kandidat | Catatan Pemilihan & Rencana Fallback Saat Verifikasi Build |
| :--- | :--- | :---: | :--- |
| **ViewModel Compose** | `androidx.lifecycle:lifecycle-viewmodel-compose` | **`2.11.1`** | Mengacu pada `lifecycleRuntimeKtx = "2.11.1"` yang sudah ada di project. |
| **Lifecycle Compose** | `androidx.lifecycle:lifecycle-runtime-compose` | **`2.11.1`** | Mengacu pada `lifecycleRuntimeKtx = "2.11.1"` (`collectAsStateWithLifecycle`). |
| **Navigation Compose** | `androidx.navigation:navigation-compose` | **`2.9.7`** | Kandidat utama yang sejajar dengan `composeBom = "2026.02.01"` & mendukung rute `@Serializable`. *(Fallback jika diperlukan penyesuaian metadata saat sync: seri `2.9.x` sebelumnya atau `2.8.9`)*. |
| **Coroutines Android** | `org.jetbrains.kotlinx:kotlinx-coroutines-android` | **`1.10.2`** | Dipilih dibanding `1.11.0` karena `1.11.0` menargetkan Kotlin `2.2.20+`, sedangkan project memakai Kotlin `2.2.10`. |
| **Kotlinx Serialization** | `org.jetbrains.kotlinx:kotlinx-serialization-json` | **`1.9.0`** | Kandidat utama untuk Kotlin `2.2.x`. *(Fallback jika terjadi kendala resolusi: `1.8.1`)*. |
| **Retrofit Core** | `com.squareup.retrofit2:retrofit` | **`2.11.0`** | Kandidat stabil untuk `minSdk 24` & `Java 11`. |
| **Retrofit Serialization** | `com.squareup.retrofit2:converter-kotlinx-serialization` | **`2.11.0`** | Seversi dengan `retrofit` (`2.11.0`). |
| **OkHttp Core** | `com.squareup.okhttp3:okhttp` | **`4.12.0`** | Kandidat stabil non-KMP untuk Android. |
| **OkHttp Logging** | `com.squareup.okhttp3:logging-interceptor` | **`4.12.0`** | Seversi dengan `okhttp` (`4.12.0`), mendukung `redactHeader("Authorization")`. |
| **DataStore Preferences** | `androidx.datastore:datastore-preferences` | **`1.2.1`** | Kandidat utama penyimpanan sesi. *(Fallback konservatif bila terjadi isu metadata saat sync: `1.1.7`)*. |
| **Core Library Desugaring** *(untuk `java.time.LocalDate` di `minSdk 24`)* | `com.android.tools:desugar_jdk_libs` | **`2.1.5`** | Dipasang dengan konfigurasi `coreLibraryDesugaring(...)` jika menggunakan Opsi A (`java.time.LocalDate`). Diverifikasi terhadap AGP `9.4.1` saat Gradle Sync Tahap 1. |

### 8.2 Prosedur Verifikasi Wajib pada Tahap Implementasi
1. Tambahkan daftar kandidat ke `gradle/libs.versions.toml`, root `build.gradle.kts`, dan `app/build.gradle.kts`.
2. Jalankan **Gradle Sync** dan perintah kompilasi aktual (`./gradlew :app:compileDebugKotlin` / `./gradlew :app:assembleDebug`).
3. Periksa tidak adanya:
   - Konflik versi plugin AGP `9.4.1` (*Built-in Kotlin*) dengan `kotlin-serialization`.
   - Error *incompatible Kotlin binary metadata version* terhadap compiler `2.2.10`.
   - Peringatan Lint `NewApi` pada pemakaian `java.time.LocalDate` dengan `minSdk = 24`.
4. Jika salah satu kandidat gagal sync atau gagal kompilasi, terapkan versi *fallback* pada tabel di atas dan dokumentasikan versi aktual yang lulus build sebelum lanjut ke Tahap 2.

---

## 9. Rancangan Konfigurasi AndroidManifest & Network Security

Saat implementasi Tahap 1 dijalankan, konfigurasi manifest dan keamanan jaringan disusun sebagai berikut:

### 9.1 `app/src/main/AndroidManifest.xml`
- Menambahkan `<uses-permission android:name="android.permission.INTERNET" />`.
- Mendaftarkan `android:name=".TernakKUApplication"` pada `<application>`.
- Mendaftarkan `android:networkSecurityConfig="@xml/network_security_config"` pada `<application>` (**tanpa** `android:usesCleartextTraffic="true"`).
- Mempertahankan `android:windowSoftInputMode="adjustResize"` yang sudah ada pada `.MainActivity`.

### 9.2 `app/src/main/res/xml/network_security_config.xml` (Default / Produksi — HTTPS Only)
```xml
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <base-config cleartextTrafficPermitted="false" />
</network-security-config>
```

### 9.3 `app/src/debug/res/xml/network_security_config.xml` (Khusus Development — Emulator Host `10.0.2.2` Only)
```xml
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <base-config cleartextTrafficPermitted="false" />
    <domain-config cleartextTrafficPermitted="true">
        <domain includeSubdomains="false">10.0.2.2</domain>
    </domain-config>
</network-security-config>
```

---

## 10. Tahapan Implementasi Final Berdasarkan Prioritas & Ketergantungan

Implementasi dieksekusi secara bertahap dari lapisan fondasi ke lapisan UI (*bottom-up*), dengan gerbang verifikasi kompilasi di setiap tahap:

### Tahap 1 — Setup BuildConfig, Kandidat Dependency, Network Security, & Verifikasi Build
- **Prasyarat**: Blueprint disetujui.
- **Pekerjaan**:
  1. Mengaktifkan `buildConfig = true` serta mendefinisikan `BuildConfig.BASE_URL` untuk `debug` (`"http://10.0.2.2:3000/api/v1/"`) dan `release` (HTTPS).
  2. Mengaktifkan Core Library Desugaring (`isCoreLibraryDesugaringEnabled = true`) dan mendaftarkan kandidat dependency di `libs.versions.toml` & `build.gradle.kts`.
  3. Menambahkan `network_security_config.xml` pada `src/main/res/xml/` (HTTPS-only) dan `src/debug/res/xml/` (cleartext terbatas `10.0.2.2`), serta memperbarui `AndroidManifest.xml` (`INTERNET` & `TernakKUApplication` stub).
  4. **Gate Verifikasi 1**: Jalankan *Gradle Sync* dan `./gradlew :app:assembleDebug` hingga benar-benar sukses sebelum menulis logika fitur.

### Tahap 2 — Domain Layer, DateUtils (`minSdk 24`), & Client-Side Validators
- **Prasyarat**: Tahap 1 lulus build.
- **Pekerjaan**:
  1. Membuat `ApiResult<T>`, `StatusHewan`, `UserSession`, dan domain model `Hewan`.
  2. Mengimplementasikan `DateUtils` berbasis `java.time.LocalDate` (terdesugar untuk `minSdk 24`) dengan format ketat `YYYY-MM-DD`.
  3. Mengimplementasikan `AuthValidator` dan `HewanValidator` (termasuk unit test lokal sederhana untuk aturan validasi & format tanggal).

### Tahap 3 — SessionManager (DataStore) & Remote Network Layer
- **Prasyarat**: Tahap 2 selesai.
- **Pekerjaan**:
  1. Mengimplementasikan `SessionManager` dengan `AtomicReference<String?>`, `CompletableDeferred` initialization barrier, `Mutex`, dan `StateFlow<SessionUiState>` (`Checking`, `Authenticated`, `Unauthenticated`).
  2. Membuat seluruh Request DTO & Response DTO (`@Serializable`, mengabaikan `errors[].value`) beserta mapper `toDomain()`.
  3. Mengimplementasikan `AuthInterceptor` (tanpa `runBlocking`), `ApiErrorParser`, `AuthApiService`, `HewanApiService`, dan `NetworkClientFactory` berbasis `BuildConfig.BASE_URL`.

### Tahap 4 — Repository Layer & Manual DI (`AppContainer`)
- **Prasyarat**: Tahap 3 selesai.
- **Pekerjaan**:
  1. Mengimplementasikan `AuthRepository` (`register`, `login`, `logout`, `checkHealth`).
  2. Mengimplementasikan `HewanRepository` dengan `sessionManager.awaitInitialization()` sebelum setiap panggilan terproteksi serta auto `clearSession()` pada HTTP `401`/`403`.
  3. Merakit `AppContainer`, `TernakKUApplication`, dan `AppViewModelProvider`.

### Tahap 5 — Fitur Authentication & Root Navigation Session Gate
- **Prasyarat**: Tahap 4 selesai.
- **Pekerjaan**:
  1. Membuat `TernakKURoutes`, `SessionViewModel`, dan `TernakKUNavHost` yang menahan akses layar terproteksi saat `SessionUiState.Checking` dan mengarahkan otomatis antara `LoginRoute` vs `HewanListRoute`.
  2. Mengimplementasikan `LoginViewModel`, `LoginScreen`, `RegisterViewModel`, dan `RegisterScreen`, lalu menghubungkannya ke `MainActivity`.
  3. **Gate Verifikasi 2 (di Android Emulator)**: Uji koneksi ke `http://10.0.2.2:3000/api/v1/`, alur Register, Login, penyimpanan sesi DataStore, dan persistensi login saat aplikasi di-*restart*.

### Tahap 6 — Katalog Hewan (Read List, Reactive Search/Filter, & Logout)
- **Prasyarat**: Tahap 5 terverifikasi di Emulator.
- **Pekerjaan**:
  1. Membuat komponen UI reusable (`LoadingStateView`, `ErrorStateView`, `EmptyStateView`, `StatusBadge`).
  2. Mengimplementasikan `HewanListViewModel` (`GET /api/v1/hewan` + `StateFlow` `combine` untuk pencarian `nama`/`jenis` & filter `StatusHewan`) dan `HewanListScreen` (termasuk aksi Logout).
  3. **Gate Verifikasi 3 (di Android Emulator)**: Pastikan record uji yang ada di backend (`id = 1`) tampil akurat tanpa dimodifikasi/dihapus, pencarian & filter status berfungsi reaktif, dan Logout membersihkan sesi.

### Tahap 7 — Detail, Create, Update, & Delete Hewan
- **Prasyarat**: Tahap 6 selesai.
- **Pekerjaan**:
  1. Mengimplementasikan `HewanFormViewModel` & `HewanFormScreen` (dengan Material 3 `DatePickerDialog` → `DateUtils` `YYYY-MM-DD` dan pemilih `StatusHewan`) untuk mode **Tambah** (`POST`) dan **Edit** (`PUT`).
  2. Mengimplementasikan `HewanDetailViewModel`, `HewanDetailScreen`, dan `ConfirmDeleteDialog` untuk **Detail** (`GET /{id}`) dan **Hapus** (`DELETE /{id}`).
  3. Menghubungkan sinkronisasi refresh daftar/detail berbasis `SavedStateHandle`.

### Tahap 8 — Verifikasi End-to-End di Android Emulator (Dengan Protokol Aman Database)
- **Prasyarat**: Tahap 7 selesai & backend Express aktif di port `3000`.
- **Pekerjaan**:
  1. Menguji alur lengkap: `Register` → `Login` → `Read List` → `Search & Filter` → `Create` (membuat record uji baru khusus) → `Read Detail` → `Update` (pada record uji baru tersebut).
  2. **Khusus Pengujian `DELETE`**:
     - **Tidak pernah menyentuh atau menghapus record `id = 1`**.
     - Meminta persetujuan terlebih dahulu sebelum menjalankan penghapusan pada record uji sementara yang baru dibuat pada langkah sebelumnya.
  3. Menguji penanganan error (`400` validasi, `401` login gagal, `403` simulasi token invalid → auto-redirect Login, dan penanganan saat server dimatikan sementara).
