# TernakKU — Android Livestock Catalog App

## 1. Project Overview

**TernakKU** adalah aplikasi Android Native berbasis Kotlin dan Jetpack Compose untuk mengelola katalog hewan ternak secara terstruktur. Aplikasi ini terintegrasi dengan REST API backend TernakKU (Node.js, Express, Sequelize, dan MySQL/MariaDB) untuk autentikasi akun berbasis JWT serta operasi CRUD katalog hewan (`/api/v1/hewan`).

Repository ini terdiri dari dua branch utama:
- `main` — Source code aplikasi Android Native (project ini).
- `backend` — Source code REST API backend TernakKU.

---

## 2. Features

- **Autentikasi Akun**
  - Registrasi akun baru (`username`, `email`, `password`) dengan penerusan *prefilled email* ke halaman Login.
  - Login (`email`, `password`) dengan toggle visibilitas password dan perlindungan *double submission*.
  - Logout lokal untuk mengakhiri sesi aktif dan membersihkan back stack halaman terproteksi.
- **JWT Authentication & Session Persistence**
  - Penyimpanan sesi JWT dan metadata akun secara lokal menggunakan Preferences DataStore.
  - Pemeriksaan sesi awal (*session gate*) saat aplikasi dibuka kembali.
  - Penanganan sesi kedaluwarsa (`401`/`403` token expired) dengan pembersihan token otomatis dan pengalihan aman ke Login.
- **Manajemen Katalog Hewan (`/api/v1/hewan`)**
  - Daftar katalog hewan dengan ringkasan metrik jumlah (**Total Hewan**, **Tersedia**, **Terjual**).
  - Pencarian *real-time* berdasarkan nama maupun jenis hewan.
  - Filter status ketersediaan (`Semua`, `Tersedia`, `Terjual`).
  - Detail informasi hewan (`nama`, `jenis`, `harga`, `tanggal_lahir`, `id`, `status`).
  - Tambah data hewan baru dan Edit data hewan dengan proteksi pemuatan data awal (*initial load guard*).
  - Hapus data hewan dilengkapi dialog konfirmasi destruktif yang menyebutkan nama hewan.
- **UI/UX & State Handling**
  - Skeleton loading pada pemuatan awal Daftar Hewan, Detail Hewan, dan form Edit Hewan.
  - *Pull-to-refresh* pada daftar hewan dengan mempertahankan data sebelumnya saat refresh gagal.
  - Penanganan state *loading*, *error* (dengan tombol coba lagi), dan *empty state* secara konsisten.
- **Validasi Input & Tanggal Lahir**
  - Validasi sisi klien pada `AuthValidator` dan `HewanValidator` (format `yyyy-MM-dd`, harga bilangan bulat `> 0`, status `tersedia`/`terjual`).
  - Validasi tanggal lahir menolak tanggal setelah hari ini (*future date*) serta pembatasan tanggal maksimum pada Material 3 `DatePicker` hingga hari ini.

---

## 📱 App Screenshots

Berikut tampilan antarmuka aplikasi Android **TernakKU**:

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/register.png" alt="Register — Buat Akun Baru" width="260" /><br />
      <sub><strong>Register</strong> — Halaman Buat Akun Baru (username, email, dan password minimal 8 karakter).</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/login.png" alt="Login — Masuk ke Akun" width="260" /><br />
      <sub><strong>Login</strong> — Halaman Masuk ke Akun dengan autentikasi JWT dan toggle visibilitas password.</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/home.png" alt="Home — Daftar Hewan" width="260" /><br />
      <sub><strong>Home / Daftar Hewan</strong> — Pencarian real-time, filter status, ringkasan statistik, dan katalog ternak.</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/add-animal.png" alt="Tambah Hewan" width="260" /><br />
      <sub><strong>Tambah Hewan</strong> — Form input data ternak, pilihan tanggal lahir, dan pemilih status ketersediaan.</sub>
    </td>
  </tr>
</table>

---

## 3. Tech Stack

Versi dependency mengacu langsung pada `gradle/libs.versions.toml` dan `app/build.gradle.kts`:

| Kategori | Teknologi / Library | Versi |
|---|---|---|
| Bahasa | Kotlin | `2.2.10` |
| Build Tool | Android Gradle Plugin (AGP) / Gradle | `9.4.1` / `9.6.0` |
| UI Framework | Jetpack Compose BOM & Material 3 | `2026.02.01` |
| Activity & Core | `androidx.activity:activity-compose`, `androidx.core:core-ktx` | `1.13.0`, `1.19.1` |
| Lifecycle | `lifecycle-runtime-ktx`, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose` | `2.11.1` |
| Navigation | `androidx.navigation:navigation-compose` | `2.9.7` |
| Networking | Retrofit, `converter-kotlinx-serialization`, OkHttp, Logging Interceptor | `2.11.0`, `4.12.0` |
| Serialization | `kotlinx-serialization-json` | `1.9.0` |
| Asynchronous | `kotlinx-coroutines-android` | `1.10.2` |
| Persistence | `androidx.datastore:datastore-preferences` | `1.2.1` |
| Date Compatibility | Core Library Desugaring (`desugar_jdk_libs`) | `2.1.5` |
| Testing | JUnit 4, AndroidX JUnit, Espresso, Compose UI Test JUnit4 | `4.13.2`, `1.3.0`, `3.7.0` |

---

## 4. Architecture

TernakKU menerapkan **MVVM (Model–View–ViewModel)**, **Repository Pattern**, **Manual Dependency Injection**, dan **Navigation Compose** tanpa framework DI eksternal:

```text
Compose UI (Screens)
   │  mengamati StateFlow & mengirim aksi pengguna
   ▼
ViewModel (AuthViewModel, HewanListViewModel, HewanDetailViewModel, HewanFormViewModel)
   │  menjalankan validasi domain & memanggil kontrak repository
   ▼
Domain Repository Interfaces (AuthRepository, HewanRepository)
   │  diimplementasikan oleh
   ▼
Data Repository Implementations (AuthRepositoryImpl, HewanRepositoryImpl)
   │  memetakan DTO <-> Domain, menangani error via ApiErrorParser, menyinkronkan SessionManager
   ▼
Remote API Services (Retrofit + OkHttp + AuthInterceptor) & Local Storage (DataStore Preferences)
```

- **Manual Dependency Injection**: `TernakKUApplication` memegang satu instance `AppContainer` (`DefaultAppContainer`) selama lifecycle proses aplikasi, dan `AppViewModelProvider.createFactory(container)` menyediakan seluruh `ViewModel`.
- **Navigation Compose**: `TernakKUNavHost` mengelola *session gate*, satu instance `AuthViewModel` bersama untuk alur autentikasi/logout, navigasi antar-layar Hewan, serta sinyal refresh berbasis `SavedStateHandle` setelah mutasi Create, Edit, atau Delete.

---

## 5. Project Structure

```text
app/src/
├── debug/
│   ├── AndroidManifest.xml                  # Menambahkan networkSecurityConfig khusus debug
│   └── res/xml/network_security_config.xml  # Mengizinkan cleartext HTTP hanya pada debug
├── main/
│   ├── AndroidManifest.xml                  # INTERNET, TernakKUApplication, usesCleartextTraffic="false"
│   ├── java/com/example/ternakku/
│   │   ├── TernakKUApplication.kt           # Application class pemegang singleton AppContainer
│   │   ├── MainActivity.kt                  # Entry point Compose & TernakKUNavHost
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
│   │   │   ├── common/ApiResult.kt
│   │   │   ├── model/
│   │   │   │   ├── Account.kt
│   │   │   │   ├── Hewan.kt
│   │   │   │   └── StatusHewan.kt
│   │   │   ├── repository/
│   │   │   │   ├── AuthRepository.kt
│   │   │   │   └── HewanRepository.kt
│   │   │   ├── util/DateUtils.kt
│   │   │   └── validation/
│   │   │       ├── AuthValidator.kt
│   │   │       └── HewanValidator.kt
│   │   └── ui/
│   │       ├── components/SkeletonComponents.kt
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
│       ├── drawable/                        # Vector drawable icons & logo TernakKU
│       └── drawable-nodpi/
│           ├── ternakku_login_background.jpg
│           └── ternakku_register_background.jpg
├── test/                                    # Local JVM unit tests (115 test cases)
└── androidTest/                             # Instrumented Compose UI & Navigation tests (28 test cases)
```

---

## 6. Requirements

- **Android Studio**: Versi terbaru yang mendukung AGP `9.4.1` dan Gradle `9.6.0`.
- **JDK**: JDK 17 atau lebih baru untuk menjalankan Gradle (kompatibilitas bytecode Java disetel ke Java `11`).
- **Android SDK**:
  - `compileSdk`: `37`
  - `targetSdk`: `37`
  - `minSdk`: `24`
- **Backend Environment**:
  - Node.js (LTS) dan npm.
  - MySQL / MariaDB aktif untuk database backend TernakKU.

---

## 7. Backend Setup

Backend tersedia pada repository yang sama di branch `backend`:

- Repository: `https://github.com/faiqzzz/UCP2PAM_0216`
- Branch backend: `backend`

