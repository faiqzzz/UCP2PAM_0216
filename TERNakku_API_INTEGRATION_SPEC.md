# TERNAKKU ANDROID API INTEGRATION SPECIFICATION

**Proyek:** TernakKU — Aplikasi Manajemen Katalog Hewan Ternak (UCP 2 PAM 2026)
**Target Platform Client:** Android Native (Kotlin, Jetpack Compose, MVVM, Navigation Compose, Coroutines & StateFlow)
**Backend Stack Aktual:** Node.js (`v22.20.0`), Express (`4.22.1`), Sequelize (`6.37.8`), MySQL2 (`3.22.3`) / MariaDB (`10.4.32`), JWT (`jsonwebtoken 9.0.3`), Bcrypt (`5.1.1`)
**Dokumen Acuan:** Kode Sumber Aktual `ternak-be/src/*` & Hasil Runtime Verification (8 Desember 2026)

> **Legenda Klasifikasi Bukti:**
> - **[FAKTA SOURCE CODE]**: Terbukti secara statis dari pembacaan baris kode pada `ternak-be/src/`.
> - **[TERVERIFIKASI RUNTIME]**: Terbukti secara langsung dari eksekusi HTTP request terhadap server Express + MariaDB aktif pada `localhost:3000`.
> - **[PERLU KONFIRMASI]**: Perilaku atau kebutuhan bisnis/UI yang belum diuji secara runtime (mis. `DELETE`) atau bergantung pada kebijakan dosen penguji.

---

## 1. Project Overview

**TernakKU** adalah sistem manajemen inventaris dan penjualan hewan ternak berbasis arsitektur *client-server*. Backend menyediakan RESTful API berbasis JSON yang memisahkan dua domain utama:

1. **Authentication (`/api/v1/auth`)**: Pendaftaran akun pengguna (`register`) dan autentikasi kredensial (`login`) yang menerbitkan **JSON Web Token (JWT)**.
2. **Catalog Management (`/api/v1/hewan`)**: Operasi manajemen data hewan ternak (`Create`, `Read List`, `Read Detail`, `Update`, `Delete`) yang seluruhnya diproteksi oleh middleware verifikasi JWT (`auth.middleware.js`).
3. **System Health (`/health`)**: Pemeriksaan status hidup server Express sekaligus konektivitas aktif ke database MySQL/MariaDB.

Dokumen ini menjadi **kontrak teknis tunggal (*Single Source of Truth*)** bagi pengembangan aplikasi Android Kotlin agar seluruh lapisan (`DTO`, `Retrofit`, `OkHttp Interceptor`, `DataStore`, `Repository`, `ViewModel`, dan `Jetpack Compose UI`) selaras 100% dengan implementasi aktual backend tanpa mengandalkan asumsi.

---

## 2. Backend Architecture

### 2.1 Arsitektur Lapisan Backend
**[FAKTA SOURCE CODE]** Backend dibangun dengan pola **Layered MVC + Service Layer**:

```text
HTTP Request (Android OkHttp / Retrofit)
   │
   ▼
src/index.js ──► express.json() ──► GET /health (db.sequelize.authenticate())
   │
   └──► /api/v1 (src/routes/v1/index.js)
          │
          ├──► /auth (src/routes/v1/auth.routes.js)
          │      ├── POST /register ──► authVal.register ──► validate.middleware ──► auth.controller.register ──► AuthService.register
          │      └── POST /login    ───────────────────────────────────────────────► auth.controller.login    ──► AuthService.login
          │
          └──► /hewan (src/routes/v1/hewan.routes.js)
                 │   [Global Router Guard: router.use(authMiddleware)]
                 ├── GET    /     ──► hewan.controller.getMany ──► HewanService.getAll
                 ├── GET    /:id  ──► hewan.controller.getOne  ──► HewanService.getById
                 ├── POST   /     ──► hewan.controller.create  ──► HewanService.create
                 ├── PUT    /:id  ──► hewan.controller.update  ──► HewanService.update
                 └── DELETE /:id  ──► hewan.controller.remove  ──► HewanService.delete
```

### 2.2 Konfigurasi Server & Jaringan
| Parameter | Fakta Implementasi (`src/index.js`, `src/config/database.js`) | Implikasi Android |
| :--- | :--- | :--- |
| **Port Default** | Dikonfigurasi melalui variabel environment `PORT` (lokal: `3000`) **[FAKTA SOURCE CODE]** | Emulator mengakses `http://10.0.2.2:3000/`; perangkat fisik via USB mengakses `http://localhost:3000/` dengan `adb reverse tcp:3000 tcp:3000` atau IP LAN laptop. |
| **Body Parser** | Hanya `app.use(express.json())` **[FAKTA SOURCE CODE]** | Semua request `POST` dan `PUT` wajib berformat JSON (`Content-Type: application/json`). Tidak mendukung `multipart/form-data` atau `x-www-form-urlencoded`. |
| **Protokol Lokal** | HTTP non-TLS (`http://`) **[TERVERIFIKASI RUNTIME]** | `AndroidManifest.xml` wajib mengaktifkan `android:usesCleartextTraffic="true"` (atau menggunakan `network_security_config.xml`). |
| **Deployment Cloud** | Terdapat `vercel.json`, tetapi `src/index.js` tidak mengekspor `module.exports = app` **[FAKTA SOURCE CODE]** | **[PERLU KONFIRMASI]** Gunakan server lokal saat pengembangan & demo ujian kecuali dosen memberikan URL server eksternal terpisah. |

---

## 3. API Endpoint Documentation

### Ringkasan Seluruh Endpoint

| No | Kategori | Method | URL Path | Auth Required | Validator Middleware | HTTP Sukses | Status Verifikasi |
| :-: | :--- | :---: | :--- | :---: | :---: | :---: | :--- |
| 1 | Health | `GET` | `/health` | Tidak | Tidak ada | `200` | **[TERVERIFIKASI RUNTIME]** |
| 2 | Auth | `POST` | `/api/v1/auth/register` | Tidak | `authVal.register` + `validate` | `201` | **[TERVERIFIKASI RUNTIME]** |
| 3 | Auth | `POST` | `/api/v1/auth/login` | Tidak | Tidak ada | `200` | **[TERVERIFIKASI RUNTIME]** |
| 4 | Hewan | `GET` | `/api/v1/hewan` | **Ya (`Bearer`)** | Tidak ada | `200` | **[TERVERIFIKASI RUNTIME]** |
| 5 | Hewan | `GET` | `/api/v1/hewan/:id` | **Ya (`Bearer`)** | Tidak ada | `200` | **[TERVERIFIKASI RUNTIME]** |
| 6 | Hewan | `POST` | `/api/v1/hewan` | **Ya (`Bearer`)** | **Tidak dipasang** *(dead code)* | `201` | **[TERVERIFIKASI RUNTIME]** |
| 7 | Hewan | `PUT` | `/api/v1/hewan/:id` | **Ya (`Bearer`)** | Tidak ada | `200` | **[TERVERIFIKASI RUNTIME]** |
| 8 | Hewan | `DELETE` | `/api/v1/hewan/:id` | **Ya (`Bearer`)** | Tidak ada | `200` | **[FAKTA SOURCE CODE]** / **[PERLU KONFIRMASI RUNTIME]** |

> **Catatan Format Pembungkus JSON (*Envelope*)**:
> - Endpoint **`/api/v1/auth/*` TIDAK memiliki properti `success: Boolean`** pada response sukses maupun error bisnis (`400` duplikat, `401` login); properti `success: false` hanya muncul ketika gagal di `validate.middleware.js` (`register` input invalid).
> - Endpoint **`/api/v1/hewan/*` SELALU memiliki properti `success: Boolean`** pada response controller (`200`, `201`, `400`, `404`, `500`), **KECUALI** jika ditolak lebih dulu oleh `auth.middleware.js` (`401`/`403`) yang hanya mengembalikan `{"message": "..."}`.

---

### 3.1 `GET /health`
- **HTTP Method & URL**: `GET /health` *(perhatikan: berada di root `/health`, **bukan** `/api/v1/health`)* **[FAKTA SOURCE CODE]**
- **Tujuan**: Memeriksa apakah server Express hidup dan koneksi Sequelize ke MySQL/MariaDB aktif (`db.sequelize.authenticate()`).
- **Authentication**: Tidak diperlukan.
- **Request Headers**: `Accept: application/json`
- **Request Body**: Tidak ada.
- **Response Sukses (`200 OK`)** **[TERVERIFIKASI RUNTIME]**:
  ```json
  {
    "status": "UP",
    "message": "Server and Database are running smoothly",
    "timestamp": "2026-12-08T01:33:54.782Z",
    "database": "Connected"
  }
  ```
