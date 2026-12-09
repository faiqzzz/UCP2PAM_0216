# BACKEND AUDIT & ARCHITECTURE DOCUMENTATION — TERNAKKU (UCP 2 PAM 2026)

**Nama Proyek:** TernakKU — Sistem Manajemen Katalog & Penjualan Hewan Ternak
**Konteks Akademik:** Ujian Capaian Pembelajaran 2 (UCP 2) Pengembangan Aplikasi Mobile (PAM) 2026
**Repository Asal Backend:** `https://github.com/PascalPPshaa/ternak-be.git` (Commit HEAD: `bd82ae7`)
**Dokumentasi Postman:** `https://documenter.getpostman.com/view/41303003/2sBXqKnedr` (`COLLECTION OF TERNAK`, Published: `2026-04-30T21:10:12.000Z`)
**Tanggal Audit:** 7 Desember 2026

> **Keterangan Klasifikasi Informasi dalam Dokumen Ini:**
> - **[FAKTA]**: Terbukti secara langsung dari kode sumber `ternak-be`, dokumen PDF Ketentuan UCP 2 PAM 2026, atau payload JSON dokumentasi Postman.
> - **[ASUMSI]**: Interpretasi teknis yang masuk akal berdasarkan konvensi standar Express/Sequelize/Android karena tidak ditulis eksplisit di PDF/kode.
> - **[BELUM DIKETAHUI / PERLU VERIFIKASI]**: Hal yang memerlukan konfirmasi ke dosen/asisten pengampu atau pemeriksaan pada environment database saat runtime.

---

## 1. Project Overview

### 1.1 Latar Belakang & Tujuan Proyek
- **[FAKTA — PDF Hal. 1]** Proyek **TernakKU** bertujuan membangun ekosistem digitalisasi operasional manajemen peternakan yang mengintegrasikan **RESTful API berbasis Node.js/Express dan MySQL** dengan **Aplikasi Mobile Kotlin**.
- **[FAKTA — PDF Hal. 1]** Jalur komunikasi data wajib diamankan menggunakan protokol **JSON Web Token (JWT)**, di mana seluruh fungsionalitas **CRUDS** manajemen ternak hanya dapat dieksekusi oleh pengguna terautentikasi melalui middleware yang valid.
- **[FAKTA — PDF Hal. 1]** Sisi aplikasi mobile Kotlin wajib menerapkan arsitektur **Model-View-ViewModel (MVVM)** dan **Jetpack Navigation Compose**, sinkronisasi data yang presisi, serta penanganan error yang komprehensif.

### 1.2 Ringkasan Ketentuan Akademik, Git & Pelaksanaan Ujian
| Kategori | Ketentuan Resmi (Sumber: PDF Hal. 1–3) | Klasifikasi |
| :--- | :--- | :---: |
| **Jadwal Kelas B, E, C** | Durasi 1 minggu: **3 Desember 2026 – 9 Desember 2026 pukul 21:00 WIB** | [FAKTA] |
| **Jadwal Kelas A, D** | Durasi 1 minggu: **4 Desember 2026 – 10 Desember 2026 pukul 21:00 WIB** | [FAKTA] |
| **Toleransi Waktu** | Tidak ada toleransi waktu tambahan pengumpulan maupun keterlambatan masuk ruang ujian tanpa alasan valid | [FAKTA] |
| **Penggunaan AI** | Diperbolehkan dengan syarat **wajib melampirkan prompting dalam bentuk dokumen Word (`.docx`)** dan dikumpulkan di pengumpulan **MyKlass** | [FAKTA] |
| **Nama Repository** | `UCP2PAM_4NIMBELAKANG` dengan visibilitas **Public** di GitHub | [FAKTA] |
| **Struktur Branch** | Wajib terdapat 2 branch: `main` (source code Kotlin Mobile App) dan `backend` (source code RESTful Backend) | [FAKTA] |
| **Minimum Commit** | Branch `main`: **minimal 15 commit**; Branch `backend`: **minimal 1 commit** | [FAKTA] |
| **Persiapan Presentasi** | Project wajib sudah dalam keadaan **running** ketika memasuki ruang ujian (posisi di ruangan sudah ter-running) | [FAKTA] |
| **Alokasi Presentasi** | Total **20 menit**: **5 menit** demonstrasi project + **15 menit** tanya jawab | [FAKTA] |

---

## 2. Backend Architecture

### 2.1 Pola Arsitektur
- **[FAKTA]** Backend menerapkan pola **Layered MVC + Service Layer Architecture**:
  1. **Entry Point (`src/index.js`)**: Menginisialisasi aplikasi Express, middleware `express.json()`, endpoint `/health`, mounting router `/api/v1`, pemanggilan `connectDB()`, dan HTTP listener pada `process.env.PORT`.
  2. **Routing Layer (`src/routes/v1/*`)**: Memetakan URI endpoint ke middleware validasi/autentikasi dan controller.
  3. **Middleware & Validation Layer (`src/middlewares/*`, `src/validations/*`)**: Menangani verifikasi Bearer JWT (`auth.middleware.js`) dan validasi input berbasis `express-validator` (`validate.middleware.js`).
  4. **Controller Layer (`src/controllers/*`)**: Menerima objek `req` dan `res`, memanggil `Service`, serta menentukan HTTP Status Code dan format JSON response.
  5. **Service Layer (`src/services/*`)**: Menangani logika bisnis, hashing password (`bcrypt`), penandatanganan JWT (`jsonwebtoken`), dan transaksi database ACID (`db.sequelize.transaction()`).
  6. **Data Access / ORM Layer (`src/models/*`, `src/config/database.js`)**: Definisi skema model Sequelize (`Account`, `Hewan`) dan manajemen connection pool MySQL (`max: 5, min: 0, acquire: 30000, idle: 10000`).

```
Client (Android Kotlin)
   │  HTTP Request (JSON + Authorization: Bearer <token>)
   ▼
Express App (src/index.js) ──► GET /health ──► db.sequelize.authenticate()
   │
   ▼  /api/v1
Router v1 (src/routes/v1/index.js)
   ├──► /auth (auth.routes.js)
   │       ├── POST /register ──► authVal.register ──► validate ──► authController.register ──► AuthService.register
   │       └── POST /login    ────────────────────────────────────► authController.login    ──► AuthService.login
   │
   └──► /hewan (hewan.routes.js) ──► router.use(authMiddleware)
           ├── GET    /     ──► hewanController.getMany ──► HewanService.getAll
           ├── GET    /:id  ──► hewanController.getOne  ──► HewanService.getById
           ├── POST   /     ──► hewanController.create  ──► HewanService.create
           ├── PUT    /:id  ──► hewanController.update  ──► HewanService.update
           └── DELETE /:id  ──► hewanController.remove  ──► HewanService.delete
                                                                 │
                                                                 ▼
                                                      Sequelize ORM (MySQL: ternak)
```

### 2.2 Analisis Dependencies (`package.json`)
**[FAKTA — `package.json`]** Metadata proyek: `"name": "ternak-backend"`, `"version": "1.0.0"`, `"description": "Sistem Penjualan Hewan Ternak"`, `"main": "src/index.js"`.