Langkah menjalankan backend di Windows (PowerShell):

```powershell
git clone -b backend https://github.com/faiqzzz/UCP2PAM_0216.git ternak-be
cd ternak-be
npm install
```

1. Salin file `.env.example` menjadi `.env`, lalu isi konfigurasi database lokal, port (`3000`), dan secret JWT Anda sendiri (**jangan** menggunakan atau mempublikasikan nilai rahasia ke repository).
2. Pastikan service MySQL/MariaDB sudah berjalan dan database target telah dibuat.
3. Jalankan server backend sesuai skrip pada `package.json` (misalnya `npm run dev` atau `npm start`).
4. Verifikasi kesehatan server melalui endpoint:
   ```text
   GET http://localhost:3000/health
   ```
   Pastikan respons menandakan server aktif dan koneksi database berhasil sebelum menjalankan aplikasi Android.

---

## 8. Android Setup

1. Clone repository pada branch `main`:
   ```powershell
   git clone -b main https://github.com/faiqzzz/UCP2PAM_0216.git TernakKU
   ```
2. Buka folder project `TernakKU` di Android Studio dan lakukan **Gradle Sync**.
3. Pastikan backend TernakKU sudah berjalan di komputer host pada port `3000`.
4. Jalankan Android Emulator (atau hubungkan perangkat fisik dengan USB Debugging aktif), lalu terapkan port forwarding agar `127.0.0.1:3000` pada emulator mengarah ke port `3000` di host:
   ```powershell
   adb reverse tcp:3000 tcp:3000
   ```
5. Jalankan konfigurasi run `:app` (`debug`) dari Android Studio.

---

## 9. API Configuration

Konfigurasi `BuildConfig.BASE_URL` diatur pada `app/build.gradle.kts`:

- **Debug (konfigurasi aktual):**
  ```text
  http://127.0.0.1:3000/api/v1/
  ```
  Membutuhkan `adb reverse tcp:3000 tcp:3000` saat dijalankan pada Android Emulator maupun perangkat fisik via USB.
- **Alternatif Android Emulator standar:**
  Jika ingin mengakses host tanpa `adb reverse`, nilai `BASE_URL` pada build type `debug` dapat diubah secara lokal menjadi:
  ```text
  http://10.0.2.2:3000/api/v1/
  ```
- **Release:**
  ```text
  https://UNCONFIGURED_PRODUCTION_BASE_URL/api/v1/
  ```
  Merupakan *placeholder* HTTPS yang **wajib diganti** dengan domain HTTPS produksi yang valid sebelum melakukan deployment rilis.

---

## 10. Authentication Flow

1. **Session Storage (`SessionManager`)**:
   - Menyimpan JWT dan profil dasar `Account` (`id`, `username`, `email`) di Preferences DataStore tanpa pernah menyimpan password.
   - Menggunakan cache in-memory `AtomicReference<String?>` untuk pembacaan non-blocking oleh OkHttp interceptor, dilindungi `Mutex` dan `CompletableDeferred` *initialization barrier* agar tidak terjadi *race condition* dan tanpa `runBlocking`.
