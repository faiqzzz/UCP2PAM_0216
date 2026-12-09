# TernakKU — Panduan Demonstrasi & Pengujian UCP2 PAM

Dokumen ini merupakan panduan operasional untuk menyiapkan, mendemonstrasikan, dan menguji aplikasi Android **TernakKU** pada presentasi UCP2 PAM. Seluruh langkah mengacu langsung pada implementasi aktual aplikasi Android (branch `main`) dan REST API backend (branch `backend`).

---

## 1. Persiapan XAMPP / MySQL dan Backend

1. Buka **XAMPP Control Panel** (atau service MySQL/MariaDB lokal Anda) dan jalankan service **MySQL**.
2. Pastikan database target yang dikonfigurasi pada backend sudah tersedia dan dapat diakses oleh service MySQL/MariaDB.
3. Siapkan folder backend dari branch `backend` (`https://github.com/faiqzzz/UCP2PAM_0216`):
   ```powershell
   git clone -b backend https://github.com/faiqzzz/UCP2PAM_0216.git ternak-be
   cd ternak-be
   npm install
   ```
4. Pastikan file `.env` sudah dibuat dari `.env.example` dan diisi konfigurasi database lokal, `PORT=3000`, serta secret JWT lokal Anda sendiri.
   - **Jangan** mempublikasikan atau menampilkan nilai secret/kredensial di file `.env` saat berbagi layar atau melakukan commit.

---

## 2. Menjalankan Backend pada Port 3000

1. Dari folder root backend (`ternak-be`), jalankan server Node.js/Express sesuai skrip di `package.json`:
   ```powershell
   npm run dev
   ```
   *(atau `npm start` sesuai konfigurasi proyek backend).*
2. Verifikasi bahwa server aktif dan database terhubung melalui endpoint health check:
   ```powershell
   Invoke-RestMethod -Uri "http://localhost:3000/health"
   ```
   Atau buka `http://localhost:3000/health` di browser. Pastikan respons menunjukkan status server aktif dan koneksi database berhasil sebelum melanjutkan.

---

## 3. Konfigurasi `adb reverse tcp:3000 tcp:3000`

Pada build `debug`, aplikasi TernakKU dikonfigurasi dengan `BuildConfig.BASE_URL = "http://127.0.0.1:3000/api/v1/"`. Agar Android Emulator (atau perangkat fisik via USB Debugging) dapat mengakses backend yang berjalan di komputer host pada port `3000`:

1. Jalankan Android Emulator dari Android Studio (atau hubungkan perangkat Android dengan USB Debugging aktif).
2. Pastikan perangkat terdeteksi oleh ADB:
   ```powershell
   adb devices
   ```
3. Terapkan port forwarding:
   ```powershell
   adb reverse tcp:3000 tcp:3000
   ```
4. Verifikasi daftar port reverse yang aktif:
   ```powershell
   adb reverse --list
   ```
   Pastikan muncul pemetaan `tcp:3000 tcp:3000`.

---

## 4. Menjalankan Aplikasi Android

1. Buka project `TernakKU` (branch `main`) di **Android Studio**.
2. Pastikan **Gradle Sync** selesai tanpa error.
3. Pilih target emulator/perangkat yang sudah dikenali `adb devices`.
4. Jalankan konfigurasi run `:app` (build variant `debug`) melalui tombol **Run**.
5. *(Opsional — build via PowerShell dari root project Android)*:
   ```powershell
   .\gradlew.bat :app:assembleDebug
   ```

---

## 5. Demo Registrasi dan Login

### A. Registrasi Akun Baru
1. Pada halaman **Masuk ke Akun** (Login), ketuk tautan **Daftar** untuk membuka halaman **Buat Akun Baru**.
2. Uji validasi sisi klien (`AuthValidator`) secara singkat:
   - Kosongkan field lalu tekan **Daftar** → pesan validasi tampil pada field terkait.
   - Masukkan password kurang dari 8 karakter → validasi panjang minimum tampil.