- **Response Error (`503 Service Unavailable`)** **[FAKTA SOURCE CODE — `src/index.js:19-24`]**:
  ```json
  {
    "status": "DOWN",
    "message": "Database connection failed",
    "timestamp": "2026-12-08T01:33:54.782Z",
    "error": "<pesan error koneksi database>"
  }
  ```
- **Catatan Khusus Android**: Karena Base URL utama Retrofit umumnya diset ke `http://10.0.2.2:3000/api/v1/`, jika ingin memanggil `/health` dari Retrofit, gunakan anotasi `@GET("/health")` (diawali `/` agar me-*resolve* terhadap root host) atau URL penuh `@Url`.

---

### 3.2 `POST /api/v1/auth/register`
- **HTTP Method & URL**: `POST /api/v1/auth/register`
- **Tujuan**: Mendaftarkan akun pengguna baru ke tabel `Accounts` di dalam transaksi database dengan *row-level lock* (`lock: true`).
- **Authentication**: Tidak diperlukan.
- **Request Headers**: `Content-Type: application/json`
- **Request Body**:

| Field | Tipe JSON | Wajib? | Aturan Validasi Backend (`auth.validation.js`) |
| :--- | :---: | :---: | :--- |
| `username` | `String` | Ya | `.trim()`, tidak kosong, panjang `>= 3` karakter, tidak boleh mengandung whitespace (`/\s/`), harus unik di DB. |
| `email` | `String` | Ya | Format email valid (`.isEmail()`), dimutasi oleh **`.normalizeEmail()`**, harus unik di DB. |
| `password` | `String` | Ya | Panjang minimal `8` karakter (`.isLength({ min: 8 })`). |

- **Contoh JSON Request**:
  ```json
  {
    "username": "qa_ucp2_test",
    "email": "qaucp2test@ternakku.local",
    "password": "<REDACTED_PASSWORD>"
  }
  ```
- **Response Sukses (`201 Created`)** **[TERVERIFIKASI RUNTIME]**:
  ```json
  {
    "message": "Registrasi Berhasil",
    "data": {
      "id": "b4d33efb-0fe4-46af-a86c-7bc5cf4a5eb5",
      "username": "qa_ucp2_test",
      "email": "qaucp2test@ternakku.local",
      "updatedAt": "2026-12-08T01:26:52.836Z",
      "createdAt": "2026-12-08T01:26:52.836Z"
    }
  }
  ```
- **Response Error**:
  1. **`400 Bad Request` — Gagal Validasi Input (`validate.middleware.js`)** **[TERVERIFIKASI RUNTIME]**:
     ```json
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
           "value": "<REDACTED_SENSITIVE_INPUT>",
           "msg": "Password minimal 8 karakter",
           "path": "password",
           "location": "body"
         }
       ]
     }
     ```
  2. **`400 Bad Request` — Duplikasi Email atau Username (`auth.controller.js`)** **[TERVERIFIKASI RUNTIME]**:
     ```json
     {
       "message": "Email sudah digunakan"
     }
     ```
     *(atau `{"message": "Username sudah digunakan"}` jika `username` sudah terdaftar)*.
- **Catatan Khusus Android**:
  - Endpoint `register` **tidak mengembalikan JWT token**. Setelah registrasi berhasil (`201`), arahkan pengguna ke halaman Login (atau panggil `login` secara berantai).
  - **JANGAN memetakan atau mencatat properti `errors[].value`** di DTO Android karena backend memantulkan nilai asli `password` yang gagal validasi pada properti `value`!
  - **[PERLU KONFIRMASI]** PDF Ketentuan UCP 2 bagian *Essentials Feature* hanya menulis `1. Login`, namun endpoint `/register` aktif penuh. Disarankan tetap menyediakan layar `RegisterScreen` agar penguji dapat membuat akun baru langsung dari aplikasi.

---

### 3.3 `POST /api/v1/auth/login`
- **HTTP Method & URL**: `POST /api/v1/auth/login`
- **Tujuan**: Memverifikasi kredensial `email` dan `password` serta menerbitkan token JWT dengan masa berlaku 24 jam (`1d`).
- **Authentication**: Tidak diperlukan.
- **Request Headers**: `Content-Type: application/json`
- **Request Body**:

| Field | Tipe JSON | Wajib? | Keterangan Backend (`auth.controller.js` & `auth.service.js`) |
| :--- | :---: | :---: | :--- |
| `email` | `String` | Ya | Identifier pencarian akun (`where: { email }`). **Login tidak menerima `username`**. Tidak melewati `express-validator` maupun `.normalizeEmail()`. |
| `password` | `String` | Ya | Diverifikasi menggunakan `bcrypt.compare(password, user.password)`. |

- **Contoh JSON Request**:
  ```json
  {
    "email": "qaucp2test@ternakku.local",
    "password": "<REDACTED_PASSWORD>"
  }
  ```
- **Response Sukses (`200 OK`)** **[TERVERIFIKASI RUNTIME]**:
  ```json
  {
    "message": "Login Berhasil",
    "token": "<REDACTED_JWT_TOKEN>",
    "user": {
      "id": "b4d33efb-0fe4-46af-a86c-7bc5cf4a5eb5",
      "username": "qa_ucp2_test"
    }
  }
  ```
- **Response Error (`401 Unauthorized`)** **[TERVERIFIKASI RUNTIME & FAKTA SOURCE CODE]**:
  - Email tidak terdaftar: `{"message": "User tidak ditemukan"}`
  - Password tidak cocok: `{"message": "Password salah"}`
  - Field `email` tidak dikirim (`undefined`): `{"message": "WHERE parameter \"email\" has invalid \"undefined\" value"}` *(masih berstatus HTTP `401` karena semua exception di `auth.controller.login` ditangkap dan dikembalikan dengan `res.status(401)`)*.
- **Catatan Khusus Android**:
  - Perhatikan bahwa `token` dan `user` berada **di root JSON** (tidak dibungkus objek `data`).
  - Objek `user` pada response login hanya memiliki `id` (`String` UUID) dan `username` (`String`), **tanpa `email`**.

---

### 3.4 `GET /api/v1/hewan`
- **HTTP Method & URL**: `GET /api/v1/hewan`
- **Tujuan**: Mengambil seluruh daftar katalog hewan ternak terurut berdasarkan waktu pembuatan terbaru (`ORDER BY createdAt DESC`).
- **Authentication**: **Wajib** (`Authorization: Bearer <token>`).
- **Request Headers**: `Authorization: Bearer <token>`
- **Request Body**: **Tidak ada** *(jangan mengirim body pada method `GET`)*.
- **Query Parameters**: Tidak ada yang didukung backend (`req.query` tidak dibaca).
- **Response Sukses (`200 OK`)** **[TERVERIFIKASI RUNTIME]**:
  ```json
  {
    "success": true,
    "message": "Data berhasil diambil!",
    "data": [
      {
        "id": 1,
        "nama": "TEST_UCP2_Domba_Garut",
        "jenis": "Domba",
        "tanggal_lahir": "2024-01-15",
        "harga": 3750000,
        "status": "terjual",
        "createdAt": "2026-12-08T01:35:07.000Z",
        "updatedAt": "2026-12-08T01:35:09.000Z"
      }
    ]
  }
  ```
  *(Jika tabel kosong, `"data"` bernilai `[]` dengan HTTP `200 OK`)*.
- **Response Error**:
  - `401 Unauthorized` (tanpa token): `{"message": "Akses ditolak, token tidak ada"}` **[TERVERIFIKASI RUNTIME]**
  - `403 Forbidden` (token rusak/expired): `{"message": "Token tidak valid atau kadaluarsa"}` **[TERVERIFIKASI RUNTIME]**
  - `500 Internal Server Error` (gagal query DB): `{"success": false, "message": "<error.message>"}` **[FAKTA SOURCE CODE]**
- **Catatan Khusus Android**:
  - **Waspada Typo Dokumentasi Postman**: Pada koleksi Postman dosen, item `HEWAN GET ALL REQUEST` salah mencantumkan URL `/api/v1/hewan/1` dan menyertakan request body. Pada Retrofit Android, **wajib** gunakan `@GET("hewan")` tanpa `@Body`.
  - Karena tidak ada endpoint pencarian di server, hasil `data: List<HewanDto>` inilah yang menjadi sumber data untuk fitur **Search & Filter** berbasis `StateFlow` di `ViewModel`.

---