| Package | Versi (`package.json`) | Kategori | Peran Aktual di Source Code |
| :--- | :--- | :---: | :--- |
| `express` | `^4.19.2` | Production | Framework HTTP server, routing, dan `express.json()` body parser |
| `sequelize` | `^6.37.8` | Production | ORM untuk definisi model, query, `sequelize.sync()`, dan transaksi ACID |
| `mysql2` | `^3.22.3` | Production | Driver MySQL low-level yang digunakan oleh Sequelize (`dialect: 'mysql'`) |
| `bcrypt` | `^5.1.1` | Production | Hashing password (`bcrypt.hash(pwd, 10)`) dan verifikasi (`bcrypt.compare`) |
| `jsonwebtoken` | `^9.0.2` | Production | Pembuatan token (`jwt.sign`) dan verifikasi token (`jwt.verify`) |
| `express-validator` | `^7.3.2` | Production | Validasi & sanitasi payload request (`auth.validation.js`, `hewan.validation.js`) |
| `dotenv` | `^16.4.5` | Production | Memuat konfigurasi dari file `.env` ke `process.env` |
| `nodemon` | `^3.1.0` | Development | Auto-restart server saat pengembangan (`npm run dev`) |

### 2.3 Konfigurasi Environment & Deployment
- **[FAKTA]** Konfigurasi environment disimpan secara lokal dalam file `.env` dan tidak disertakan dalam repository.
- **[FAKTA]** File `.gitignore` mengabaikan `.env`, `.env.*`, dan tetap mengizinkan `.env.example`.
- **[FAKTA]** File `.env.example` disediakan sebagai template konfigurasi tanpa kredensial aktual.
- **[FAKTA]** Variabel environment yang digunakan meliputi `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `DB_HOST`, `DB_PORT`, `PORT`, dan `JWT_SECRET`.
- **[FAKTA — `vercel.json`]** Terdapat file konfigurasi deployment serverless `@vercel/node` yang mengarahkan seluruh route `/(.*)` ke `src/index.js`. Namun:
  - **[FAKTA]** `src/index.js` tidak mengekspor `module.exports = app;` melainkan langsung memanggil `app.listen(PORT, ...)`.
  - **[BELUM DIKETAHUI / PERLU VERIFIKASI]** Tidak ada URL deployment cloud/Vercel aktif yang dicantumkan dalam dokumen acuan.
- **[FAKTA]** Tidak ada package `cors`, `helmet`, atau `morgan` di dalam `package.json`.

---

## 3. Folder Structure

**[FAKTA]** Struktur lengkap direktori dan berkas dalam repository `ternak-be` (di luar `.git/`):

```text
ternak-be/
├── .env                                    # Konfigurasi DB MySQL lokal, PORT=3000, dan JWT_SECRET
├── .gitignore                              # Mengabaikan /node_modules, .vercel, dan .env*.local
├── package.json                            # Definisi scripts (start, dev, test) & dependencies
├── package-lock.json                       # Lockfile versi pohon dependensi npm
├── vercel.json                             # Konfigurasi build @vercel/node
└── src/
    ├── index.js                            # Entry point Express, endpoint /health, mount /api/v1
    ├── config/
    │   └── database.js                     # Inisialisasi instance Sequelize (MySQL, pool, ssl: false)
    ├── controllers/
    │   ├── auth.controller.js              # Handler HTTP register (201/400) & login (200/401)
    │   └── hewan.controller.js             # Handler HTTP getMany, getOne, create, update, remove
    ├── middlewares/
    │   ├── auth.middleware.js              # Verifikasi header Authorization: Bearer <token> (401/403)
    │   └── validate.middleware.js          # Pengecekan validationResult(req) express-validator (400)
    ├── models/
    │   ├── index.js                        # Aggregator db.{sequelize, Account, Hewan} & connectDB()
    │   ├── Account.model.js                # Definisi model Sequelize 'Account' (UUID, username, password, email)
    │   └── Hewan.model.js                  # Definisi model Sequelize 'Hewan' (id, nama, jenis, tanggal_lahir, harga, status)
    ├── routes/
    │   └── v1/
    │       ├── index.js                    # Sub-router /auth dan /hewan
    │       ├── auth.routes.js              # Route POST /register (dengan validator) & POST /login
    │       └── hewan.routes.js             # Route CRUD /hewan (dengan router.use(authMiddleware))
    ├── services/
    │   ├── auth.service.js                 # Transaksi register (row lock + bcrypt) & login (bcrypt + JWT 1d)
    │   └── hewan.service.js                # Operasi CRUD Sequelize dengan transaksi database
    └── validations/
        ├── auth.validation.js              # Validator body register (username, email, password)
        └── hewan.validation.js             # Validator createHewan (TIDAK TERPASANG di hewan.routes.js / dead code)