3. Isi **Username** (minimal 3 karakter tanpa spasi), **Email** (format valid dan unik), dan **Password** (minimal 8 karakter). Gunakan toggle ikon mata untuk menunjukkan fungsi visibilitas password.
4. Ketuk **Daftar**:
   - Indikator loading tampil dan tombol dinonaktifkan sementara untuk mencegah *double submission*.
   - Setelah berhasil, navigasi kembali ke halaman **Login** secara otomatis dengan **Email sudah terisi (*prefilled email*)**.
   - Tekan tombol **Back** dari Login untuk membuktikan pengguna tidak kembali ke halaman Register (back stack bersih).

### B. Login
1. Pastikan **Email** sudah terisi dari hasil registrasi (atau ketik email akun yang telah didaftarkan), lalu masukkan **Password**.
2. *(Opsional)* Uji login dengan password salah terlebih dahulu untuk menunjukkan pesan error API yang aman dan rapi tanpa menghapus sesi valid lain.
3. Ketuk **Masuk**:
   - Setelah autentikasi berhasil, aplikasi menyimpan JWT dan profil `Account` ke DataStore (`SessionManager`), lalu mengarahkan ke halaman **Daftar Hewan**.

---

## 6. Demo Katalog, Detail, Pencarian, dan Filter

1. **Katalog & Ringkasan Status**:
   - Saat pemuatan awal, aplikasi menampilkan **Skeleton Loading** menyerupai kartu hewan.
   - Setelah data termuat, perlihatkan ringkasan metrik **Total Hewan**, **Tersedia**, dan **Terjual** beserta daftar kartu hewan.
   - Tunjukkan juga fitur **Pull-to-Refresh** (tarik layar ke bawah) untuk memuat ulang data dari server.
2. **Pencarian (*Search*)**:
   - Ketik kata kunci pada kolom pencarian. Pencarian memfilter katalog secara *real-time* berdasarkan **nama** maupun **jenis** hewan tanpa menghapus data asli (`allItems` terpisah dari `filteredItems`).
   - Ketuk ikon hapus (*clear*) pada kolom pencarian untuk mengembalikan seluruh daftar.
3. **Filter Status**:
   - Pilih chip filter **Semua**, **Tersedia**, dan **Terjual** secara bergantian.
   - Kombinasikan pencarian teks dengan filter status untuk membuktikan keduanya bekerja bersamaan.
4. **Halaman Detail Hewan**:
   - Ketuk salah satu kartu hewan untuk membuka **Detail Hewan**.
   - Selama pemuatan awal detail, tampilkan **Skeleton Loading** detail.
   - Tunjukkan seluruh informasi yang ditampilkan dari API: nama, jenis, harga (format Rupiah), status badge, tanggal lahir, dan ID hewan, beserta tombol **Edit** dan **Hapus**.

---

## 7. Demo Tambah, Edit, dan Hapus Hewan

### A. Tambah Hewan (Create)
1. Dari halaman **Daftar Hewan**, ketuk tombol **FAB (+)** di kanan bawah untuk membuka **Tambah Hewan**.
2. *(Opsional)* Uji validasi `HewanValidator`:
   - Kosongkan nama/jenis atau masukkan harga `0` → pesan error muncul pada field terkait.
   - Buka **DatePicker** pada field **Tanggal Lahir** → perlihatkan bahwa tanggal setelah hari ini (*future date*) tidak dapat dipilih, dan jika diketik manual tanggal masa depan akan ditolak oleh validator.
3. Isi data hewan sementara untuk demo (misalnya nama, jenis, harga bilangan bulat `> 0`, tanggal lahir opsional `<=` hari ini, dan status `Tersedia`/`Terjual`), lalu ketuk **Simpan**.
4. Setelah sukses, aplikasi kembali ke **Daftar Hewan** dan **otomatis me-refresh daftar tepat satu kali** sehingga hewan baru langsung muncul.