### 3.5 `GET /api/v1/hewan/:id`
- **HTTP Method & URL**: `GET /api/v1/hewan/{id}` (`id` bertipe `Int`)
- **Tujuan**: Mengambil detail satu data hewan ternak berdasarkan Primary Key `id`.
- **Authentication**: **Wajib** (`Authorization: Bearer <token>`).
- **Request Headers**: `Authorization: Bearer <token>`
- **Request Body**: Tidak ada.
- **Response Sukses (`200 OK`)** **[TERVERIFIKASI RUNTIME]**:
  ```json
  {
    "success": true,
    "message": "Data berhasil diambil!",
    "data": {
      "id": 1,
      "nama": "TEST_UCP2_Domba_Garut",
      "jenis": "Domba",
      "tanggal_lahir": "2024-01-15",
      "harga": 3500000,
      "status": "tersedia",
      "createdAt": "2026-12-08T01:35:07.000Z",
      "updatedAt": "2026-12-08T01:35:07.000Z"
    }
  }
  ```
- **Response Error**:
  - `404 Not Found` (ID tidak ditemukan): `{"success": false, "message": "Hewan tidak ditemukan"}` **[TERVERIFIKASI RUNTIME]**
  - `401 Unauthorized`: `{"message": "Akses ditolak, token tidak ada"}`
  - `403 Forbidden`: `{"message": "Token tidak valid atau kadaluarsa"}`
- **Catatan Khusus Android**: Gunakan endpoint ini untuk memuat ulang (*fresh fetch*) halaman Detail dan halaman Edit berdasarkan `hewanId: Int` yang dikirim melalui `Navigation Compose` route argument.

---

### 3.6 `POST /api/v1/hewan`
- **HTTP Method & URL**: `POST /api/v1/hewan`
- **Tujuan**: Menambahkan data hewan ternak baru ke tabel `Hewans` dalam transaksi database.
- **Authentication**: **Wajib** (`Authorization: Bearer <token>`).
- **Request Headers**:
  - `Authorization: Bearer <token>`
  - `Content-Type: application/json`
- **Request Body**:

| Field | Tipe JSON | Wajib di Model DB? | Default DB | Keterangan Aktual (`Hewan.model.js`) |
| :--- | :---: | :---: | :---: | :--- |
| `nama` | `String` | **Ya** (`allowNull: false`) | — | Nama hewan ternak. *(Catatan: string kosong `""` tidak ditolak DB, wajib divalidasi di Android!)*. |
| `jenis` | `String` | **Ya** (`allowNull: false`) | — | Jenis hewan (contoh: `"Sapi"`, `"Kambing"`, `"Domba"`). |
| `tanggal_lahir` | `String?` | Tidak (`allowNull: true`) | `null` | Format tanggal ISO `YYYY-MM-DD` (`DataTypes.DATEONLY`), contoh `"2024-01-15"`, atau `null`. |
| `harga` | `Int` | **Ya** (`allowNull: false`) | — | Bilangan bulat 32-bit (`INT`), wajib divalidasi `> 0` di Android. |
| `status` | `String` | Tidak (opsional) | `"tersedia"` | Hanya menerima nilai `"tersedia"` atau `"terjual"`. |

- **Contoh JSON Request**:
  ```json
  {
    "nama": "TEST_UCP2_Domba_Garut",
    "jenis": "Domba",
    "tanggal_lahir": "2024-01-15",
    "harga": 3500000,
    "status": "tersedia"
  }
  ```
- **Response Sukses (`201 Created`)** **[TERVERIFIKASI RUNTIME]**:
  ```json
  {
    "success": true,
    "message": "Data berhasil ditambahkan!",
    "data": {
      "id": 1,
      "nama": "TEST_UCP2_Domba_Garut",
      "jenis": "Domba",
      "tanggal_lahir": "2024-01-15",
      "harga": 3500000,
      "status": "tersedia",
      "updatedAt": "2026-12-08T01:35:07.835Z",
      "createdAt": "2026-12-08T01:35:07.835Z"
    }
  }
  ```
- **Response Error**:
  - `400 Bad Request` (field `NOT NULL` bernilai `null`/hilang atau pelanggaran tipe/ENUM SQL) **[TERVERIFIKASI RUNTIME]**:
    ```json
    {
      "success": false,
      "message": "notNull Violation: Hewan.nama cannot be null,\nnotNull Violation: Hewan.jenis cannot be null,\nnotNull Violation: Hewan.harga cannot be null"
    }
    ```
  - `401 Unauthorized` / `403 Forbidden` (dari `auth.middleware.js`).
- **Catatan Khusus Android**: Karena `hewan.validation.js` tidak dipasang di route, jangan mengirim string kosong `""` pada `tanggal_lahir` jika user mengosongkan tanggal (string `""` pada kolom `DATE` MySQL dalam `NO_ZERO_DATE` SQL mode akan memicu error database); kirimkan `null` atau wajibkan user memilih tanggal `YYYY-MM-DD` melalui `DatePicker`.

---

### 3.7 `PUT /api/v1/hewan/:id`
- **HTTP Method & URL**: `PUT /api/v1/hewan/{id}` (`id` bertipe `Int`)
- **Tujuan**: Memperbarui data hewan ternak yang sudah ada berdasarkan `id`.
- **Authentication**: **Wajib** (`Authorization: Bearer <token>`).
- **Request Headers**:
  - `Authorization: Bearer <token>`
  - `Content-Type: application/json`
- **Request Body**: Sama dengan `POST /api/v1/hewan` (`nama`, `jenis`, `tanggal_lahir`, `harga`, `status`). *(Secara implementasi Sequelize `hewan.update(payload)`, pengiriman sebagian field juga didukung, namun dari form Edit Android disarankan mengirim kelima field secara utuh)*.
- **Contoh JSON Request**:
  ```json
  {
    "nama": "TEST_UCP2_Domba_Garut",
    "jenis": "Domba",
    "tanggal_lahir": "2024-01-15",
    "harga": 3750000,
    "status": "terjual"
  }
  ```
- **Response Sukses (`200 OK`)** **[TERVERIFIKASI RUNTIME]**:
  ```json
  {
    "success": true,
    "message": "Update berhasil",
    "data": {
      "id": 1,
      "nama": "TEST_UCP2_Domba_Garut",
      "jenis": "Domba",
      "tanggal_lahir": "2024-01-15",
      "harga": 3750000,
      "status": "terjual",
      "createdAt": "2026-12-08T01:35:07.000Z",
      "updatedAt": "2026-12-08T01:35:09.381Z"
    }
  }
  ```
- **Response Error**:
  - **`400 Bad Request` — ID Tidak Ditemukan ATAU Input Gagal DB** **[TERVERIFIKASI RUNTIME]**:
    ```json
    {
      "success": false,
      "message": "Hewan tidak ditemukan"
    }
    ```
  - `401 Unauthorized` / `403 Forbidden`.
- **Catatan Khusus Android**: Perhatikan bahwa berbeda dengan `GET /hewan/:id` yang mereturn `404`, **`PUT /hewan/:id` mereturn HTTP `400`** ketika data tidak ditemukan (`hewan.controller.js` baris 35 menangkap semua error service dengan `res.status(400)`).

---

### 3.8 `DELETE /api/v1/hewan/:id`
- **HTTP Method & URL**: `DELETE /api/v1/hewan/{id}` (`id` bertipe `Int`)
- **Tujuan**: Menghapus permanen (*hard delete*) satu baris data hewan dari tabel `Hewans` (`hewan.destroy({ transaction: t })`).
- **Authentication**: **Wajib** (`Authorization: Bearer <token>`).
- **Request Headers**: `Authorization: Bearer <token>`
- **Request Body**: **Tidak ada** *(abaikan contoh request body pada dokumentasi Postman)*.
- **Response Sukses (`200 OK`)** **[FAKTA SOURCE CODE — `hewan.controller.js:41-42` & `hewan.service.js:51`]** *(status runtime: **[PERLU KONFIRMASI]** karena eksekusi `DELETE` sengaja ditahan untuk menjaga data uji)*:
  ```json
  {
    "success": true,
    "message": "Data hewan berhasil dihapus"
  }
  ```
- **Response Error** **[FAKTA SOURCE CODE — `hewan.controller.js:44`]**:
  - **`400 Bad Request`** (jika `id` tidak ditemukan di DB):
    ```json
    {
      "success": false,
      "message": "Hewan tidak ditemukan"
    }
    ```
  - `401 Unauthorized` / `403 Forbidden`.
- **Catatan Khusus Android**: Response sukses `DELETE` **tidak memiliki field `data`** (`data == null`). Gunakan tipe generik `HewanApiResponse<Unit>` (dengan `val data: T? = null`) sehingga deserializer JSON tidak gagal saat `data` tidak ada di payload response.

---

## 4. Authentication & JWT

### 4.1 Mekanisme Hashing & Penerbitan Token
1. **Password Hashing** **[FAKTA SOURCE CODE & TERVERIFIKASI RUNTIME]**:
   - Menggunakan library `bcrypt` dengan `saltRounds = 10` (`bcrypt.hash(data.password, 10)`), menghasilkan string hash sepanjang 60 karakter di kolom `Accounts.password`.
   - Saat login, verifikasi dilakukan dengan `bcrypt.compare(password, user.password)`.