```

> **[FAKTA — Status Lingkungan Lokal Saat Audit]** Folder `node_modules/` belum terinstal di direktori kerja lokal. Sesuai PDF Ketentuan B.8, `npm install` wajib dijalankan sebelum menyalakan server.

---

## 4. Database Schema

### 4.1 Mekanisme Sinkronisasi Skema
- **[FAKTA — `src/models/index.js` baris 10–20]** Saat server dijalankan, `connectDB()` memanggil `sequelize.authenticate()` lalu `sequelize.sync()` (tanpa `{ force: true }` atau `{ alter: true }`).
- **[FAKTA]** `sequelize.sync()` otomatis membuat tabel jika belum ada (`CREATE TABLE IF NOT EXISTS`), tetapi **tidak membuat database MySQL `ternak`**. Database `ternak` harus sudah dibuat lebih dulu di server MySQL lokal.
- **[FAKTA]** Karena `Account.model.js` dan `Hewan.model.js` tidak mengatur opsi `freezeTableName: true` maupun `tableName`, Sequelize menerapkan perilaku default:
  1. Nama model dipluralisasi secara otomatis di MySQL: `Account` → tabel **`Accounts`**, `Hewan` → tabel **`Hewans`**.
  2. `timestamps: true` aktif secara default, sehingga Sequelize otomatis menambahkan kolom **`createdAt`** dan **`updatedAt`** (`DATETIME NOT NULL`) pada kedua tabel.

### 4.2 Tabel `Accounts` (Model: `Account` — Merepresentasikan "Tabel User" di PDF)
**Sumber:** `src/models/Account.model.js`

| Nama Kolom | Tipe Data Sequelize | Tipe Data MySQL | Nullable | Key / Constraint | Default Value | Keterangan Teknis |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `DataTypes.UUID` | `CHAR(36)` | `NOT NULL` | `PRIMARY KEY` | `DataTypes.UUIDV4` | **[FAKTA]** UUID v4 digenerate oleh Sequelize (tipe `String` di JSON, bukan `Int`) |
| `username` | `DataTypes.STRING` | `VARCHAR(255)` | `NOT NULL` | `UNIQUE` | — | **[FAKTA]** Unik; divalidasi min. 3 karakter & tanpa spasi saat register |
| `password` | `DataTypes.STRING` | `VARCHAR(255)` | `NOT NULL` | — | — | **[FAKTA]** Menyimpan hash `bcrypt` (`saltRounds = 10`); dihapus dari response register |
| `email` | `DataTypes.STRING` | `VARCHAR(255)` | `NOT NULL` | `UNIQUE` | — | **[FAKTA]** Unik; digunakan sebagai kredensial utama saat `POST /auth/login` |
| `createdAt` | `DataTypes.DATE` | `DATETIME` | `NOT NULL` | — | Timestamp saat insert | **[FAKTA]** Otomatis dikelola Sequelize |
| `updatedAt` | `DataTypes.DATE` | `DATETIME` | `NOT NULL` | — | Timestamp saat update | **[FAKTA]** Otomatis dikelola Sequelize |

### 4.3 Tabel `Hewans` (Model: `Hewan` — Merepresentasikan "Tabel Katalog" di PDF)
**Sumber:** `src/models/Hewan.model.js`

| Nama Kolom | Tipe Data Sequelize | Tipe Data MySQL | Nullable | Key / Constraint | Default Value | Keterangan Teknis |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `DataTypes.INTEGER` | `INT` | `NOT NULL` | `PRIMARY KEY`, `AUTO_INCREMENT` | Auto-increment | **[FAKTA]** Bertipe `Integer` (berbeda dari `Account.id` yang bertipe UUID) |
| `nama` | `DataTypes.STRING` | `VARCHAR(255)` | `NOT NULL` | — | — | **[FAKTA]** Nama/identitas hewan ternak |
| `jenis` | `DataTypes.STRING` | `VARCHAR(255)` | `NOT NULL` | — | — | **[FAKTA]** Kategori/jenis hewan (contoh di Postman: `"Sapi"`, `"Kambing"`) |
| `tanggal_lahir` | `DataTypes.DATEONLY` | `DATE` | **`NULL`** (`allowNull: true`) | — | `NULL` | **[FAKTA]** Format string tanggal `"YYYY-MM-DD"` tanpa komponen waktu |
| `harga` | `DataTypes.INTEGER` | `INT` | `NOT NULL` | — | — | **[FAKTA]** Nilai bulat (signed 32-bit integer MySQL, maks `2.147.483.647`) |
| `status` | `DataTypes.ENUM('tersedia', 'terjual')` | `ENUM('tersedia', 'terjual')` | `NULL` | Enum constraint | `'tersedia'` | **[FAKTA]** Hanya menerima literal `'tersedia'` atau `'terjual'` |
| `createdAt` | `DataTypes.DATE` | `DATETIME` | `NOT NULL` | — | Timestamp saat insert | **[FAKTA]** Dipakai untuk pengurutan `ORDER BY createdAt DESC` pada `getAll()` |
| `updatedAt` | `DataTypes.DATE` | `DATETIME` | `NOT NULL` | — | Timestamp saat update | **[FAKTA]** Otomatis dikelola Sequelize |

### 4.4 Relasi Antar Tabel
- **[FAKTA — `src/models/index.js`]** **Tidak terdapat asosiasi/relasi** (`hasMany`, `belongsTo`, maupun kolom foreign key seperti `accountId`/`userId`) antara `Account` dan `Hewan`.
- **[FAKTA]** Implikasinya, seluruh data pada tabel `Hewans` bersifat **katalog bersama (shared global catalog)**: setiap pengguna yang memiliki JWT valid dapat melihat, menambah, mengubah, dan menghapus seluruh data hewan di sistem.

---

## 5. API Endpoint Mapping

### 5.1 Daftar Seluruh Endpoint Aktual di Source Code
**Base URL Lokal:** `http://localhost:3000`

| No | HTTP Method | Endpoint Path | Auth Middleware | Input Validation Middleware | Controller → Service | Success Code | Terdokumentasi di Postman? |
| :-: | :---: | :--- | :---: | :---: | :--- | :---: | :---: |
| 1 | `GET` | `/health` | Tidak | Tidak ada | Inline di `src/index.js` → `db.sequelize.authenticate()` | `200 OK` | **Tidak** [FAKTA] |
| 2 | `POST` | `/api/v1/auth/register` | Tidak | **Ya** (`authVal.register` + `validate`) | `authController.register` → `AuthService.register` | `201 Created` | **Ya** [FAKTA] |
| 3 | `POST` | `/api/v1/auth/login` | Tidak | Tidak ada | `authController.login` → `AuthService.login` | `200 OK` | **Ya** [FAKTA] |
| 4 | `GET` | `/api/v1/hewan` | **Ya (`Bearer`)** | Tidak ada | `hewanController.getMany` → `HewanService.getAll` | `200 OK` | **Ya** *(URL request typo di Postman)* [FAKTA] |
| 5 | `GET` | `/api/v1/hewan/:id` | **Ya (`Bearer`)** | Tidak ada | `hewanController.getOne` → `HewanService.getById` | `200 OK` | **Ya** [FAKTA] |
| 6 | `POST` | `/api/v1/hewan` | **Ya (`Bearer`)** | **Tidak terpasang** *(dead code)* | `hewanController.create` → `HewanService.create` | `201 Created` | **Ya** [FAKTA] |
| 7 | `PUT` | `/api/v1/hewan/:id` | **Ya (`Bearer`)** | Tidak ada | `hewanController.update` → `HewanService.update` | `200 OK` | **Ya** [FAKTA] |
| 8 | `DELETE` | `/api/v1/hewan/:id` | **Ya (`Bearer`)** | Tidak ada | `hewanController.remove` → `HewanService.delete` | `200 OK` | **Ya** [FAKTA] |

### 5.2 Spesifikasi Header & Parameter
| Komponen | Ketentuan di Source Code | Klasifikasi |
| :--- | :--- | :---: |
| `Content-Type` | Wajib `application/json` pada request yang mengirim body (`POST`, `PUT`) karena Express hanya memasang `app.use(express.json())` (tanpa `express.urlencoded()`) | [FAKTA] |
| `Authorization` | Wajib `Bearer <jwt_token>` (spasi tunggal setelah kata `Bearer`, case-sensitive karena `authHeader.startsWith('Bearer ')`) untuk semua route `/api/v1/hewan*` | [FAKTA] |
| Path Parameter `:id` | Bertipe `Integer` (contoh: `/api/v1/hewan/1`), dibaca melalui `req.params.id` dan diteruskan ke `Hewan.findByPk(id)` | [FAKTA] |
| Query Parameters | **Tidak ada** query parameter (`?page=`, `?limit=`, `?search=`, `?status=`) yang dibaca di seluruh controller/service | [FAKTA] |

---

## 6. Authentication Flow

**[FAKTA]** Alur autentikasi pengguna dikelola oleh `auth.routes.js`, `auth.validation.js`, `auth.controller.js`, dan `auth.service.js`:

### 6.1 Alur Registrasi (`POST /api/v1/auth/register`)
1. **Validasi & Sanitasi Input (`auth.validation.js` + `validate.middleware.js`)**:
   - `username`: `.trim()`, `.notEmpty()` (*"Username wajib diisi"*), `.isLength({ min: 3 })` (*"Username minimal 3 karakter"*), serta custom regex `/\s/` (*"Username tidak boleh mengandung spasi"*).
   - `email`: `.isEmail()` (*"Format email salah"*) dilanjutkan sanitasi mutasi **`.normalizeEmail()`**.
   - `password`: `.isLength({ min: 8 })` (*"Password minimal 8 karakter"*).
   - Jika terdapat minimal satu pelanggaran, `validate.middleware.js` langsung menghentikan request dengan HTTP `400 Bad Request` dan body `{ "success": false, "errors": [...] }`.