### B. Edit Hewan (Update)
1. Buka **Detail Hewan** pada data demo yang baru saja dibuat, lalu ketuk **Edit**.
2. Selama data awal dimuat, tampilkan **Skeleton Loading** form (*initial load guard* memastikan form tidak dapat disubmit sebelum data awal berhasil dimuat).
3. Ubah beberapa field (misalnya nama, harga, tanggal lahir, atau status menjadi `Terjual`), lalu ketuk **Simpan Perubahan**.
4. Setelah sukses, aplikasi kembali ke **Detail Hewan** dengan data terbaru; saat kembali ke **Daftar Hewan**, daftar juga tersinkronisasi otomatis.

### C. Hapus Hewan (Delete)
1. Dari **Detail Hewan** pada **data sementara hasil demo Create** *(hindari menghapus data acuan penting di database)*, ketuk tombol **Hapus** (warna merah destruktif).
2. Tunjukkan dialog konfirmasi destruktif yang menampilkan nama hewan beserta pilihan **Batal** dan **Ya, Hapus**.
3. Ketuk **Ya, Hapus** → data dihapus dari backend, aplikasi kembali ke **Daftar Hewan**, dan katalog langsung di-refresh tanpa menampilkan item yang sudah dihapus.

---

## 8. Demo Logout dan Session Persistence

### A. Session Persistence (Cold Start)
1. Dalam keadaan sudah login di halaman **Daftar Hewan**, tutup paksa (*swipe away* dari Recents) aplikasi TernakKU.
2. Buka kembali aplikasi TernakKU dari launcher:
   - Aplikasi menampilkan **Session Checking Screen** (loading bertema TernakKU) sembari `SessionManager` membaca token dari DataStore.
   - Karena token masih tersimpan (`SessionStatus.AUTHENTICATED`), pengguna langsung masuk ke **Daftar Hewan** tanpa berkedip ke halaman Login.

### B. Logout
1. Ketuk tombol **Logout** pada top bar halaman **Daftar Hewan**.
2. `AuthViewModel.logout()` menghapus token dan metadata akun di DataStore melalui `AuthRepository` → `SessionManager.clearToken()`.
3. `SessionStatus` berubah reaktif menjadi `UNAUTHENTICATED`, sehingga `TernakKUNavHost` mengarahkan pengguna ke halaman **Login** dan membersihkan back stack halaman terproteksi.
4. Tekan tombol **Back** pada perangkat/emulator untuk membuktikan pengguna **tidak dapat kembali** ke halaman Daftar Hewan setelah logout.

---

## 9. Ringkasan Arsitektur untuk Sesi Tanya Jawab

### MVVM (Model–View–ViewModel)
- **View (Jetpack Compose Screens)**: Hanya merender UI berdasarkan immutable `StateFlow` (`collectAsStateWithLifecycle()`) dan meneruskan event pengguna lewat callback. Tidak ada pemanggilan Retrofit atau DataStore langsung dari Composable.
- **ViewModel (`AuthViewModel`, `HewanListViewModel`, `HewanDetailViewModel`, `HewanFormViewModel`)**: Menyimpan state layar, menjalankan validasi domain (`AuthValidator`, `HewanValidator`), memanggil kontrak repository via `viewModelScope`, dan mencegah *race condition* serta *duplicate submission* menggunakan *request generation ID*.
- **Model (Domain)**: Entitas murni (`Account`, `Hewan`, `StatusHewan`) dan wrapper `ApiResult<T>` yang independen dari framework UI maupun networking.

### Repository Pattern & Manual DI
- **Domain Interfaces (`AuthRepository`, `HewanRepository`)** memisahkan kontrak bisnis dari detail implementasi jaringan/penyimpanan.
- **Data Implementations (`AuthRepositoryImpl`, `HewanRepositoryImpl`)** memetakan DTO ↔ Domain (`DataMappers`), mengeksekusi panggilan Retrofit di `Dispatchers.IO`, memparsing error secara aman via `ApiErrorParser`, dan menjaga sinkronisasi `SessionManager`.
- **Manual DI**: `TernakKUApplication` memegang satu instance singleton `AppContainer` (`DefaultAppContainer`) selama lifecycle proses aplikasi, dan `AppViewModelProvider.createFactory(container)` menyuntikkan repository ke seluruh ViewModel tanpa library DI eksternal.