2. **Struktur JWT Payload** **[FAKTA SOURCE CODE — `auth.service.js:59-63` & TERVERIFIKASI RUNTIME]**:
   - Algoritma: `HS256` (default `jsonwebtoken`).
   - Payload claims yang disematkan server:
     ```json
     {
       "id": "<uuid-v4-account>",
       "username": "<username-account>",
       "iat": 1796693212,
       "exp": 1796779612
     }
     ```
3. **Masa Berlaku Token (`expiresIn`)**:
   - Ditetapkan selama **`'1d'` (`86.400` detik / 24 jam)** sejak login (`exp - iat == 86400` terbukti saat runtime).
   - **Tidak tersedia endpoint refresh token** maupun endpoint logout di backend.

### 4.2 Pengiriman Token & Perilaku Middleware (`auth.middleware.js`)
- Token wajib dikirim pada HTTP Header:
  ```http
  Authorization: Bearer <jwt_token>
  ```
- **Sensitivitas Format** **[FAKTA SOURCE CODE — `auth.middleware.js:6-10`]**:
  - Middleware mengecek `!authHeader || !authHeader.startsWith('Bearer ')` (huruf `B` kapital diikuti satu spasi). Mengirim `bearer <token>` (huruf kecil) akan ditolak dengan HTTP `401`!

| Kondisi Token | HTTP Status | Response JSON Aktual | Tindakan Wajib di Android |
| :--- | :---: | :--- | :--- |
| Header `Authorization` tidak ada | `401` | `{"message": "Akses ditolak, token tidak ada"}` | Hapus sesi lokal & arahkan ke `LoginScreen` |
| Prefix bukan `'Bearer '` (mis. `'bearer '`) | `401` | `{"message": "Akses ditolak, token tidak ada"}` | Pastikan Interceptor selalu menulis `"Bearer $token"` |
| Token kosong setelah spasi (`'Bearer '`) | `403` | `{"message": "Token tidak valid atau kadaluarsa"}` | Cegah pengiriman header jika `token.isBlank()` |
| Signature tidak cocok / malformed | `403` | `{"message": "Token tidak valid atau kadaluarsa"}` | Hapus sesi lokal & arahkan ke `LoginScreen` |
| Token sudah lewat 24 jam (`TokenExpiredError`) | `403` | `{"message": "Token tidak valid atau kadaluarsa"}` | Hapus sesi lokal, tampilkan pesan sesi berakhir, arahkan ke `LoginScreen` |

### 4.3 Strategi Penyimpanan Token di Android
- Gunakan **Jetpack DataStore (`Preferences DataStore`)** untuk menyimpan:
  - `AUTH_TOKEN` (`String`)
  - `USER_ID` (`String`)
  - `USERNAME` (`String`)
- Untuk efisiensi `OkHttp Interceptor` (yang berjalan secara sinkron di background thread OkHttp), sediakan cache token *in-memory* (`@Volatile var cachedToken: String?`) yang disinkronkan dari `Flow` DataStore saat aplikasi menyala dan langsung diperbarui setiap kali `saveSession()` atau `clearSession()` dipanggil, sehingga Interceptor tidak perlu memblokir thread UI dengan `runBlocking` berulang kali.

---

## 5. Database Model Mapping

**[FAKTA SOURCE CODE & TERVERIFIKASI RUNTIME (`DESCRIBE` MariaDB)]**

### 5.1 Tabel `Accounts` (Model Sequelize: `Account`)
| Kolom Backend | Tipe Sequelize | Tipe MariaDB Aktual | Nullable | Key | Pemetaan Tipe Kotlin |
| :--- | :--- | :--- | :---: | :---: | :--- |
| `id` | `DataTypes.UUID` (`UUIDV4`) | `char(36)` | `NO` | `PRI` | `String` *(bukan `Int`!)* |
| `username` | `DataTypes.STRING` | `varchar(255)` | `NO` | `UNI` | `String` |
| `password` | `DataTypes.STRING` | `varchar(255)` | `NO` | — | `String` *(hanya di Request DTO, tidak pernah ada di Response)* |
| `email` | `DataTypes.STRING` | `varchar(255)` | `NO` | `UNI` | `String` *(nullable pada `UserDto` jika berbagi model dengan response Login)* |
| `createdAt` | `DataTypes.DATE` | `datetime` | `NO` | — | `String?` (ISO-8601 UTC) |
| `updatedAt` | `DataTypes.DATE` | `datetime` | `NO` | — | `String?` (ISO-8601 UTC) |

### 5.2 Tabel `Hewans` (Model Sequelize: `Hewan`)
| Kolom Backend | Tipe Sequelize | Tipe MariaDB Aktual | Nullable | Default | Pemetaan Tipe Kotlin |
| :--- | :--- | :--- | :---: | :---: | :--- |
| `id` | `DataTypes.INTEGER` | `int(11) auto_increment` | `NO` | Auto | `Int` |
| `nama` | `DataTypes.STRING` | `varchar(255)` | `NO` | — | `String` |
| `jenis` | `DataTypes.STRING` | `varchar(255)` | `NO` | — | `String` |
| `tanggal_lahir` | `DataTypes.DATEONLY` | `date` | **`YES`** | `NULL` | `String?` (`"YYYY-MM-DD"`) |
| `harga` | `DataTypes.INTEGER` | `int(11)` | `NO` | — | `Int` (`1 .. 2_147_483_647`) |
| `status` | `DataTypes.ENUM('tersedia','terjual')` | `enum('tersedia','terjual')` | `YES` | `'tersedia'` | `String` di DTO → `StatusHewan` Enum di Domain |
| `createdAt` | `DataTypes.DATE` | `datetime` | `NO` | — | `String` (ISO-8601 UTC) |
| `updatedAt` | `DataTypes.DATE` | `datetime` | `NO` | — | `String` (ISO-8601 UTC) |

*(Catatan: Tidak ada Foreign Key antara `Accounts` dan `Hewans`).*

---

## 6. Kotlin Data Model & DTO

Rancangan di bawah ini menggunakan **`kotlinx.serialization`** (`@Serializable` & `@SerialName`) — standar modern Jetpack Compose & Kotlin 2.x — serta memisahkan **Request DTO**, **Response DTO**, dan **Domain Model** tanpa menambahkan satu pun field fiktif di luar backend.

### 6.1 Request DTOs (`data/remote/dto/request/`)
```kotlin
package com.example.ternakku.data.remote.dto.request

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RegisterRequestDto(
    @SerialName("username") val username: String,
    @SerialName("email") val email: String,
    @SerialName("password") val password: String
)

@Serializable
data class LoginRequestDto(
    @SerialName("email") val email: String,
    @SerialName("password") val password: String
)

@Serializable
data class HewanRequestDto(
    @SerialName("nama") val nama: String,
    @SerialName("jenis") val jenis: String,
    @SerialName("tanggal_lahir") val tanggalLahir: String?, // Format "YYYY-MM-DD" atau null
    @SerialName("harga") val harga: Int,
    @SerialName("status") val status: String // "tersedia" atau "terjual"
)
```

### 6.2 Response DTOs (`data/remote/dto/response/`)
```kotlin
package com.example.ternakku.data.remote.dto.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// --- AUTH RESPONSE DTOs ---

@Serializable
data class RegisterUserDto(
    @SerialName("id") val id: String,
    @SerialName("username") val username: String,
    @SerialName("email") val email: String,
    @SerialName("createdAt") val createdAt: String,
    @SerialName("updatedAt") val updatedAt: String
)

@Serializable
data class RegisterResponseDto(
    @SerialName("message") val message: String,
    @SerialName("data") val data: RegisterUserDto
)

@Serializable
data class LoginUserDto(
    @SerialName("id") val id: String,
    @SerialName("username") val username: String
)

@Serializable
data class LoginResponseDto(
    @SerialName("message") val message: String,
    @SerialName("token") val token: String,
    @SerialName("user") val user: LoginUserDto
)

// --- HEWAN / CATALOG RESPONSE DTOs ---

@Serializable
data class HewanDto(
    @SerialName("id") val id: Int,
    @SerialName("nama") val nama: String,
    @SerialName("jenis") val jenis: String,
    @SerialName("tanggal_lahir") val tanggalLahir: String? = null,
    @SerialName("harga") val harga: Int,
    @SerialName("status") val status: String? = "tersedia",
    @SerialName("createdAt") val createdAt: String,
    @SerialName("updatedAt") val updatedAt: String
)

@Serializable
data class HewanBaseResponseDto<T>(
    @SerialName("success") val success: Boolean,
    @SerialName("message") val message: String,
    @SerialName("data") val data: T? = null // null pada endpoint DELETE /api/v1/hewan/:id
)

// --- HEALTH RESPONSE DTO ---

@Serializable
data class HealthResponseDto(
    @SerialName("status") val status: String,
    @SerialName("message") val message: String,
    @SerialName("timestamp") val timestamp: String,
    @SerialName("database") val database: String? = null,
    @SerialName("error") val error: String? = null
)

// --- UNIFIED ERROR RESPONSE DTO ---
// PENTING: Properti 'value' pada ValidationFieldErrorDto SENGAJA TIDAK DIDEKLARASIKAN
// (diabaikan oleh ignoreUnknownKeys = true) agar password/input sensitif tidak pernah masuk ke memori objek error!

@Serializable
data class ValidationFieldErrorDto(
    @SerialName("msg") val msg: String,
    @SerialName("path") val path: String? = null
)

@Serializable
data class ApiErrorResponseDto(
    @SerialName("success") val success: Boolean? = null,
    @SerialName("message") val message: String? = null,
    @SerialName("errors") val errors: List<ValidationFieldErrorDto>? = null
)
```