2. **Request Authorization (`AuthInterceptor`)**:
   - Memvalidasi *origin* (`scheme`, `host`, `port`) terhadap `BuildConfig.BASE_URL`.
   - Hanya menyisipkan header `Authorization: Bearer <token>` pada endpoint terproteksi dalam *allowlist* (`/api/v1/hewan` dan turunannya). Path publik yang terdaftar pada `EXACT_PUBLIC_PATHS` (`/api/v1/auth/login`, `/api/v1/auth/register`, dan `/health`) serta endpoint di luar *allowlist* tidak pernah menerima token JWT.
3. **Session Gate (`AuthViewModel` & `TernakKUNavHost`)**:
   - Saat aplikasi dibuka (`SessionStatus.CHECKING`), layar loading ditampilkan hingga inisialisasi DataStore selesai.
   - Jika token tersedia (`AUTHENTICATED`), pengguna langsung diarahkan ke `Daftar Hewan`; jika tidak (`UNAUTHENTICATED`), diarahkan ke `Login`.
4. **Session Expiration Handling**:
   - Ketika endpoint terproteksi mengembalikan `401` atau `403` token tidak valid/kedaluwarsa, `ApiErrorParser` menandainya sebagai `isSessionExpired = true`.
   - `HewanRepositoryImpl` membersihkan token lokal melalui `SessionManager.clearToken()`, yang secara reaktif mengubah `SessionStatus` menjadi `UNAUTHENTICATED` dan mengalihkan pengguna ke `Login` dengan membersihkan back stack terproteksi tanpa *double navigation*.

---

## 11. Testing

Jalankan pengujian dari root project Android menggunakan PowerShell:

- **Local Unit Tests:**
  ```powershell
  .\gradlew.bat :app:testDebugUnitTest
  ```
- **Kompilasi Instrumented Tests:**
  ```powershell
  .\gradlew.bat :app:compileDebugAndroidTestKotlin
  ```
- **Instrumented UI & Navigation Tests (memerlukan emulator/perangkat Android aktif):**
  ```powershell
  .\gradlew.bat :app:connectedDebugAndroidTest
  ```

**Hasil pengujian terakhir** *(pada lingkungan pengembangan Windows + emulator `Pixel_10(AVD) - 17`; hasil dapat berbeda pada environment lain)*:
- **Unit tests (`:app:testDebugUnitTest`)**: `115` passed, `0` failed, `0` skipped.
- **Instrumented tests (`:app:connectedDebugAndroidTest`)**: `28` passed, `0` failed, `0` skipped (mencakup `TernakKUApplicationTest`, `TernakKUNavHostTest`, `LoginScreenTest`, `RegisterScreenTest`, `HewanListScreenTest`, `HewanDetailScreenTest`, `HewanFormScreenTest`, `SkeletonLoadingUiTest`, dan `ExampleInstrumentedTest`).

---

## 12. Build

Perintah build APK dari root project Android:

- **Debug APK:**
  ```powershell
  .\gradlew.bat :app:assembleDebug
  ```
- **Release APK:**
  ```powershell
  .\gradlew.bat :app:assembleRelease
  ```

---

## 13. Security Notes

- **Cleartext HTTP khusus Debug**: Izin lalu lintas HTTP cleartext hanya diaktifkan pada build variant `debug` melalui `app/src/debug/AndroidManifest.xml` dan `app/src/debug/res/xml/network_security_config.xml`.
- **Release menolak Cleartext HTTP**: `app/src/main/AndroidManifest.xml` menetapkan `android:usesCleartextTraffic="false"` tanpa `networkSecurityConfig` debug, sehingga build `release` mewajibkan HTTPS.
- **Release `BASE_URL` Placeholder**: URL produksi pada `buildTypes.release` masih berupa placeholder dan harus diganti dengan endpoint HTTPS produksi sebelum dirilis.
- **Perlindungan Rahasia & Log**: Header `Authorization` disensor pada OkHttp logging (`debug` only), password/token tidak pernah disimpan ke `SavedStateHandle` maupun dicetak ke log, serta **jangan pernah** melakukan commit file `.env`, keystore, kredensial, atau secret ke repository Git.