2. **Transaksi & Pengecekan Duplikasi (`AuthService.register`)**:
   - Membuka transaksi database `const t = await db.sequelize.transaction()`.
   - Menjalankan query `db.Account.findOne` dengan kondisi `Op.or` (`email` atau `username`) beserta **`lock: true`** (`SELECT ... FOR UPDATE`) di dalam transaksi untuk mencegah *race condition*.
   - Jika `email` sudah terdaftar → melempar `Error('Email sudah digunakan')` → `rollback()` → HTTP `400`.
   - Jika `username` sudah terdaftar → melempar `Error('Username sudah digunakan')` → `rollback()` → HTTP `400`.
3. **Hashing & Penyimpanan**:
   - Password di-hash menggunakan `bcrypt.hash(data.password, 10)` (10 salt rounds).
   - Record disimpan ke tabel `Accounts`, transaksi di-`commit()`.
   - Objek Sequelize diubah ke JSON (`user.toJSON()`), properti `password` dihapus (`delete userJson.password`), lalu dikembalikan dengan HTTP `201 Created`.

### 6.2 Alur Login & Penerbitan JWT (`POST /api/v1/auth/login`)
1. **Ekstraksi Kredensial (`auth.controller.js`)**:
   - Mengambil `{ email, password } = req.body` (tanpa middleware `express-validator`).
   - **Penting [FAKTA]**: Login hanya menggunakan **`email` dan `password`**, tidak bisa login menggunakan `username`.
2. **Verifikasi Kredensial (`AuthService.login`)**:
   - Mencari akun via `db.Account.findOne({ where: { email } })`. Jika tidak ada → `throw new Error('User tidak ditemukan')` → HTTP `401`.
   - Membandingkan plaintext password dengan hash di DB via `bcrypt.compare(password, user.password)`. Jika `false` → `throw new Error('Password salah')` → HTTP `401`.
3. **Pembuatan Token JWT**:
   - Menandatangani JWT menggunakan `jwt.sign`:
     - **Payload**: `{ id: user.id, username: user.username }`
     - **Secret**: `process.env.JWT_SECRET` (disimpan sebagai variabel environment lokal dan tidak dicantumkan dalam dokumentasi)
     - **Algoritma**: `HS256` (default `jsonwebtoken`)
     - **Masa Berlaku (`expiresIn`)**: **`'1d'` (24 jam / 86.400 detik)**
   - Mengembalikan HTTP `200 OK` berisi `{ message: 'Login Berhasil', token, user: { id, username } }`.

---

## 7. Authorization Flow

**[FAKTA]** Layer kedua keamanan (*Authorization*) diimplementasikan pada `src/middlewares/auth.middleware.js` dan dipasang pada level router di `src/routes/v1/hewan.routes.js` (`router.use(authMiddleware)`).

### 7.1 Urutan Eksekusi `authMiddleware`
1. Membaca header `const authHeader = req.headers.authorization;`.
2. Memeriksa keberadaan header dan prefix:
   ```javascript
   if (!authHeader || !authHeader.startsWith('Bearer ')) {
     return res.status(401).json({ message: 'Akses ditolak, token tidak ada' });
   }
   ```
3. Mengekstrak string token dengan `const token = authHeader.split(' ')[1];`.
4. Memverifikasi keaslian signature dan klaim waktu kedaluwarsa (`exp`) menggunakan `jwt.verify(token, process.env.JWT_SECRET)`:
   - **Jika Valid**: Menyimpan hasil decode (`{ id, username, iat, exp }`) ke `req.user = decoded;` dan memanggil `next()` menuju controller `hewan`.
   - **Jika Gagal** (token rusak, secret tidak cocok, atau sudah lewat 24 jam): Masuk ke blok `catch (error)` dan mengembalikan HTTP **`403 Forbidden`**:
     ```json
     { "message": "Token tidak valid atau kadaluarsa" }
     ```

### 7.2 Karakteristik & Batasan Otorisasi Aktual
- **[FAKTA]** `req.user` yang sudah diisi oleh `authMiddleware` **tidak pernah dibaca** oleh `hewan.controller.js` maupun `hewan.service.js`.
- **[FAKTA]** Tidak ada pembatasan berbasis peran (*Role-Based Access Control* / RBAC) maupun pembatasan kepemilikan resource (*Resource Ownership*). Otorisasi bersifat **Binary Authenticated Access**: semua user yang memiliki Bearer token aktif memiliki hak penuh atas seluruh endpoint `/api/v1/hewan`.
- **[FAKTA]** Tidak ada mekanisme pencabutan token di sisi server (*token blacklist/revocation*) maupun endpoint logout/refresh token.

---

## 8. CRUDS Functionality

Pemetaan rinci persyaratan **CRUDS** (Create, Read, Update, Delete, Search) dari PDF terhadap implementasi aktual di `hewan.routes.js`, `hewan.controller.js`, dan `hewan.service.js`:

| Huruf | Operasi | Status Backend | Implementasi Aktual di Backend | Penanganan di Aplikasi Android |
| :---: | :--- | :---: | :--- | :--- |
| **C** | **Create** | **Tersedia** [FAKTA] | `POST /api/v1/hewan` → `HewanService.create(payload)` menjalankan `db.Hewan.create(payload, { transaction: t })` lalu `t.commit()`. | Form tambah hewan mengirim JSON `{ nama, jenis, tanggal_lahir, harga, status }`. |
| **R** | **Read (All)** | **Tersedia** [FAKTA] | `GET /api/v1/hewan` → `HewanService.getAll()` menjalankan `db.Hewan.findAll({ order: [['createdAt', 'DESC']] })` (terbaru di urutan pertama). | Ditampilkan pada halaman utama katalog (`LazyColumn`) & disinkronkan setelah mutasi data. |
| **R** | **Read (One)** | **Tersedia** [FAKTA] | `GET /api/v1/hewan/:id` → `HewanService.getById(id)` menjalankan `db.Hewan.findByPk(id)`. Melempar `'Hewan tidak ditemukan'` (`404`) jika `null`. | Dipanggil saat membuka halaman Detail Hewan atau memuat data awal form Edit Hewan. |
| **U** | **Update** | **Tersedia** [FAKTA] | `PUT /api/v1/hewan/:id` → `HewanService.update(id, payload)` membuka transaksi, memanggil `this.getById(id, t)`, lalu `hewan.update(payload, { transaction: t })` dan `t.commit()`. | Form edit hewan mengirim perubahan data (termasuk perubahan status `'tersedia'` ↔ `'terjual'`). |
| **D** | **Delete** | **Tersedia** [FAKTA] | `DELETE /api/v1/hewan/:id` → `HewanService.delete(id)` membuka transaksi, memanggil `this.getById(id, t)`, lalu `hewan.destroy({ transaction: t })` (hard delete permanen). | Tombol hapus dengan dialog konfirmasi; menghapus item dari state list UI setelah `200 OK`. |
| **S** | **Search** | **TIDAK ADA di Backend** [FAKTA] | Tidak ada endpoint pencarian khusus dan `HewanService.getAll()` tidak membaca parameter `req.query` sama sekali. | **[WAJIB DI ANDROID]** Implementasikan fitur Search/Filter secara reaktif di `ViewModel` Kotlin (`StateFlow`) di atas koleksi data hasil `GET /api/v1/hewan` (berdasarkan `nama`, `jenis`, atau `status`). |