### JWT Authentication & Keamanan
- **Penyimpanan**: Token JWT dan profil dasar `Account` disimpan di Preferences DataStore (`SessionManager`), tanpa pernah menyimpan password. Cache in-memory (`AtomicReference`) dipakai agar OkHttp interceptor dapat membaca token secara non-blocking tanpa `runBlocking`, dilindungi `Mutex` dan `CompletableDeferred` *initialization barrier*.
- **Penyisipan Header (`AuthInterceptor`)**: Memvalidasi *origin* (`scheme`, `host`, `port`) terhadap `BuildConfig.BASE_URL` dan hanya menyisipkan `Authorization: Bearer <token>` pada *allowlist* endpoint terproteksi (`/api/v1/hewan` dan turunannya). Endpoint publik (`/api/v1/auth/login`, `/api/v1/auth/register`, `/health`) tidak pernah menerima token.
- **Session Expiration**: Jika API terproteksi mengembalikan `401`/`403` token kedaluwarsa, `HewanRepositoryImpl` membersihkan sesi lokal dan `TernakKUNavHost` mengalihkan pengguna ke Login secara idempoten.
- **Keamanan Jaringan**: Cleartext HTTP hanya diizinkan pada build variant `debug`; build `release` menetapkan `android:usesCleartextTraffic="false"` tanpa konfigurasi cleartext.

---

## 10. Troubleshooting Koneksi Emulator

| Gejala | Kemungkinan Penyebab | Solusi |
|---|---|---|
| Gagal terhubung / *Connection refused* ke `127.0.0.1:3000` | `adb reverse` belum dijalankan atau emulator baru direstart | Jalankan ulang `adb reverse tcp:3000 tcp:3000` lalu verifikasi dengan `adb reverse --list`. |
| Permintaan timeout atau gagal dari backend | Server Node.js belum berjalan atau MySQL XAMPP mati | Pastikan service **MySQL** di XAMPP aktif, jalankan server backend, dan cek `GET http://localhost:3000/health`. |
| `adb: more than one device/emulator` | Lebih dari satu perangkat/emulator terhubung bersamaan | Tentukan target spesifik dengan `adb -s <device_id> reverse tcp:3000 tcp:3000` (lihat ID via `adb devices`). |
| Error `CLEARTEXT communication not permitted` | Menjalankan build variant `release` ke URL HTTP lokal | Pastikan Active Build Variant di Android Studio adalah **`debug`** saat demo lokal. |
| Ingin menjalankan emulator tanpa `adb reverse` | Memilih alamat loopback host bawaan Android Emulator | Secara default project menggunakan `127.0.0.1:3000` + `adb reverse`; alternatifnya ubah sementara `BASE_URL` debug di `app/build.gradle.kts` ke `http://10.0.2.2:3000/api/v1/` (tidak direkomendasikan mengubah saat presentasi jika `adb reverse` sudah aktif). |

---

## 11. Checklist Sebelum Presentasi

- [ ] **XAMPP / MySQL** dalam keadaan running dan database TernakKU siap.
- [ ] **Backend TernakKU** berjalan pada port `3000` dan `GET http://localhost:3000/health` merespons normal.
- [ ] **Android Emulator** (atau perangkat fisik) aktif dan terdeteksi di `adb devices`.
- [ ] **`adb reverse tcp:3000 tcp:3000`** sudah dieksekusi dan terverifikasi via `adb reverse --list`.
- [ ] **Build variant `debug`** terpasang dan berjalan lancar di emulator.
- [ ] **Skenario akun demo** sudah disiapkan (siap mendaftarkan akun baru yang unik atau login dengan akun demo lokal Anda).
- [ ] **Terminal/IDE bersih** — pastikan file `.env` backend tidak terbuka di layar saat share screen.
- [ ] *(Opsional verifikasi otomatis sebelum presentasi)* Jalankan pengujian lokal dari root project Android:
  ```powershell
  .\gradlew.bat :app:testDebugUnitTest
  .\gradlew.bat :app:connectedDebugAndroidTest
  ```