### 6.3 Domain Models & Mapper (`domain/model/`)
Memisahkan konvensi `snake_case` backend (`tanggal_lahir`) dan string literal enum (`"tersedia"`, `"terjual"`) menjadi tipe Kotlin yang aman untuk UI Jetpack Compose:

```kotlin
package com.example.ternakku.domain.model

import com.example.ternakku.data.remote.dto.request.HewanRequestDto
import com.example.ternakku.data.remote.dto.response.HewanDto

enum class StatusHewan(val rawValue: String, val labelUi: String) {
    TERSEDIA(rawValue = "tersedia", labelUi = "Tersedia"),
    TERJUAL(rawValue = "terjual", labelUi = "Terjual");

    companion object {
        fun fromRaw(value: String?): StatusHewan =
            entries.firstOrNull { it.rawValue.equals(value, ignoreCase = true) } ?: TERSEDIA
    }
}

data class UserSession(
    val id: String,
    val username: String,
    val token: String
)

data class Hewan(
    val id: Int,
    val nama: String,
    val jenis: String,
    val tanggalLahir: String?, // "YYYY-MM-DD" atau null
    val harga: Int,
    val status: StatusHewan,
    val createdAt: String,
    val updatedAt: String
)

fun HewanDto.toDomain(): Hewan = Hewan(
    id = id,
    nama = nama,
    jenis = jenis,
    tanggalLahir = tanggalLahir,
    harga = harga,
    status = StatusHewan.fromRaw(status),
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun Hewan.toRequestDto(): HewanRequestDto = HewanRequestDto(
    nama = nama.trim(),
    jenis = jenis.trim(),
    tanggalLahir = tanggalLahir?.takeIf { it.isNotBlank() },
    harga = harga,
    status = status.rawValue
)
```

---

## 7. Retrofit Integration

### 7.1 Retrofit API Interfaces (`data/remote/api/`)
Menggunakan `Response<T>` dari Retrofit agar kode status HTTP (`200`, `201`, `400`, `401`, `403`, `404`, `500`, `503`) dan `errorBody()` dapat diperiksa secara eksplisit tanpa terlempar sebagai `HttpException` mentah.

```kotlin
package com.example.ternakku.data.remote.api

import com.example.ternakku.data.remote.dto.request.HewanRequestDto
import com.example.ternakku.data.remote.dto.request.LoginRequestDto
import com.example.ternakku.data.remote.dto.request.RegisterRequestDto
import com.example.ternakku.data.remote.dto.response.HealthResponseDto
import com.example.ternakku.data.remote.dto.response.HewanBaseResponseDto
import com.example.ternakku.data.remote.dto.response.HewanDto
import com.example.ternakku.data.remote.dto.response.LoginResponseDto
import com.example.ternakku.data.remote.dto.response.RegisterResponseDto
import kotlinx.serialization.json.JsonElement
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface AuthApiService {
    @POST("auth/register")
    suspend fun register(
        @Body request: RegisterRequestDto
    ): Response<RegisterResponseDto>

    @POST("auth/login")
    suspend fun login(
        @Body request: LoginRequestDto
    ): Response<LoginResponseDto>

    // Leading slash "/" meresolve ke root host: http://<host>:3000/health
    @GET("/health")
    suspend fun checkHealth(): Response<HealthResponseDto>
}

interface HewanApiService {
    @GET("hewan")
    suspend fun getAllHewan(): Response<HewanBaseResponseDto<List<HewanDto>>>

    @GET("hewan/{id}")
    suspend fun getHewanById(
        @Path("id") id: Int
    ): Response<HewanBaseResponseDto<HewanDto>>

    @POST("hewan")
    suspend fun createHewan(
        @Body request: HewanRequestDto
    ): Response<HewanBaseResponseDto<HewanDto>>

    @PUT("hewan/{id}")
    suspend fun updateHewan(
        @Path("id") id: Int,
        @Body request: HewanRequestDto
    ): Response<HewanBaseResponseDto<HewanDto>>

    @DELETE("hewan/{id}")
    suspend fun deleteHewan(
        @Path("id") id: Int
    ): Response<HewanBaseResponseDto<JsonElement?>>
}
```

### 7.2 Authorization Interceptor & OkHttp + JSON Converter (`data/remote/NetworkModule.kt`)
```kotlin
package com.example.ternakku.data.remote

import com.example.ternakku.data.remote.api.AuthApiService
import com.example.ternakku.data.remote.api.HewanApiService
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class AuthInterceptor(
    private val tokenProvider: () -> String?
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath

        // Jangan sisipkan token pada endpoint publik (/api/v1/auth/* dan /health)
        val isPublicEndpoint = path.contains("/auth/") || path == "/health"
        val token = tokenProvider()?.takeIf { it.isNotBlank() }

        val request = if (!isPublicEndpoint && token != null) {
            original.newBuilder()
                // WAJIB 'Bearer ' dengan huruf B kapital sesuai auth.middleware.js baris 6
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}

object NetworkClientFactory {
    // Gunakan 10.0.2.2 untuk Android Emulator, atau localhost jika memakai `adb reverse tcp:3000 tcp:3000`
    const val DEFAULT_BASE_URL = "http://10.0.2.2:3000/api/v1/"

    val jsonConfig: Json = Json {
        ignoreUnknownKeys = true // Wajib agar field seperti errors[].value tidak menyebabkan crash
        coerceInputValues = true
        explicitNulls = true     // Mengirim "tanggal_lahir": null secara eksplisit bila dikosongkan
    }

    fun createOkHttpClient(
        tokenProvider: () -> String?,
        isDebug: Boolean = false
    ): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            // Gunakan HEADERS atau BASIC (hindari BODY di produksi agar password/errors[].value tidak tercatat di Logcat)
            level = if (isDebug) HttpLoggingInterceptor.Level.HEADERS else HttpLoggingInterceptor.Level.NONE
            redactHeader("Authorization") // Wajib sensor JWT di Logcat!
        }

        return OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenProvider))
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun createRetrofit(okHttpClient: OkHttpClient, baseUrl: String = DEFAULT_BASE_URL): Retrofit {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(jsonConfig.asConverterFactory(contentType))
            .build()
    }
}
```

---

## 8. Repository Architecture

Alur arsitektur satu arah (*Unidirectional Data Flow*) yang wajib dipatuhi:

```text
Compose Screen (UI) ──(Events)──► ViewModel ──(suspend)──► Repository ──► Retrofit API ──► Backend Express
Compose Screen (UI) ◄─(StateFlow)─ ViewModel ◄─(ApiResult)─ Repository ◄──(Response<T>)─── Backend Express
```

### 8.1 Representasi Hasil Operasi (`ApiResult`)
```kotlin
package com.example.ternakku.domain.common

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T, val message: String? = null) : ApiResult<T>
    data class Error(
        val message: String,
        val httpCode: Int? = null,
        val isUnauthorized: Boolean = false // true pada HTTP 401/403 di endpoint terlindungi
    ) : ApiResult<Nothing>
}
```

### 8.2 Pengelolaan Token (`SessionPreferences` / DataStore)
- Menyimpan token JWT setelah `login()` sukses (`200 OK`).
- Menyediakan `sessionFlow: Flow<UserSession?>` agar `Navigation Compose` secara reaktif berpindah ke `LoginScreen` begitu `clearSession()` dipanggil (baik karena klik tombol Logout maupun karena menerima `401`/`403` dari `auth.middleware.js`).