---

## 9. Request & Response Examples

Seluruh contoh JSON di bawah ini dikutip **secara akurat** dari dokumentasi Postman `COLLECTION OF TERNAK` (`2sBXqKnedr`) dan diverifikasi terhadap kode sumber `src/controllers/*`.

### 9.1 `GET /health` *(Sumber: `src/index.js` baris 8–26)*
**Response Sukses (`200 OK`):**
```json
{
  "status": "UP",
  "message": "Server and Database are running smoothly",
  "timestamp": "2026-12-07T13:30:00.000Z",
  "database": "Connected"
}
```

### 9.2 `POST /api/v1/auth/register` *(Sumber: Postman `REGISTER REQUEST`)*
**Headers:**
```http
Content-Type: application/json
```
**Request Body:**
```json
{
  "username": "ab.raaa",
  "email": "abrayudhistira59@gmail.com",
  "password": "12345678"
}
```
**Response Sukses (`201 Created`):**
```json
{
  "message": "Registrasi Berhasil",
  "data": {
    "id": "2e823099-1f40-42e0-854d-23a4c85af295",
    "username": "ab.raaa",
    "email": "abrayudhistira59@gmail.com",
    "updatedAt": "2026-04-30T17:07:12.013Z",
    "createdAt": "2026-04-30T17:07:12.013Z"
  }
}
```

### 9.3 `POST /api/v1/auth/login` *(Sumber: Postman `LOGIN REQUEST`)*
**Headers:**
```http
Content-Type: application/json
```
**Request Body:**
```json
{
  "email": "abrayudhistira59@gmail.com",
  "password": "12345678"
}
```
**Response Sukses (`200 OK`):**
```json
{
  "message": "Login Berhasil",
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpZCI6ImZjZTU2YWRhLTA4YzYtNGY1Ni1hODFiLTkyMmMyM2IzNjVkYyIsInVzZXJuYW1lIjoiQWJyYSBZdWRoaXN0aXJhIFJhY2htYWRpIiwiaWF0IjoxNzc3NTY2NTg1LCJleHAiOjE3Nzc2NTI5ODV9.XR05Le6WzCIrOZ6RFfaZArJCxkiHcGKBST-eXZxqpw8",
  "user": {
    "id": "fce56ada-08c6-4f56-a81b-922c23b365dc",
    "username": "Abra Yudhistira Rachmadi"
  }
}
```

### 9.4 `GET /api/v1/hewan` *(Sumber: Postman `HEWAN GET ALL RESPONSE` & `hewan.routes.js`)*
**Headers:**
```http
Authorization: Bearer <token>
```
**Request Body:** *(Kosong — jangan kirim body pada method GET)*
**Response Sukses (`200 OK`):**
```json
{
  "success": true,
  "message": "Data berhasil diambil!",
  "data": [
    {
      "id": 3,
      "nama": "Kambing Anubis",
      "jenis": "Kambing",
      "tanggal_lahir": "2023-05-20",
      "harga": 45000000,
      "status": "tersedia",
      "createdAt": "2026-04-30T16:52:05.000Z",
      "updatedAt": "2026-04-30T16:52:05.000Z"
    },
    {
      "id": 2,
      "nama": "Sapi Limo1234",
      "jenis": "Sapi",
      "tanggal_lahir": "2023-05-20",
      "harga": 25000000,
      "status": "tersedia",
      "createdAt": "2026-04-30T16:45:18.000Z",
      "updatedAt": "2026-04-30T16:46:29.000Z"
    },
    {
      "id": 1,
      "nama": "Sapi Limousinku",
      "jenis": "Sapi",
      "tanggal_lahir": "2023-05-20",
      "harga": 25000000,
      "status": "tersedia",
      "createdAt": "2026-04-30T16:43:55.000Z",
      "updatedAt": "2026-04-30T16:47:04.000Z"
    }
  ]
}
```

### 9.5 `GET /api/v1/hewan/:id` *(Sumber: Postman `HEWAN GET BY ID RESPONSE`)*
**Headers:**
```http
Authorization: Bearer <token>
```
**Response Sukses (`200 OK`):**
```json
{
  "success": true,
  "message": "Data berhasil diambil!",
  "data": {
    "id": 1,
    "nama": "Sapi Limousinku",
    "jenis": "Sapi",
    "tanggal_lahir": "2023-05-20",
    "harga": 25000000,
    "status": "tersedia",
    "createdAt": "2026-04-30T16:43:55.000Z",
    "updatedAt": "2026-04-30T16:47:04.000Z"
  }
}
```

### 9.6 `POST /api/v1/hewan` *(Sumber: Postman `HEWAN POST REQUEST` & `RESPONSE`)*
**Headers:**
```http
Authorization: Bearer <token>
Content-Type: application/json
```
**Request Body:**
```json
{
  "nama": "Kambing Anubis",
  "jenis": "Kambing",
  "tanggal_lahir": "2023-05-20",
  "harga": 45000000,
  "status": "tersedia"
}
```
**Response Sukses (`201 Created`):**
```json
{
  "success": true,
  "message": "Data berhasil ditambahkan!",
  "data": {
    "id": 3,
    "nama": "Kambing Anubis",
    "jenis": "Kambing",
    "tanggal_lahir": "2023-05-20",
    "harga": 45000000,
    "status": "tersedia",
    "updatedAt": "2026-04-30T16:52:05.889Z",
    "createdAt": "2026-04-30T16:52:05.889Z"
  }
}
```

### 9.7 `PUT /api/v1/hewan/:id` *(Sumber: Postman `HEWAN PUT REQUEST` & `hewan.controller.js`)*
**Headers:**
```http
Authorization: Bearer <token>
Content-Type: application/json
```
**Request Body:**
```json
{
  "nama": "Sapi Limo1234",
  "jenis": "Sapi",
  "tanggal_lahir": "2023-05-20",
  "harga": 25000000,
  "status": "tersedia"
}
```
**Response Sukses (`200 OK`):**
```json
{
  "success": true,
  "message": "Update berhasil",
  "data": {
    "id": 1,
    "nama": "Sapi Limo1234",
    "jenis": "Sapi",
    "tanggal_lahir": "2023-05-20",
    "harga": 25000000,
    "status": "tersedia",
    "createdAt": "2026-04-30T16:43:55.000Z",
    "updatedAt": "2026-04-30T16:47:04.400Z"
  }
}
```
*(Catatan [FAKTA]: Pada contoh tersimpan di Postman, `response.body` menampilkan `"nama": "Sapi Limousinku"` karena penulis dokumentasi mengedit teks request body menjadi `"Sapi Limo1234"` setelah menyimpan contoh response. Berdasarkan `hewan.service.js` baris 34–37, `updatedHewan` selalu mengembalikan nilai terbaru hasil update).*

