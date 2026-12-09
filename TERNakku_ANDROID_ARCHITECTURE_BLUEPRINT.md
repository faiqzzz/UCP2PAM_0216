# TERNAKKU ANDROID — AS-BUILT ARCHITECTURE DOCUMENTATION

- **Status Dokumen:** **As-Built Architecture Documentation (Final)**
- **Project Android:** `C:\Users\Pro Laptop\AndroidStudioProjects\TernakKU` (`applicationId`: `com.example.ternakku`)
- **Repository:** `https://github.com/faiqzzz/UCP2PAM_0216` (`main` = Android, `backend` = Node.js/Express API)
- **Target SDK & Build:** `Gradle 9.6.0`, `AGP 9.4.1`, `Kotlin 2.2.10`, `Compose BOM 2026.02.01`, `minSdk 24`, `targetSdk 37`, `compileSdk 37`, Java `11` + Core Library Desugaring `2.1.5`

Dokumen ini merupakan dokumentasi arsitektur **as-built** yang mencerminkan implementasi aktual aplikasi Android **TernakKU** pada branch `main` (konsisten dengan `README.md` dan seluruh source code final).

---

## Daftar Isi

1. [Ringkasan Arsitektur & Pola Desain](#1-ringkasan-arsitektur--pola-desain)
2. [Konfigurasi Jaringan, Build Variants, & Keamanan](#2-konfigurasi-jaringan-build-variants--keamanan)
3. [Struktur Package dan File Aktual](#3-struktur-package-dan-file-aktual)
4. [Tanggung Jawab Setiap Layer dan Class](#4-tanggung-jawab-setiap-layer-dan-class)
5. [Manual Dependency Injection (`AppContainer` & `AppViewModelProvider`)](#5-manual-dependency-injection-appcontainer--appviewmodelprovider)
6. [SessionManager, DataStore, & AuthInterceptor](#6-sessionmanager-datastore--authinterceptor)
7. [Retrofit, DTO, Mapper, & Repository Pattern](#7-retrofit-dto-mapper--repository-pattern)
8. [ViewModel, Immutable StateFlow UI State, & Concurrency](#8-viewmodel-immutable-stateflow-ui-state--concurrency)
9. [Navigation Compose, Session Gate, & Back Stack](#9-navigation-compose-session-gate--back-stack)
10. [Validasi Input, Tanggal Lahir, & Protokol DELETE](#10-validasi-input-tanggal-lahir--protokol-delete)
11. [Dependency Final (`gradle/libs.versions.toml`)](#11-dependency-final-gradlelibsversionstoml)
12. [Ringkasan Hasil Pengujian Terakhir](#12-ringkasan-hasil-pengujian-terakhir)

---

## 1. Ringkasan Arsitektur & Pola Desain

Aplikasi Android TernakKU dibangun sebagai modul tunggal (`:app`) dengan:
- **UI**: Jetpack Compose + Material 3 dengan tema *Modern Agricultural SaaS* (Forest Green primary, Sage Green secondary/tersedia, Warm Cream background, Warm Brown accent/terjual, Semantic Red destructive), *skeleton loading* berbasis `drawBehind`, dan latar foto full-bleed pada Login/Register.
- **Presentation**: **MVVM** dengan 4 `ViewModel` berbasis single immutable `data class` `StateFlow` (`collectAsStateWithLifecycle()`).
- **Domain**: Model murni bebas dependensi Retrofit/Compose (`Account`, `Hewan`, `StatusHewan`), `ApiResult<T>`, interface repository (`AuthRepository`, `HewanRepository`), `DateUtils`, serta validator sisi klien (`AuthValidator`, `HewanValidator`).
- **Data**: Implementasi repository (`AuthRepositoryImpl`, `HewanRepositoryImpl`), mapper eksplisit (`DataMappers`), Retrofit + OkHttp + Kotlinx Serialization, `ApiErrorParser`, `AuthInterceptor`, dan `SessionManager` (DataStore Preferences).
- **Dependency Injection**: Manual DI melalui `TernakKUApplication` → `AppContainer` (`DefaultAppContainer`) → `AppViewModelProvider`.

```text
Compose UI (Screens & Components)
   │  collectAsStateWithLifecycle() & UI callbacks
   ▼
ViewModel (AuthViewModel, HewanListViewModel, HewanDetailViewModel, HewanFormViewModel)
   │  validasi domain & pemanggilan kontrak repository
   ▼
Domain Repository Interfaces (AuthRepository, HewanRepository)
   │  diimplementasikan oleh
   ▼
Data Repository Implementations (AuthRepositoryImpl, HewanRepositoryImpl)
   │  DataMappers, ApiErrorParser, SessionManager
   ▼
Remote API (Retrofit + OkHttp + AuthInterceptor) & Local Storage (DataStore Preferences)
```

---

## 2. Konfigurasi Jaringan, Build Variants, & Keamanan

### 2.1 `BuildConfig.BASE_URL` (`app/build.gradle.kts`)

| Build Type | `BuildConfig.BASE_URL` | Keterangan |
|---|---|---|
| `debug` | `http://127.0.0.1:3000/api/v1/` | Digunakan bersama `adb reverse tcp:3000 tcp:3000` agar emulator atau perangkat USB mengakses backend lokal di host. Alternatif emulator standar tanpa `adb reverse`: ubah sementara ke `http://10.0.2.2:3000/api/v1/`. |
| `release` | `https://UNCONFIGURED_PRODUCTION_BASE_URL/api/v1/` | *Placeholder* HTTPS yang wajib diganti domain produksi HTTPS sebelum rilis. |

### 2.2 Kebijakan Cleartext HTTP & AndroidManifest

- **Main / Release (`app/src/main/AndroidManifest.xml`)**:
  - Mendaftarkan `android:name=".TernakKUApplication"`, `android.permission.INTERNET`, `android:windowSoftInputMode="adjustResize"`, dan **`android:usesCleartextTraffic="false"`**.
  - **Tidak** menyertakan `android:networkSecurityConfig` dan tidak memiliki `src/main/res/xml/network_security_config.xml`, sehingga build `release` menolak lalu lintas HTTP cleartext secara ketat pada seluruh API (`minSdk 24`–`37`).
- **Debug (`app/src/debug/AndroidManifest.xml` & `app/src/debug/res/xml/network_security_config.xml`)**:
  - Menambahkan `android:networkSecurityConfig="@xml/network_security_config"` pada `<application>` khusus build `debug`.
  - `src/debug/res/xml/network_security_config.xml` menetapkan `<base-config cleartextTrafficPermitted="true" />` sehingga HTTP cleartext hanya diizinkan pada build `debug`.
- **Logging**: `NetworkClientFactory` hanya mengaktifkan `HttpLoggingInterceptor` pada `BuildConfig.DEBUG` dengan level `Level.HEADERS` dan `redactHeader("Authorization")`. Token JWT maupun password tidak pernah dicetak ke log.

---

## 3. Struktur Package dan File Aktual

```text
app/src/
├── debug/
│   ├── AndroidManifest.xml
│   └── res/xml/network_security_config.xml
├── main/
│   ├── AndroidManifest.xml
│   ├── java/com/example/ternakku/
│   │   ├── TernakKUApplication.kt
│   │   ├── MainActivity.kt
│   │   ├── di/
│   │   │   ├── AppContainer.kt
│   │   │   └── AppViewModelProvider.kt
│   │   ├── data/
│   │   │   ├── local/
│   │   │   │   └── SessionManager.kt
│   │   │   ├── mapper/
│   │   │   │   └── DataMappers.kt
│   │   │   ├── remote/
│   │   │   │   ├── ApiErrorParser.kt
│   │   │   │   ├── AuthInterceptor.kt
│   │   │   │   ├── NetworkClientFactory.kt
│   │   │   │   ├── api/
│   │   │   │   │   ├── AuthApiService.kt
│   │   │   │   │   └── HewanApiService.kt
│   │   │   │   └── dto/
│   │   │   │       ├── request/
│   │   │   │       │   ├── HewanRequestDto.kt
│   │   │   │       │   ├── LoginRequestDto.kt
│   │   │   │       │   └── RegisterRequestDto.kt
│   │   │   │       └── response/
│   │   │   │           ├── AccountDto.kt
│   │   │   │           ├── ApiErrorResponseDto.kt
│   │   │   │           ├── ApiResponseDto.kt
│   │   │   │           ├── AuthResponseDto.kt
│   │   │   │           └── HewanDto.kt
│   │   │   └── repository/
│   │   │       ├── AuthRepositoryImpl.kt
│   │   │       └── HewanRepositoryImpl.kt
│   │   ├── domain/
│   │   │   ├── common/
│   │   │   │   └── ApiResult.kt
│   │   │   ├── model/
│   │   │   │   ├── Account.kt
│   │   │   │   ├── Hewan.kt
│   │   │   │   └── StatusHewan.kt
│   │   │   ├── repository/
│   │   │   │   ├── AuthRepository.kt
│   │   │   │   └── HewanRepository.kt
│   │   │   ├── util/
│   │   │   │   └── DateUtils.kt
│   │   │   └── validation/
│   │   │       ├── AuthValidator.kt
│   │   │       └── HewanValidator.kt
│   │   └── ui/
│   │       ├── components/
│   │       │   └── SkeletonComponents.kt
│   │       ├── navigation/
│   │       │   ├── TernakKURoutes.kt
│   │       │   └── TernakKUNavHost.kt
│   │       ├── screen/
│   │       │   ├── auth/
│   │       │   │   ├── AuthViewModel.kt
│   │       │   │   ├── LoginScreen.kt
│   │       │   │   ├── RegisterScreen.kt
│   │       │   │   └── components/AuthComponents.kt
│   │       │   └── hewan/
│   │       │       ├── components/
│   │       │       │   ├── HewanComponents.kt
│   │       │       │   └── HewanFormatters.kt
│   │       │       ├── detail/
│   │       │       │   ├── HewanDetailScreen.kt
│   │       │       │   └── HewanDetailViewModel.kt
│   │       │       ├── form/
│   │       │       │   ├── CreateHewanScreen.kt
│   │       │       │   ├── EditHewanScreen.kt
│   │       │       │   ├── HewanFormContent.kt
│   │       │       │   └── HewanFormViewModel.kt
│   │       │       └── list/
│   │       │           ├── HewanListScreen.kt
│   │       │           └── HewanListViewModel.kt
│   │       └── theme/
│   │           ├── Color.kt
│   │           ├── Theme.kt
│   │           └── Type.kt
│   └── res/
│       ├── drawable/                        # Vector drawables (logo & ikon UI)
│       └── drawable-nodpi/
│           ├── ternakku_login_background.jpg
│           └── ternakku_register_background.jpg
├── test/java/com/example/ternakku/          # 115 local JVM unit tests
└── androidTest/java/com/example/ternakku/   # 28 instrumented UI & navigation tests
```

---

## 4. Tanggung Jawab Setiap Layer dan Class

| Layer | Komponen Aktual | Tanggung Jawab |
|---|---|---|
| **App & DI** | `TernakKUApplication`, `MainActivity`, `AppContainer`, `DefaultAppContainer`, `AppViewModelProvider` | Memegang singleton `AppContainer` di level proses aplikasi, menyuntikkan repository ke seluruh `ViewModel`, dan menghosting `TernakKUNavHost`. |
| **Data — Local** | `SessionManager` | Persistensi JWT & profil `Account` di DataStore Preferences dengan cache in-memory `AtomicReference`, `Mutex`, dan `CompletableDeferred` barrier tanpa `runBlocking`. |
| **Data — Remote** | `NetworkClientFactory`, `AuthInterceptor`, `ApiErrorParser`, `AuthApiService`, `HewanApiService`, `dto/*` | Konfigurasi `Json`/`OkHttpClient`/`Retrofit`, penyisipan JWT berbasis origin & allowlist, pemetaan kontrak JSON backend, dan sanitasi pesan error tanpa mengekspos `errors[].value`. |
| **Data — Mapper & Repo** | `DataMappers`, `AuthRepositoryImpl`, `HewanRepositoryImpl` | Konversi eksplisit DTO ↔ Domain, eksekusi network di `Dispatchers.IO`, menunggu inisialisasi sesi sebelum protected call, dan pembersihan sesi saat `isSessionExpired`. |
| **Domain** | `Account`, `Hewan`, `StatusHewan`, `ApiResult`, `AuthRepository`, `HewanRepository`, `DateUtils`, `AuthValidator`, `HewanValidator` | Model domain murni, abstraksi kontrak repository, utilitas tanggal ISO `yyyy-MM-dd`, dan aturan validasi sisi klien. |
| **UI — Navigation** | `TernakKURoutes`, `TernakKUNavHost` | Definisi route string + builder ID tervalidasi, session gate (`SessionCheckingScreen`), shared `AuthViewModel`, `SavedStateHandle` sync, dan proteksi back stack. |
| **UI — Screens & Components** | `AuthViewModel`, `LoginScreen`, `RegisterScreen`, `AuthComponents`, `Hewan*ViewModel`, `Hewan*Screen`, `HewanComponents`, `HewanFormatters`, `SkeletonComponents`, `ui/theme/*` | Render Compose berbasis `StateFlow`, state loading/skeleton/error/empty/refresh, dialog konfirmasi hapus destruktif, dan tema Material 3. |

---

## 5. Manual Dependency Injection (`AppContainer` & `AppViewModelProvider`)

- **`TernakKUApplication`**: Subclass `Application` yang menginisialisasi `lateinit var container: AppContainer` (`private set`) satu kali pada `onCreate()` menggunakan `DefaultAppContainer(context = this)`. Tidak dibuat ulang saat rotasi layar atau recreation `MainActivity`.
- **`DefaultAppContainer`**: Mengekspos seluruh dependensi singleton melalui `by lazy` (`json`, `sessionManager`, `authInterceptor`, `apiErrorParser`, `okHttpClient`, `retrofit`, `authApiService`, `hewanApiService`, `authRepository`, `hewanRepository`), sehingga `Application.onCreate()` ringan dan bebas operasi blocking.
- **`AppViewModelProvider.createFactory(container)`**: Factory terpusat `viewModelFactory` yang membuat `AuthViewModel`, `HewanListViewModel`, `HewanDetailViewModel`, dan `HewanFormViewModel` dari interface repository pada `AppContainer`.

---

## 6. SessionManager, DataStore, & AuthInterceptor

### 6.1 `SessionManager`
- Menggunakan Preferences DataStore (`ternakku_session_preferences`) untuk menyimpan `auth_jwt_token`, `auth_user_id`, `auth_username`, dan `auth_user_email` (tidak pernah menyimpan password).
- **`initialLoadBarrier` (`CompletableDeferred<Unit>`)**: Pembacaan awal DataStore dijalankan di `appScope.launch` dalam blok `try/finally` (`withContext(NonCancellable)` + `writeMutex.withLock`) dan jaring pengaman `initJob.invokeOnCompletion`, menjamin barrier selalu selesai meski terjadi exception atau cancellation (`CancellationException` selalu dipropagasikan).
- **Konsistensi cache (`AtomicReference` + `Mutex` + `mutationVersion`)**: `saveToken()`, `saveSession()`, dan `clearToken()` memperbarui `cachedTokenRef` dan `mutationVersion` **hanya setelah** `dataStore.edit` berhasil.
- **Non-blocking**: `getCachedToken()` dibaca O(1) oleh `AuthInterceptor` tanpa `runBlocking`; `awaitInitialization()` / `getToken()` dipanggil dalam konteks `suspend` oleh repository.

### 6.2 `AuthInterceptor`
- **Validasi origin**: Memeriksa `scheme`, `host`, dan `port` request terhadap `BuildConfig.BASE_URL` agar JWT tidak pernah bocor ke origin eksternal.
- **Exact public paths (`EXACT_PUBLIC_PATHS`)**: `/health`, `/api/v1/auth/login`, `/api/v1/auth/register` dicocokkan secara eksak (termasuk pencegahan path traversal `.`/`..`/`//`) dan tidak pernah diberi header `Authorization`.
- **Protected endpoint allowlist**: Hanya menyisipkan `Authorization: Bearer <token>` bila segmen path berawal persis `["api", "v1", "hewan"]` (`/api/v1/hewan` dan turunannya).
- Tidak pernah menghapus sesi secara sepihak di interceptor dan tidak pernah mencatat token ke log.

---

## 7. Retrofit, DTO, Mapper, & Repository Pattern

### 7.1 API Services & Kontrak Endpoint
- **`AuthApiService`**:
  - `POST auth/register` (`RegisterRequestDto` → `Response<ApiResponseDto<AccountDto>>`)
  - `POST auth/login` (`LoginRequestDto` → `Response<AuthResponseDto>`)
- **`HewanApiService`**:
  - `GET hewan` → `Response<ApiResponseDto<List<HewanDto>>>`
  - `GET hewan/{id}` → `Response<ApiResponseDto<HewanDto>>`
  - `POST hewan` (`HewanRequestDto`) → `Response<ApiResponseDto<HewanDto>>`
  - `PUT hewan/{id}` (`HewanRequestDto`) → `Response<ApiResponseDto<HewanDto>>`
  - `DELETE hewan/{id}` → `Response<ApiResponseDto<Unit>>` (field `data` nullable karena backend tidak mengirim `data` pada DELETE)

### 7.2 DTO, `DataMappers`, & `ApiErrorParser`
- `NetworkClientFactory.defaultJson` mengaktifkan `ignoreUnknownKeys = true`. `HewanRequestDto.tanggalLahir` tidak memakai default value sehingga `null` tetap terserialisasi eksplisit sebagai `"tanggal_lahir": null`.
- `ApiErrorResponseDto` **tidak** memetakan `errors[].value` untuk mencegah kebocoran input sensitif.
- `ApiErrorParser` memprioritaskan parsing: root `message` → `errors[].msg` → fallback aman, dengan sanitasi pesan internal database/SQL/stack trace serta pembedaan antara `401` login (kredensial salah, `isSessionExpired = false`) dan `401`/`403` token kedaluwarsa (`isSessionExpired = true`).
- `DataMappers` memetakan `AccountDto → Account`, `HewanDto → Hewan`, dan `ValidatedHewanData → HewanRequestDto` secara eksplisit.

### 7.3 Repositories (`AuthRepositoryImpl` & `HewanRepositoryImpl`)
- `AuthRepositoryImpl`: Registrasi tidak mengubah sesi lokal; login berhasil memanggil `sessionManager.saveSession(token, account)` secara atomik; login gagal tidak pernah menghapus sesi valid; `logout()` memanggil `sessionManager.clearToken()`.
- `HewanRepositoryImpl`: Seluruh operasi protected memanggil `sessionManager.awaitInitialization()` sebelum HTTP request. Jika `ApiErrorParser` menandai `isSessionExpired == true`, repository membersihkan sesi lokal secara aman dan mengembalikan `ApiResult.Error(..., isUnauthorized = true)`.

---

## 8. ViewModel, Immutable StateFlow UI State, & Concurrency

Keempat ViewModel hanya bergantung pada interface repository domain, mengekspos immutable `data class` via `StateFlow`, menerima `CoroutineDispatcher` untuk unit test deterministik, dan selalu mempropagasikan `CancellationException`:

| ViewModel | UI State | Proteksi Konkurensi & Fitur Utama |
|---|---|---|
| `AuthViewModel` | `AuthUiState` (`sessionStatus: SessionStatus`, `currentAccount`, `isLoading`, field errors, `errorMessage`, `successMessage`, `isRegisterSuccess`) | Observasi reaktif `hasActiveSession()` + `combine(tokenFlow, currentAccountFlow)`; anti duplicate submission (`activeSubmitJob` + `submitGeneration`); token tidak pernah masuk UI state. |
| `HewanListViewModel` | `HewanListUiState` (`isLoading`, `isRefreshing`, `hasLoaded`, `allItems`, `filteredItems`, `searchQuery`, `selectedStatus`, `errorMessage`, `isUnauthorized`) | Request generation ID (`loadGeneration`) mencegah response lama menimpa state baru; pemisahan `allItems` vs `filteredItems` untuk pencarian nama/jenis & filter status; refresh gagal mempertahankan data lama. |
| `HewanDetailViewModel` | `HewanDetailUiState` (`hewanId`, `isLoading`, `isRefreshing`, `isDeleting`, `isDeleted`, `hewan`, `errorMessage`, `isNotFound`, `isUnauthorized`, `successMessage`) | Terpisah `loadGeneration` & `deleteGeneration`; memblokir `deleteHewan()` jika `isLoading`, `isNotFound`, `hewan == null`, atau ID tidak cocok; hasil load tertunda tidak dapat menghidupkan kembali data setelah delete sukses. |
| `HewanFormViewModel` | `HewanFormUiState` (`mode`, `editingId`, `isLoadingInitialData`, `isInitialDataLoaded`, field inputs & errors, `isSubmitting`, `isSubmitSuccess`, `submittedHewan`, `successMessage`, `errorMessage`, `isUnauthorized`) | `formSessionGeneration` & `submitGeneration`; snapshot mode/ID saat submit; mode `EDIT` memblokir submit jika `isInitialDataLoaded == false`; validasi melalui `HewanValidator`; mempertahankan input pengguna saat submit gagal. |

---

## 9. Navigation Compose, Session Gate, & Back Stack

- **`TernakKURoutes`**: Mendefinisikan konstanta route `login`, `register`, `hewan_list`, `hewan_create`, `hewan_detail/{hewanId}`, `hewan_edit/{hewanId}` (`NavType.IntType`, default `-1`), helper `hewanDetail(id)` & `hewanEdit(id)` dengan `require(hewanId > 0)`, serta key `SavedStateHandle` (`prefilled_email`, `hewan_list_needs_refresh`). Password dan token tidak pernah masuk ke argumen navigasi.
- **Shared `AuthViewModel` & Session Gate (`TernakKUNavHost`)**:
  - Satu instance `AuthViewModel` dibuat pada level `TernakKUNavHost` dan dibagikan ke `LoginScreen`, `RegisterScreen`, session observer, serta `onLogoutClick`.
  - Selama `SessionStatus.CHECKING`, `SessionCheckingScreen` ditampilkan sehingga `LoginScreen` tidak pernah berkedip bagi pengguna yang sudah login.
  - Perubahan `SessionStatus` mengarahkan secara reaktif ke `HEWAN_LIST` (`AUTHENTICATED`) atau `LOGIN` (`UNAUTHENTICATED`) menggunakan `popUpTo(navController.graph.id) { inclusive = true }` dan `launchSingleTop = true`.
  - `handleUnauthorized` bersifat idempoten untuk mencegah *double navigation*.
- **Back Stack & Sinkronisasi Data**:
  - `Login → Register → Login`: menyimpan `prefilledEmail` ke `previousBackStackEntry.savedStateHandle` lalu `popBackStack()` sehingga tombol Back dari Login tidak kembali ke Register. `LoginScreen` menggunakan `LaunchedEffect(initialEmail)` agar email tetap terisi meski `Login` direstorasi dari `SaveableStateHolder`.
  - `HewanList ↔ Detail / Create / Edit`: `onCreateSuccess`, `onEditSuccess`, dan `onDeleteSuccess` menyetel `KEY_HEWAN_LIST_NEEDS_REFRESH = true` pada back stack entry `HEWAN_LIST`. Saat `HEWAN_LIST` aktif kembali, flag segera direset ke `false` dan `hewanListViewModel.refresh()` dipanggil tepat satu kali. Navigasi biasa tanpa mutasi tidak memicu refresh.
  - Pasca-logout, back stack dibersihkan sehingga tombol Back tidak dapat membuka kembali halaman Hewan.

---

## 10. Validasi Input, Tanggal Lahir, & Protokol DELETE

- **`AuthValidator`**: Memvalidasi username (`>= 3` karakter tanpa spasi), format email, dan panjang password (`>= 8` karakter untuk register; wajib diisi untuk login).
- **`HewanValidator`**:
  - Memvalidasi `nama` (wajib), `jenis` (wajib), `harga` (bilangan bulat `Int > 0`), `status` (`tersedia`/`terjual`), dan `tanggalLahir` (opsional; kosong/whitespace menjadi `null`).
  - Menerima parameter deterministik `today: LocalDate = LocalDate.now()` dan **menolak tanggal lahir setelah hari ini** (`parsedDate.isAfter(today)` → `"Tanggal lahir tidak boleh melebihi hari ini"`).
- **`DateUtils` & `DatePicker`**:
  - Menggunakan `java.time.LocalDate` (terdesugar untuk `minSdk 24`) dengan `DateTimeFormatter.ofPattern("uuuu-MM-dd", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT)` serta konversi UTC millis bebas pergeseran zona waktu.
  - Pada `HewanFormContent` (Create & Edit), field tanggal lahir mendukung input teks `yyyy-MM-dd`, tombol hapus tanggal, serta Material 3 `DatePickerDialog` dengan `SelectableDates` yang membatasi pilihan hingga hari ini (`!selectedDate.isAfter(today)` dan `year <= today.year`).
- **Protokol `DELETE` Backend**:
  - Di UI, tombol **Hapus** memakai warna merah destruktif + ikon trash dan selalu membuka `DeleteHewanConfirmationDialog` yang menyebutkan nama hewan (`Batal` netral, `Ya, Hapus` merah dengan loading & anti double-submit).
  - Untuk pengujian ke database lokal backend, record acuan `id = 1` dilarang dihapus; pengujian DELETE hanya boleh pada data sementara dengan persetujuan eksplisit.

---

## 11. Dependency Final (`gradle/libs.versions.toml`)

| Plugin / Library | Artifact / ID | Versi Final |
|---|---|---|
| Android Application Plugin | `com.android.application` | `9.4.1` |
| Kotlin Compose & Serialization Plugins | `org.jetbrains.kotlin.plugin.compose`, `kotlin.serialization` | `2.2.10` |
| Compose BOM & Material 3 | `androidx.compose:compose-bom`, `material3` | `2026.02.01` |
| Activity Compose & Core KTX | `androidx.activity:activity-compose`, `androidx.core:core-ktx` | `1.13.0`, `1.19.1` |
| Lifecycle (`runtime-ktx`, `viewmodel-compose`, `runtime-compose`) | `androidx.lifecycle:*` | `2.11.1` |
| Navigation Compose | `androidx.navigation:navigation-compose` | `2.9.7` |
| Coroutines Android | `org.jetbrains.kotlinx:kotlinx-coroutines-android` | `1.10.2` |
| Kotlinx Serialization JSON | `org.jetbrains.kotlinx:kotlinx-serialization-json` | `1.9.0` |
| Retrofit & Kotlinx Converter | `com.squareup.retrofit2:retrofit`, `converter-kotlinx-serialization` | `2.11.0` |
| OkHttp & Logging Interceptor | `com.squareup.okhttp3:okhttp`, `logging-interceptor` | `4.12.0` |
| DataStore Preferences | `androidx.datastore:datastore-preferences` | `1.2.1` |
| Core Library Desugaring | `com.android.tools:desugar_jdk_libs` | `2.1.5` |
| Testing (`junit`, `androidx.test.ext:junit`, `espresso-core`, `ui-test-junit4`) | JUnit 4 / AndroidX Test / Compose UI Test | `4.13.2`, `1.3.0`, `3.7.0`, BOM |

---

## 12. Ringkasan Hasil Pengujian Terakhir

Hasil verifikasi terakhir pada lingkungan pengembangan Windows + emulator `Pixel_10(AVD) - 17` *(hasil aktual dapat bergantung pada environment)*:

| Suite Pengujian | Perintah Gradle | Hasil Terakhir |
|---|---|---|
| **Local Unit Tests** | `.\gradlew.bat :app:testDebugUnitTest` | **115 passed**, 0 failed, 0 skipped (Domain validators & `DateUtils`, `SessionManager`, `AuthInterceptor`, `ApiErrorParser`, DTOs, Repositories, 4 ViewModels, `HewanFormatters`) |
| **Instrumented Tests** | `.\gradlew.bat :app:connectedDebugAndroidTest` | **28 passed**, 0 failed, 0 skipped (`TernakKUApplicationTest` 1, `TernakKUNavHostTest` 10, `LoginScreenTest` 3, `RegisterScreenTest` 3, `HewanListScreenTest` 2, `HewanDetailScreenTest` 2, `HewanFormScreenTest` 3, `SkeletonLoadingUiTest` 3, `ExampleInstrumentedTest` 1) |
| **Debug & Release Build** | `.\gradlew.bat :app:assembleDebug :app:assembleRelease` | **BUILD SUCCESSFUL** (merged debug manifest memakai `networkSecurityConfig` debug; merged release manifest memakai `usesCleartextTraffic="false"` tanpa config debug) |