### 8.3 Rancangan `AuthRepository` & `HewanRepository`
```kotlin
package com.example.ternakku.data.repository

import com.example.ternakku.data.local.SessionManager
import com.example.ternakku.data.remote.ApiErrorParser
import com.example.ternakku.data.remote.api.AuthApiService
import com.example.ternakku.data.remote.api.HewanApiService
import com.example.ternakku.data.remote.dto.request.HewanRequestDto
import com.example.ternakku.data.remote.dto.request.LoginRequestDto
import com.example.ternakku.data.remote.dto.request.RegisterRequestDto
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.UserSession
import com.example.ternakku.domain.model.toDomain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AuthRepository(
    private val api: AuthApiService,
    private val sessionManager: SessionManager,
    private val errorParser: ApiErrorParser
) {
    suspend fun register(username: String, email: String, password: String): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val res = api.register(RegisterRequestDto(username.trim(), email.trim(), password))
                if (res.isSuccessful && res.body() != null) {
                    ApiResult.Success(Unit, res.body()!!.message)
                } else {
                    // Jangan tandai 401/403 di auth endpoint sebagai session expired
                    ApiResult.Error(
                        message = errorParser.parse(res.code(), res.errorBody()?.string()),
                        httpCode = res.code(),
                        isUnauthorized = false
                    )
                }
            } catch (e: Exception) {
                ApiResult.Error(errorParser.parseException(e))
            }
        }

    suspend fun login(email: String, password: String): ApiResult<UserSession> =
        withContext(Dispatchers.IO) {
            try {
                val res = api.login(LoginRequestDto(email.trim(), password))
                val body = res.body()
                if (res.isSuccessful && body != null) {
                    val session = UserSession(
                        id = body.user.id,
                        username = body.user.username,
                        token = body.token
                    )
                    sessionManager.saveSession(session)
                    ApiResult.Success(session, body.message)
                } else {
                    // HTTP 401 di /auth/login berarti "User tidak ditemukan" atau "Password salah"
                    ApiResult.Error(
                        message = errorParser.parse(res.code(), res.errorBody()?.string()),
                        httpCode = res.code(),
                        isUnauthorized = false
                    )
                }
            } catch (e: Exception) {
                ApiResult.Error(errorParser.parseException(e))
            }
        }

    suspend fun logout() {
        sessionManager.clearSession()
    }
}

class HewanRepository(
    private val api: HewanApiService,
    private val sessionManager: SessionManager,
    private val errorParser: ApiErrorParser
) {
    suspend fun getAllHewan(): ApiResult<List<Hewan>> = withContext(Dispatchers.IO) {
        executeProtected(
            call = { api.getAllHewan() },
            transform = { body -> body.data.orEmpty().map { it.toDomain() } to body.message }
        )
    }

    suspend fun getHewanById(id: Int): ApiResult<Hewan> = withContext(Dispatchers.IO) {
        executeProtected(
            call = { api.getHewanById(id) },
            transform = { body ->
                val dto = requireNotNull(body.data) { "Data hewan kosong" }
                dto.toDomain() to body.message
            }
        )
    }

    suspend fun createHewan(request: HewanRequestDto): ApiResult<Hewan> = withContext(Dispatchers.IO) {
        executeProtected(
            call = { api.createHewan(request) },
            transform = { body ->
                val dto = requireNotNull(body.data) { "Data hewan kosong" }
                dto.toDomain() to body.message
            }
        )
    }

    suspend fun updateHewan(id: Int, request: HewanRequestDto): ApiResult<Hewan> = withContext(Dispatchers.IO) {
        executeProtected(
            call = { api.updateHewan(id, request) },
            transform = { body ->
                val dto = requireNotNull(body.data) { "Data hewan kosong" }
                dto.toDomain() to body.message
            }
        )
    }

    suspend fun deleteHewan(id: Int): ApiResult<Unit> = withContext(Dispatchers.IO) {
        executeProtected(
            call = { api.deleteHewan(id) },
            transform = { body -> Unit to body.message }
        )
    }

    private suspend fun <Dto, Domain> executeProtected(
        call: suspend () -> retrofit2.Response<Dto>,
        transform: (Dto) -> Pair<Domain, String>
    ): ApiResult<Domain> {
        return try {
            val res = call()
            val body = res.body()
            if (res.isSuccessful && body != null) {
                val (domainData, msg) = transform(body)
                ApiResult.Success(domainData, msg)
            } else {
                val isAuthExpired = res.code() == 401 || res.code() == 403
                if (isAuthExpired) {
                    sessionManager.clearSession() // Otomatis memicu redirect ke LoginScreen
                }
                ApiResult.Error(
                    message = errorParser.parse(res.code(), res.errorBody()?.string()),
                    httpCode = res.code(),
                    isUnauthorized = isAuthExpired
                )
            }
        } catch (e: Exception) {
            ApiResult.Error(errorParser.parseException(e))
        }
    }
}
```

---

## 9. ViewModel & UI State

### 9.1 Standar UI State (`Loading`, `Success`, `Error`) & Pencarian Client-Side (`StateFlow`)
Karena `GET /api/v1/hewan` mengembalikan seluruh data sekaligus tanpa endpoint pencarian di server, fitur **Search ("S" pada CRUDS)** dibangun secara reaktif di `HewanListViewModel` menggunakan kombinasi `StateFlow`:

```kotlin
package com.example.ternakku.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ternakku.data.repository.HewanRepository
import com.example.ternakku.domain.common.ApiResult
import com.example.ternakku.domain.model.Hewan
import com.example.ternakku.domain.model.StatusHewan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CatalogListUiState {
    data object Loading : CatalogListUiState
    data class Success(
        val items: List<Hewan>,
        val totalAllItems: Int
    ) : CatalogListUiState
    data class Error(val message: String, val isUnauthorized: Boolean = false) : CatalogListUiState
}

class HewanListViewModel(
    private val hewanRepository: HewanRepository
) : ViewModel() {

    private val _rawFetchState = MutableStateFlow<ApiResult<List<Hewan>>?>(null)
    private val _isLoading = MutableStateFlow(false)

    val searchQuery = MutableStateFlow("")
    val statusFilter = MutableStateFlow<StatusHewan?>(null) // null = Semua Status

    val uiState: StateFlow<CatalogListUiState> = combine(
        _isLoading,
        _rawFetchState,
        searchQuery,
        statusFilter
    ) { loading, result, query, status ->
        when {
            loading -> CatalogListUiState.Loading
            result is ApiResult.Error -> CatalogListUiState.Error(result.message, result.isUnauthorized)
            result is ApiResult.Success -> {
                val q = query.trim()
                val filtered = result.data.filter { hewan ->
                    val matchQuery = q.isEmpty() ||
                        hewan.nama.contains(q, ignoreCase = true) ||
                        hewan.jenis.contains(q, ignoreCase = true)
                    val matchStatus = status == null || hewan.status == status
                    matchQuery && matchStatus
                }
                CatalogListUiState.Success(
                    items = filtered,
                    totalAllItems = result.data.size
                )
            }
            else -> CatalogListUiState.Loading
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CatalogListUiState.Loading
    )

    fun loadHewan() {
        viewModelScope.launch {
            _isLoading.value = true
            _rawFetchState.value = hewanRepository.getAllHewan()
            _isLoading.value = false
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        searchQuery.value = newQuery
    }

    fun onStatusFilterChange(newStatus: StatusHewan?) {
        statusFilter.value = newStatus
    }
}
```

### 9.2 Form Submission State (`Idle`, `Submitting`, `Success`, `Error`)
Untuk layar `Register`, `Login`, `Create Hewan`, dan `Edit Hewan`, pisahkan **Form Input State** (nilai field + pesan validasi per field) dari **Submission State** (`Idle`, `Loading`, `Submitted(message)`, `Failed(message)`) agar input form pengguna tidak hilang ketika request gagal (`400`/`401`).

---

## 10. Error Handling

### 10.1 Matriks Hasil Pengujian Aktual Backend
Seluruh skenario di bawah ini telah diverifikasi secara nyata terhadap backend dan wajib ditangani oleh **Unified Error Parser**:

| Skenario | Endpoint | HTTP Status | Format Body Aktual dari Backend | Kategori Penanganan Android |
| :--- | :--- | :---: | :--- | :--- |
| Register berhasil | `POST /api/v1/auth/register` | `201` | `{"message":"Registrasi Berhasil","data":{...}}` | Sukses → Navigasi ke Login |
| Register gagal validasi | `POST /api/v1/auth/register` | `400` | `{"success":false,"errors":[{"type":"field","value":"...","msg":"...","path":"...","location":"body"}]}` | Baca `errors[].msg` (**Abaikan `value`!**) |
| Email sudah digunakan | `POST /api/v1/auth/register` | `400` | `{"message":"Email sudah digunakan"}` | Baca `message` |
| Login berhasil | `POST /api/v1/auth/login` | `200` | `{"message":"Login Berhasil","token":"...","user":{...}}` | Simpan sesi ke DataStore → Home |
| Password salah / User tidak ada | `POST /api/v1/auth/login` | `401` | `{"message":"Password salah"}` / `{"message":"User tidak ditemukan"}` | Baca `message` *(Jangan trigger auto-logout global)* |
| Tidak ada token | `/api/v1/hewan*` | `401` | `{"message":"Akses ditolak, token tidak ada"}` | Hapus sesi DataStore → Redirect Login |
| Token tidak valid / expired | `/api/v1/hewan*` | `403` | `{"message":"Token tidak valid atau kadaluarsa"}` | Hapus sesi DataStore → Redirect Login |
| GET detail tidak ditemukan | `GET /api/v1/hewan/:id` | `404` | `{"success":false,"message":"Hewan tidak ditemukan"}` | Baca `message` (tampilkan state Not Found) |
| PUT data tidak ditemukan | `PUT /api/v1/hewan/:id` | **`400`** | `{"success":false,"message":"Hewan tidak ditemukan"}` | Baca `message` *(meskipun HTTP `400`, bukan `404`!)* |
| Request POST kosong | `POST /api/v1/hewan` | `400` | `{"success":false,"message":"notNull Violation: Hewan.nama cannot be null..."}` | Dicegah validasi form Android; fallback baca `message` |