### 9.8 `DELETE /api/v1/hewan/:id` *(Sumber: Postman `HEWAN DELETE RESPONSE`)*
**Headers:**
```http
Authorization: Bearer <token>
```
**Request Body:** *(Kosong — jangan kirim body pada method DELETE)*
**Response Sukses (`200 OK`):**
```json
{
  "success": true,
  "message": "Data hewan berhasil dihapus"
}
```

---

## 10. Error Handling

**[FAKTA]** Backend **tidak memiliki global error-handling middleware** (`app.use((err, req, res, next) => ...)`). Setiap error ditangkap secara lokal di masing-masing middleware atau blok `try/catch` controller, menghasilkan **3 skema JSON error yang berbeda**:

### 10.1 Matriks Seluruh Error Response Backend

| Sumber / Endpoint | Kondisi Pemicu | HTTP Status | Struktur JSON Aktual |
| :--- | :--- | :---: | :--- |
| `validate.middleware.js` (`POST /auth/register`) | Input `username`, `email`, atau `password` gagal validasi `express-validator` | `400` | `{ "success": false, "errors": [ { "type": "field", "value": "...", "msg": "...", "path": "...", "location": "body" } ] }` |
| `auth.controller.js` (`POST /auth/register`) | Email atau username sudah dipakai (`AuthService.register`) | `400` | `{ "message": "Email sudah digunakan" }` atau `{ "message": "Username sudah digunakan" }` |
| `auth.controller.js` (`POST /auth/login`) | Email tidak terdaftar di `Accounts` | `401` | `{ "message": "User tidak ditemukan" }` |
| `auth.controller.js` (`POST /auth/login`) | Password tidak cocok (`bcrypt.compare` false) | `401` | `{ "message": "Password salah" }` |
| `auth.controller.js` (`POST /auth/login`) | Body `email` atau `password` tidak dikirim (`undefined`) | `401` | `{ "message": "WHERE parameter \"email\" has invalid \"undefined\" value" }` *(atau error `data and hash arguments required` dari bcrypt)* |
| `auth.middleware.js` (`/api/v1/hewan*`) | Header `Authorization` kosong atau tanpa prefix `'Bearer '` | `401` | `{ "message": "Akses ditolak, token tidak ada" }` |
| `auth.middleware.js` (`/api/v1/hewan*`) | Token JWT rusak, salah secret, atau kedaluwarsa (>24 jam) | `403` | `{ "message": "Token tidak valid atau kadaluarsa" }` |
| `hewan.controller.js` (`GET /hewan`) | Kegagalan koneksi/query database saat mengambil semua data | `500` | `{ "success": false, "message": "<pesan error Sequelize>" }` |
| `hewan.controller.js` (`GET /hewan/:id`) | ID hewan tidak ditemukan di database | `404` | `{ "success": false, "message": "Hewan tidak ditemukan" }` |
| `hewan.controller.js` (`POST /hewan`) | Kolom `NOT NULL` (`nama`, `jenis`, `harga`) tidak diisi atau tipe salah / `status` di luar ENUM | `400` | `{ "success": false, "message": "notNull Violation: Hewan.nama cannot be null" }` *(atau error MySQL terkait)* |
| `hewan.controller.js` (`PUT /hewan/:id`) | **ID hewan tidak ditemukan** atau kegagalan update DB | **`400`** | `{ "success": false, "message": "Hewan tidak ditemukan" }` *(Perhatikan: mereturn `400`, bukan `404`!)* |
| `hewan.controller.js` (`DELETE /hewan/:id`) | **ID hewan tidak ditemukan** atau kegagalan delete DB | **`400`** | `{ "success": false, "message": "Hewan tidak ditemukan" }` *(Perhatikan: mereturn `400`, bukan `404`!)* |
| `src/index.js` (`GET /health`) | Koneksi MySQL terputus / mati | `503` | `{ "status": "DOWN", "message": "Database connection failed", "timestamp": "...", "error": "..." }` |
| Express Default (`/*`) | Mengakses URL endpoint yang tidak terdaftar | `404` | HTML Default Express: `<!DOCTYPE html>...Cannot GET /...` **(Bukan JSON!)** |
| Express `express.json()` | Mengirim syntax JSON yang malformed/rusak | `400` | HTML Default `body-parser` (`SyntaxError`) **(Bukan JSON!)** |

---

## 11. Requirements Gap Analysis berdasarkan PDF UCP

Perbandingan objektif antara persyaratan di **PDF Ketentuan UCP 2 PAM 2026** dengan implementasi aktual di repository `ternak-be`:

| No | Persyaratan PDF UCP 2 | Fakta di Repository `ternak-be` | Status Gap | Penjelasan & Rekomendasi Mitigasi |
| :-: | :--- | :--- | :---: | :--- |
| 1 | Integrasi RESTful API berbasis Node.js/Express dan MySQL | Express `4.19.2` + Sequelize `6.37.8` + `mysql2` `3.22.3` terkonfigurasi ke DB `ternak` | **Sesuai** | Stack teknologi 100% sesuai spesifikasi soal. |
| 2 | Keamanan jalur komunikasi menggunakan JSON Web Token (JWT) & middleware valid pada CRUDS | `jsonwebtoken` (`HS256`, expiry `1d`) & `router.use(authMiddleware)` memproteksi seluruh route `/api/v1/hewan` | **Sesuai** | Seluruh endpoint katalog ternak tidak dapat diakses tanpa Bearer JWT yang valid. |
| 3 | Fitur Login dengan 2 layer keamanan (*authentication* dan *authorization*) | Layer 1 (`POST /auth/login`): autentikasi email + password (`bcrypt`). Layer 2 (`authMiddleware`): otorisasi akses route via Bearer token | **Sesuai** *(dengan catatan)* | Tidak terdapat RBAC (role admin/user) atau kepemilikan baris data; dalam konteks soal ini, 2 layer terpenuhi oleh pemisahan *Authentication* dan *Token Authorization Middleware*. |
| 4 | Fitur Registrasi Pengguna | Tersedia `POST /api/v1/auth/register` di backend & Postman, namun di PDF bagian *Essentials Feature* hanya tertulis `1. Login` | **Perlu verifikasi** | Sediakan halaman **Register** di aplikasi Android agar pembuatan akun uji saat presentasi dapat dilakukan langsung dari aplikasi tanpa manipulasi SQL manual. |
| 5 | Fungsionalitas **CRUDS** pada manajemen ternak (huruf **S = Search**) | Backend hanya mengimplementasikan **CRUD** (`create`, `getAll`, `getById`, `update`, `delete`). Tidak ada endpoint atau query filter pencarian | **Belum ditemukan** *(di Backend)* | Jangan berasumsi ada `?search=` di backend. Implementasikan fitur **Search** (pencarian `nama`/`jenis` & filter `status`) secara *client-side* di dalam **Kotlin ViewModel** atas data `GET /api/v1/hewan`. |
| 6 | Database memiliki 2 tabel utama: **Tabel User** & **Tabel Katalog** (Ketentuan B.9 merujuk ke model Sequelize) | Model diberi nama `Account` (tabel MySQL: `Accounts`) dan `Hewan` (tabel MySQL: `Hewans`) | **Sesuai** *(mengacu B.9)* | Ketentuan B.9 secara tegas menyatakan struktur database mengacu pada model Sequelize. |
| 7 | Penanganan error yang komprehensif pada sisi backend | `hewan.validation.js` tidak dipasang di `hewan.routes.js`; `/auth/login` tanpa validator input; `PUT`/`DELETE` not-found mereturn `400` bukan `404`; envelope JSON tidak konsisten antara `/auth` dan `/hewan` | **Tidak sesuai** *(sebagian)* | Di sisi Android: buat **Unified Error Parser** yang mampu membaca `{ message }` maupun `{ errors: [{ msg }] }`, serta terapkan validasi input form secara ketat sebelum mengirim request ke backend. |
| 8 | Konsistensi pemrosesan email antara Register dan Login | Register memanggil `.normalizeEmail()` (menghapus titik pada alamat `@gmail.com`), sedangkan Login tidak memanggil `.normalizeEmail()` | **Tidak sesuai** | Bug potensial pada akun Gmail yang mengandung titik (mis. `nama.user@gmail.com`). Gunakan email tanpa titik sebelum `@` saat demo, atau konfirmasi ke dosen apakah boleh menyamakan perilaku email di branch `backend`. |
| 9 | Import dependencies sebelum menjalankan Backend API (Ketentuan B.8) | Direktori `node_modules` belum ada di repository lokal | **Belum ditemukan** | Wajib mengeksekusi `npm install` terlebih dahulu sebelum menjalankan server. |
| 10 | Struktur GitHub: repo publik `UCP2PAM_4NIMBELAKANG` dengan branch `main` (≥15 commit) & `backend` (≥1 commit) | Remote origin lokal masih menunjuk ke `https://github.com/PascalPPshaa/ternak-be.git` dengan 1 branch `main` | **Belum ditemukan** | Wajib membuat repository GitHub baru sesuai format NIM dan mendorong kode backend ke branch `backend` serta aplikasi Kotlin ke branch `main`. |

---

## 12. Android Integration Requirements

Spesifikasi teknis wajib saat membangun aplikasi **Kotlin Android (MVVM + Navigation Compose)** agar selaras penuh dengan implementasi aktual backend:

### 12.1 Konfigurasi Jaringan & Manifest
1. **Base URL**:
   - **Android Emulator**: `http://10.0.2.2:3000/api/v1/` *(wajib diakhiri trailing slash `/` untuk Retrofit)*.
   - **Perangkat Fisik (Wi-Fi/Hotspot LAN)**: `http://<IP_LAN_LAPTOP>:3000/api/v1/`.
2. **Cleartext HTTP**: Tambahkan `android:usesCleartextTraffic="true"` pada `<application>` di `AndroidManifest.xml` serta izin `<uses-permission android:name="android.permission.INTERNET" />`.

### 12.2 Pemetaan Tipe Data Kotlin DTO (Kritis!)
Jangan menyamakan tipe `id` antara User dan Hewan, serta pisahkan wrapper response `Auth` dan `Hewan`:

```kotlin
// 1. User / Account DTO (Perhatikan: id adalah String UUID, BUKAN Int!)
data class UserDto(
    val id: String,
    val username: String,
    val email: String? = null // Login response hanya mengirim id & username, tanpa email
)

// 2. Auth Responses (TIDAK memiliki field 'success', dan Login menaruh token di root)
data class LoginRequest(val email: String, val password: String)
data class LoginResponse(val message: String, val token: String, val user: UserDto)

data class RegisterRequest(val username: String, val email: String, val password: String)
data class RegisterResponse(val message: String, val data: UserDto)

// 3. Hewan DTO (Perhatikan: id dan harga adalah Int; tanggal_lahir nullable String "YYYY-MM-DD")
data class HewanDto(
    val id: Int,
    val nama: String,
    val jenis: String,
    val tanggal_lahir: String?, // Nullable di Sequelize model (YYYY-MM-DD)
    val harga: Int,             // Signed 32-bit Int (maks 2_147_483_647)
    val status: String,         // Hanya "tersedia" atau "terjual"
    val createdAt: String? = null,
    val updatedAt: String? = null
)

data class HewanRequest(
    val nama: String,
    val jenis: String,
    val tanggal_lahir: String?,
    val harga: Int,
    val status: String = "tersedia"
)

// 4. Generic Envelope khusus endpoint /api/v1/hewan/*
data class HewanApiResponse<T>(
    val success: Boolean,
    val message: String,
    val data: T? = null // Null pada endpoint DELETE
)

// 5. Unified Error DTO untuk mem-parsing seluruh variasi error 400/401/403/404/500
data class ExpressValidationErrorItem(val msg: String, val path: String? = null)
data class ErrorResponseDto(
    val success: Boolean? = null,
    val message: String? = null,
    val errors: List<ExpressValidationErrorItem>? = null
)
```

### 12.3 Kontrak Retrofit Interface (Abaikan Bug Dokumentasi Postman)
- Gunakan `@GET("hewan")` untuk mengambil seluruh daftar hewan (**jangan** `@GET("hewan/1")` seperti typo URL request di Postman).
- **Jangan** memasang parameter `@Body` pada `@GET("hewan")`, `@GET("hewan/{id}")`, maupun `@DELETE("hewan/{id}")` (abaikan sisa raw body pada contoh Postman karena Retrofit akan melempar `IllegalArgumentException`).

### 12.4 Manajemen Token, Interceptor & Session Expiry
- Gunakan **Jetpack DataStore Preferences** untuk menyimpan JWT `token` dan `username` secara persisten.
- Buat **OkHttp Interceptor** yang menyisipkan header `Authorization: Bearer $token` secara otomatis.
- Jika pemanggilan API `/hewan` menghasilkan HTTP **`401`** atau **`403`**, Repository/ViewModel harus menghapus token dari DataStore dan mengarahkan `NavController` kembali ke `Login` dengan `popUpTo(0) { inclusive = true }`.

### 12.5 Implementasi Search ("S" pada CRUDS) & Validasi Client-Side di MVVM
- **Search & Filter di `HomeViewModel`**: Simpan daftar asli dari `GET /api/v1/hewan` dalam `MutableStateFlow`, lalu kombinasikan (`combine`) dengan `searchQuery` (pencarian case-insensitive pada `nama` dan `jenis`) serta filter `status` (`Semua`, `tersedia`, `terjual`).
- **Validasi Form di `InsertViewModel` & `UpdateViewModel`**:
  - `nama`: tidak boleh kosong.
  - `jenis`: tidak boleh kosong.
  - `harga`: wajib angka bulat positif `> 0` dan `<= 2_147_483_647` (`Int.MAX_VALUE`).
  - `tanggal_lahir`: dipilih melalui `DatePickerDialog` dan diformat menjadi `YYYY-MM-DD` (atau `null` jika dikosongkan).
  - `status`: dipilih melalui komponen pilihan terbatas (`"tersedia"` atau `"terjual"`), jangan menggunakan `TextField` bebas agar tidak melanggar constraint `ENUM` MySQL.