### 10.2 Implementasi `ApiErrorParser` (Aman dari Kebocoran `errors[].value`)
```kotlin
package com.example.ternakku.data.remote

import com.example.ternakku.data.remote.dto.response.ApiErrorResponseDto
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.SocketTimeoutException

class ApiErrorParser(private val json: Json) {

    fun parse(httpCode: Int, rawErrorBody: String?): String {
        if (!rawErrorBody.isNullOrBlank()) {
            try {
                val parsed = json.decodeFromString<ApiErrorResponseDto>(rawErrorBody)

                // 1. Prioritaskan properti "message" (mencakup Login 401, AuthMiddleware 401/403,
                //    Duplicate Register 400, GET 404, PUT/DELETE Not Found 400, Sequelize 400/500)
                if (!parsed.message.isNullOrBlank()) {
                    return sanitizeSequelizeMessage(parsed.message)
                }

                // 2. Fallback ke array "errors" dari express-validator (Register 400)
                //    HANYA membaca .msg (TIDAK membaca .value demi keamanan password!)
                val validatorMessages = parsed.errors
                    ?.mapNotNull { it.msg.takeIf(String::isNotBlank) }
                    ?.distinct()
                if (!validatorMessages.isNullOrEmpty()) {
                    return validatorMessages.joinToString(separator = "\n")
                }
            } catch (_: Exception) {
                // Jika server mengembalikan HTML (mis. route salah 404 default Express), lanjut ke fallback kode HTTP
            }
        }

        return when (httpCode) {
            400 -> "Permintaan tidak valid (400)."
            401 -> "Sesi tidak terautentikasi (401)."
            403 -> "Sesi berakhir atau token tidak valid (403)."
            404 -> "Data tidak ditemukan (404)."
            500 -> "Terjadi kesalahan internal pada server (500)."
            503 -> "Layanan atau database sedang tidak tersedia (503)."
            else -> "Terjadi kesalahan jaringan (HTTP $httpCode)."
        }
    }

    fun parseException(e: Throwable): String = when (e) {
        is SocketTimeoutException -> "Koneksi ke server habis waktu (timeout). Periksa apakah server backend menyala."
        is IOException -> "Tidak dapat terhubung ke server. Pastikan backend berjalan di port 3000."
        else -> e.localizedMessage ?: "Terjadi kesalahan yang tidak diketahui."
    }

    private fun sanitizeSequelizeMessage(raw: String): String =
        if (raw.contains("notNull Violation", ignoreCase = true)) {
            "Mohon lengkapi seluruh kolom wajib (Nama, Jenis, dan Harga)."
        } else {
            raw
        }
}
```

---

## 11. Android Validation Rules

Mengingat `hewan.validation.js` **belum dipasang** pada `hewan.routes.js` dan `/api/v1/auth/login` tidak memiliki validator server-side, ViewModel Android **wajib** menerapkan aturan validasi berikut sebelum mengirim request ke Repository:

### 11.1 Form Register & Login
| Field | Layar | Aturan Validasi Client-Side di Android | Alasan Teknis Backend |
| :--- | :---: | :--- | :--- |
| `username` | Register | Trim spasi awal/akhir, wajib diisi, panjang `>= 3` karakter, tidak mengandung spasi (`!it.contains(Regex("\\s"))`) | Menyamai aturan `auth.validation.js` baris 4–13. |
| `email` | Register & Login | Trim, tidak kosong, cocok `Patterns.EMAIL_ADDRESS` | Menyamai `.isEmail()` & mencegah pengiriman `undefined` pada Login. |
| `password` | Register | Panjang minimal `8` karakter | Menyamai `.isLength({ min: 8 })` di `auth.validation.js` baris 15. |
| `password` | Login | Tidak boleh kosong (`isNotEmpty()`) | Mencegah error `bcrypt.compare` di server. |

### 11.2 Form Tambah & Edit Hewan (`POST` & `PUT /api/v1/hewan`)
| Field | Aturan Validasi Client-Side di Android | Alasan Teknis Backend |
| :--- | :--- | :--- |
| `nama` | `nama.trim().isNotEmpty()` dan maksimal `255` karakter | Sequelize `allowNull: false` tidak menolak string kosong `""`, sedangkan `VARCHAR(255)` membatasi panjang. |
| `jenis` | `jenis.trim().isNotEmpty()` dan maksimal `255` karakter | Sama dengan `nama`. |
| `harga` | Hanya digit angka, dikonversi via `toIntOrNull()`, wajib **`!= null && harga > 0`** (otomatis menjaga batas `Int.MAX_VALUE = 2_147_483_647`) | Kolom MariaDB bertipe `int(11)` dan aturan bisnis di `hewan.validation.js` menuntut `harga > 0`. |
| `tanggal_lahir` | Opsional (`null` diperbolehkan oleh `allowNull: true` di model), ATAU jika diisi wajib berformat `YYYY-MM-DD` (`Regex("^\\d{4}-\\d{2}-\\d{2}$")`) melalui komponen `DatePicker` | Mencegah pengiriman format tanggal lokal (mis. `15/01/2024`) atau string kosong `""` ke kolom `DATE` MariaDB. |
| `status` | Hanya dipilih melalui komponen terbatas (`FilterChip` / `SegmentedButton` / `ExposedDropdownMenuBox`) dari enum `StatusHewan` (`"tersedia"` atau `"terjual"`) | Kolom MariaDB bertipe `enum('tersedia','terjual')`; string lain akan ditolak SQL. |

---

## 12. Integration Flow

Berikut alur end-to-end integrasi aplikasi Android dari inisialisasi hingga seluruh siklus CRUDS:

1. **App Startup & Session Check**:
   - Aplikasi membaca `SessionManager.sessionFlow` dari DataStore.
   - Jika `token` tidak ada → `NavHost` menampilkan **`LoginScreen`**.
   - Jika `token` ada → `AuthInterceptor` memuat token ke memori, `NavHost` membuka **`CatalogListScreen`** dan memicu `HewanListViewModel.loadHewan()`.
2. **Alur Registrasi (`RegisterScreen`)**:
   - User mengisi `username`, `email`, `password` → ViewModel memvalidasi aturan Bagian 11.1.
   - Memanggil `AuthRepository.register(...)` → `POST /api/v1/auth/register`.
   - Sukses (`201`): tampilkan Snackbar `"Registrasi Berhasil"` dan navigasi kembali ke `LoginScreen` (dengan mem-*prefill* `email`).
3. **Alur Login (`LoginScreen`)**:
   - User mengisi `email` dan `password` → ViewModel memvalidasi input tidak kosong & format email valid.
   - Memanggil `AuthRepository.login(...)` → `POST /api/v1/auth/login`.
   - Sukses (`200`): `SessionManager` menyimpan `token`, `user.id`, dan `user.username` ke DataStore → navigasi ke `CatalogListScreen` dengan `popUpTo(LoginRoute) { inclusive = true }`.
4. **Alur Read List & Search (`CatalogListScreen`)**:
   - ViewModel memanggil `GET /api/v1/hewan` dengan header `Authorization: Bearer <token>`.
   - Daftar hewan disimpan pada `_rawFetchState`. Ketika pengguna mengetik di SearchBar atau memilih filter chip (`Semua` / `Tersedia` / `Terjual`), `combine(...)` pada `StateFlow` langsung memfilter list secara instan tanpa request jaringan tambahan.
5. **Alur Create Hewan (`HewanFormScreen` — Mode Tambah)**:
   - User mengisi form (`nama`, `jenis`, `tanggal_lahir` via DatePicker, `harga`, `status`) → ViewModel memvalidasi aturan Bagian 11.2.
   - Memanggil `POST /api/v1/hewan` → Sukses (`201`): kembali ke `CatalogListScreen` dan panggil `loadHewan()` agar list tersinkronisasi dengan urutan `createdAt DESC` dari server.
6. **Alur Read Detail & Update Hewan (`HewanDetailScreen` & `HewanFormScreen` — Mode Edit)**:
   - Layar menerima `hewanId: Int` dari `NavBackStackEntry` → memanggil `GET /api/v1/hewan/{id}`.
   - Jika `404`: tampilkan pesan `"Hewan tidak ditemukan"` dan tombol kembali.
   - Saat menyimpan perubahan Edit: memanggil `PUT /api/v1/hewan/{id}` → Sukses (`200`): segarkan detail / kembali ke daftar katalog dan muat ulang data. *(Jika error `400` dengan `"Hewan tidak ditemukan"`, tangani setara dengan data telah terhapus)*.
7. **Alur Delete Hewan (`HewanDetailScreen` / Item Action)**:
   - Tampilkan `AlertDialog` konfirmasi penghapusan sebelum eksekusi.
   - Saat dikonfirmasi: panggil `DELETE /api/v1/hewan/{id}` → Sukses (`200`): tampilkan Snackbar `"Data hewan berhasil dihapus"`, kembali ke `CatalogListScreen`, dan segarkan daftar.
8. **Alur Kedaluwarsa Token (`401`/`403`) & Logout Manual**:
   - Jika salah satu operasi `/api/v1/hewan*` menerima HTTP `401` atau `403`, `HewanRepository` otomatis memanggil `sessionManager.clearSession()`.
   - Observer sesi utama mengarahkan pengguna kembali ke `LoginScreen` dan membersihkan seluruh *navigation back stack*.

---

## 13. Known Issues & Considerations

Enam temuan hasil pengujian runtime beserta perhatian arsitektural tambahan yang **wajib** diantisipasi oleh tim Android:

1. **Validator `hewan.validation.js` Belum Dipasang (*Dead Code*) [FAKTA SOURCE CODE & TERVERIFIKASI RUNTIME]**
   - File `src/validations/hewan.validation.js` ada di repository, tetapi tidak di-import di `src/routes/v1/hewan.routes.js`.
   - Akibatnya, backend tidak menolak `nama: ""` (string kosong) maupun `harga: -5000` (angka negatif). Validasi di sisi Android (Bagian 11.2) bersifat **kritis dan wajib**.
2. **Tidak Tersedia Endpoint Pencarian di Server [FAKTA SOURCE CODE & TERVERIFIKASI RUNTIME]**
   - `GET /api/v1/hewan` selalu mengembalikan seluruh baris tabel `Hewans`. Seluruh kebutuhan pencarian (`Search` pada spesifikasi **CRUDS**) diselesaikan di sisi Android menggunakan transformasi `StateFlow` (`combine`).
3. **Inkonsistensi Status HTTP `404` vs `400` Saat Data Tidak Ditemukan [TERVERIFIKASI RUNTIME]**
   - `GET /api/v1/hewan/9999` mengembalikan **HTTP `404`**, sedangkan `PUT /api/v1/hewan/9999` (dan `DELETE` berdasarkan `hewan.controller.js:44`) mengembalikan **HTTP `400`** dengan JSON `{"success": false, "message": "Hewan tidak ditemukan"}`.
   - Jangan menulis logika `if (code == 404)` semata untuk mendeteksi data tidak ditemukan pada operasi `PUT`/`DELETE`; selalu baca pesan dari `ApiErrorParser`.
4. **Kebocoran Nilai Input Sensitif pada `errors[].value` Saat Register Gagal [TERVERIFIKASI RUNTIME]**
   - `express-validator` pada `POST /api/v1/auth/register` mengembalikan nilai asli yang dikirim user di dalam `errors[].value` (termasuk `password` yang gagal validasi panjang `< 8` karakter).
   - DTO `ValidationFieldErrorDto` di Android **dilarang** mendeklarasikan properti `value`, dan `HttpLoggingInterceptor` tidak boleh mencatat body pada build rilis/demo publik.
5. **Asimetri `.normalizeEmail()` Antara Register dan Login pada Alamat `@gmail.com` [FAKTA SOURCE CODE]**
   - `POST /api/v1/auth/register` menjalankan `.normalizeEmail()` (yang secara default menghapus tanda titik `.` pada bagian lokal alamat `@gmail.com`, misal `budi.santoso@gmail.com` disimpan ke DB menjadi `budisantoso@gmail.com`).
   - Sebaliknya, `POST /api/v1/auth/login` **tidak** menjalankan `.normalizeEmail()`, sehingga login menggunakan `budi.santoso@gmail.com` akan gagal dengan `401 User tidak ditemukan`.
   - **Rekomendasi**: Saat pengujian & presentasi, gunakan alamat email tanpa titik sebelum `@gmail.com` (atau domain non-Gmail). Di UI Register Android, dapat ditampilkan *helper text* peringatan jika user mengetik titik sebelum `@gmail.com`.
6. **Ketidaksesuaian Dokumentasi Postman Dosen vs Implementasi Aktual [FAKTA SOURCE CODE & TERVERIFIKASI RUNTIME]**
   - Pada dokumentasi Postman, request `HEWAN GET ALL` salah tertulis `GET /api/v1/hewan/1` (seharusnya `GET /api/v1/hewan`), dan request `GET`/`DELETE` menyertakan JSON body. Implementasi Retrofit Android **wajib** mengikuti kode sumber aktual (`@GET("hewan")` tanpa body).
7. **Ketersediaan Data Uji Awal di Database Lokal [TERVERIFIKASI RUNTIME]**
   - Saat ini pada database MariaDB lokal (`ternak`) telah tersedia 1 akun uji (`qa_ucp2_test` / `qaucp2test@ternakku.local`) dan 1 data hewan uji (`id = 1`, `nama = "TEST_UCP2_Domba_Garut"`, `jenis = "Domba"`, `tanggal_lahir = "2024-01-15"`, `harga = 3750000`, `status = "terjual"`) yang siap langsung tampil saat pengujian awal `CatalogListScreen`.

---

## 14. Android Integration Checklist

### A. Konfigurasi Proyek & Jaringan Android
- [ ] Tambahkan permission `<uses-permission android:name="android.permission.INTERNET" />` di `AndroidManifest.xml`.
- [ ] Aktifkan `android:usesCleartextTraffic="true"` pada `<application>` di `AndroidManifest.xml` untuk koneksi HTTP lokal port `3000`.
- [ ] Tambahkan dependencies: Retrofit 2 (`2.11.0+`), Converter `kotlinx-serialization`, OkHttp 4 + `logging-interceptor`, Jetpack DataStore Preferences, Lifecycle ViewModel Compose, dan Navigation Compose.
- [ ] Konfigurasikan Base URL ke `http://10.0.2.2:3000/api/v1/` (Emulator) atau siapkan `adb reverse tcp:3000 tcp:3000` dengan `http://localhost:3000/api/v1/` (Perangkat Fisik USB).

### B. Data Layer, Keamanan & Error Handling
- [ ] Pastikan `RegisterUserDto.id` dan `LoginUserDto.id` bertipe **`String`** (UUID), sedangkan `HewanDto.id` dan `HewanDto.harga` bertipe **`Int`**.
- [ ] Pastikan `ValidationFieldErrorDto` **tidak** membaca atau menyimpan `errors[].value` dan `HttpLoggingInterceptor` memanggil `redactHeader("Authorization")`.
- [ ] Pastikan `AuthInterceptor` mengirim format header persis `Authorization: Bearer <token>` (huruf `B` kapital).
- [ ] Pastikan `ApiErrorParser` mendukung pembacaan properti `message` sekaligus array `errors[].msg`.
- [ ] Pastikan respons HTTP `401` dan `403` pada `HewanRepository` otomatis menghapus sesi DataStore dan mengarahkan user kembali ke `LoginScreen`, sedangkan `401` pada `AuthRepository.login()` tetap ditampilkan sebagai pesan gagal login di `LoginScreen`.

### C. Fitur UI, Validasi & Sinkronisasi CRUDS (MVVM)
- [ ] Implementasikan validasi form Register (`username >= 3` karakter tanpa spasi, `email` valid, `password >= 8` karakter).
- [ ] Implementasikan validasi form Hewan (`nama` & `jenis` tidak kosong setelah `trim()`, `harga > 0`, `tanggal_lahir` `null` atau `YYYY-MM-DD` via `DatePicker`, `status` terbatas pada `"tersedia"` / `"terjual"`).
- [ ] Implementasikan fitur **Search** (`nama` / `jenis`) dan filter `status` secara reaktif menggunakan `StateFlow` `combine(...)` di `HewanListViewModel`.
- [ ] Verifikasi seluruh alur end-to-end: `Register` → `Login` → `Read List` → `Search` → `Create` → `Read Detail` → `Update` → `Delete` (dengan dialog konfirmasi) → `Logout`.