---

## 13. Potential Issues

Daftar risiko dan jebakan teknis (*pitfalls*) yang ditemukan selama audit beserta langkah pencegahannya:

1. **Bug Asimetri `.normalizeEmail()` pada Akun Gmail (`auth.validation.js` vs `auth.routes.js`) [FAKTA]**
   - *Masalah*: Saat registrasi dengan `budi.ternak@gmail.com`, `express-validator` mengubah dan menyimpannya ke MySQL menjadi `buditernak@gmail.com`. Saat pengguna login mengetik `budi.ternak@gmail.com`, endpoint `/login` mencari string `budi.ternak@gmail.com` apa adanya dan gagal dengan `401 User tidak ditemukan`.
   - *Mitigasi*: Gunakan alamat email tanpa tanda titik pada bagian lokal sebelum `@gmail.com` (atau gunakan domain non-Gmail seperti `@ternakku.id` / `@mail.com`) saat pengujian dan demonstrasi ujian.
2. **Overflow Tipe Data `harga` (`DataTypes.INTEGER`) [FAKTA]**
   - *Masalah*: Kolom `harga` di MySQL bertipe `INT` (maksimum `2.147.483.647`, sekitar Rp 2,14 Miliar). Jika pengguna memasukkan angka lebih besar (misal Rp 3.000.000.000) atau mengirim tipe `Long` melampaui batas `Int`, MySQL akan menolak atau memotong nilai (`Out of range value for column 'harga'`).
   - *Mitigasi*: Batasi panjang input `harga` di TextField Android (maksimal 9 digit / `toIntOrNull()`) dan tampilkan pesan validasi ramah pengguna.
3. **Validator `hewan.validation.js` Tidak Aktif (*Dead Code*) [FAKTA]**
   - *Masalah*: Mengirim `"nama": ""` (string kosong) atau `"harga": -5000` pada `POST /api/v1/hewan` **akan lolos masuk ke database** karena `allowNull: false` di Sequelize masih mengizinkan string kosong `""` dan integer negatif `-5000`, sedangkan `hewan.validation.js` tidak pernah dipasang di `hewan.routes.js`.
   - *Mitigasi*: Wajib cegah string kosong dan harga `<= 0` di lapisan ViewModel Android sebelum memanggil repository.
4. **Sanitasi `.escape()` Jika `hewan.validation.js` Diaktifkan di Kemudian Hari [FAKTA]**
   - *Catatan*: Di dalam `hewan.validation.js` baris 4–5 terdapat `.escape()`, yang akan mengubah karakter seperti `&`, `'`, `"`, `/` menjadi entitas HTML (`&amp;`, `&#x27;`). Saat ini file tersebut tidak aktif, sehingga karakter disimpan normal apa adanya.
5. **Typo Dokumentasi Postman pada `GET ALL HEWAN` [FAKTA]**
   - *Masalah*: Link Postman di PDF (`#e7f7849c-8e45-4b6d-ad8c-9aefb64638c1`) mengarah tepat ke item `HEWAN GET ALL REQUEST` yang URL request-nya tertulis `http://localhost:3000/api/v1/hewan/1`. Jika diikuti mentah-mentah di Retrofit, endpoint tersebut justru memanggil `getOne(id = 1)` dan mengembalikan **Object** tunggal, bukan **Array/List**, sehingga menyebabkan `JsonSyntaxException / SerializationException` di Android!
   - *Mitigasi*: Pastikan endpoint Get All di Android memanggil **`GET /api/v1/hewan`**.
6. **Koneksi Perangkat Fisik Terblokir Windows Firewall Saat Presentasi [ASUMSI]**
   - *Masalah*: Ketentuan C.2 mewajibkan project sudah *running* saat masuk ruang ujian dengan durasi demo hanya 5 menit. Jika menggunakan HP fisik dan berganti jaringan Wi-Fi kampus/hotspot, IP laptop akan berubah atau Windows Firewall memblokir incoming port `3000` (profil jaringan *Public*).
   - *Mitigasi*: Gunakan Android Emulator (`10.0.2.2:3000`) yang tidak bergantung pada Wi-Fi luar, atau jika memakai HP fisik lewat kabel USB, gunakan **`adb reverse tcp:3000 tcp:3000`** sehingga HP fisik dapat mengakses `http://localhost:3000/api/v1/` secara stabil tanpa terpengaruh pergantian Wi-Fi maupun Firewall!

---

## 14. Backend Readiness Checklist

Gunakan daftar periksa ini sebelum memulai pengembangan Android dan sebelum memasuki ruang presentasi UCP 2:

### A. Persiapan Environment & Database Lokal
- [x] Node.js terinstal di mesin pengembangan (`v22.20.0` terverifikasi).
- [x] File `.env` tersedia secara lokal dan dikonfigurasi sesuai environment database.
- [x] File `.env.example` tersedia sebagai template konfigurasi.
- [x] File `.env` dikecualikan dari repository menggunakan `.gitignore`.
- [ ] Service MySQL (XAMPP / Laragon / MySQL Workbench) sudah berjalan di port `3306` dengan kredensial sesuai `.env` (`root`, password kosong).
- [ ] Database `ternak` sudah dibuat di MySQL (`CREATE DATABASE IF NOT EXISTS ternak;`).
- [ ] Dependencies backend sudah diinstal melalui `npm install` di dalam folder `ternak-be`.
- [ ] Server berhasil dijalankan (`npm start` atau `npm run dev`) dan menampilkan log `Server running on port 3000`, `Database Connected...`, serta `Database Syncronized!`.
- [ ] Verifikasi `GET http://localhost:3000/health` mengembalikan HTTP `200` dengan `"status": "UP"` dan `"database": "Connected"`.

### B. Kepatuhan Repository GitHub & Pengumpulan UCP 2
- [ ] Repository GitHub publik dibuat dengan nama persis `UCP2PAM_4NIMBELAKANG`.
- [ ] Branch `backend` dibuat dan berisi source code RESTful backend (**minimal 1 commit**).
- [ ] Branch `main` digunakan untuk source code Kotlin Mobile App (**minimal 15 commit** terstruktur).
- [ ] Seluruh riwayat prompting AI didokumentasikan ke dalam file Microsoft Word (`.docx`) untuk diunggah ke MyKlass.

### C. Kesimpulan Akhir Kesiapan Backend
**[KESIMPULAN AUDIT]:**
Repository backend `ternak-be` **SUDAH SIAP DIINTEGRASIKAN** secara langsung dengan aplikasi Android Kotlin **tanpa perlu memodifikasi kode sumber backend**, asalkan:
1. Prasyarat `npm install` dan pembuatan skema database MySQL `ternak` dijalankan terlebih dahulu.
2. Fitur **Search ("S" pada CRUDS)** serta validasi kelengkapan form diimplementasikan pada layer **ViewModel Kotlin (MVVM)**.
3. Kontrak DTO Kotlin mengikuti perilaku kode sumber aktual (`User.id` sebagai `String` UUID, `Hewan.id` sebagai `Int`, pemisahan envelope JSON `/auth` vs `/hewan`, dan pemanggilan `GET /api/v1/hewan` tanpa `/1`).
