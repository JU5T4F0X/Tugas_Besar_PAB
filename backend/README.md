# Backend REST API Aplikasi Skoring Mahjongyuks (Hong Kong Style)

Web Service REST API berbasis **Node.js + Express.js + MySQL** untuk mendukung operasional aplikasi Android **Mahjongyuks** sesuai dokumen `PRD.md`.

## 1. Struktur Folder Backend

```text
backend/
├── .env.example                                # Contoh konfigurasi environment
├── package.json                                # Daftar dependensi & skrip npm
├── database/
│   └── pab_skoring_mahjongyuks.sql             # Migrasi 5 tabel utama + revoked_tokens + data awal
├── docs/
│   └── Mahjongyuks_API.postman_collection.json # Koleksi pengujian Postman 19 endpoint
├── uploads/
│   ├── avatars/                                # Penyimpanan unggahan foto profil
│   └── banners/                                # Penyimpanan unggahan gambar banner event
├── src/
│   ├── config/db.js                            # Koneksi pool MySQL (mysql2/promise)
│   ├── middleware/
│   │   ├── authMiddleware.js                   # Verifikasi Bearer JWT, cek logout, & guard Admin
│   │   └── uploadMiddleware.js                 # Validasi & simpan gambar Multer (maks 5 MB)
│   ├── utils/
│   │   ├── response.js                         # Format JSON seragam { success, message, data }
│   │   ├── hkosCalculator.js                   # Rumus konversi Fan ke Poin HKOS
│   │   └── scoreSync.js                        # Rekalkulasi atomik total_score pemain per event
│   ├── controllers/
│   │   ├── authController.js                   # Register, Login, Logout
│   │   ├── profileController.js                # Get/Update Profil & Upload Avatar
│   │   ├── eventController.js                  # CRUD Event, Search, & Upload Banner
│   │   ├── playerController.js                 # CRUD Pemain Meja 4 Angin & Leaderboard
│   │   └── scoreController.js                  # CRUD Skor Ronde HKOS dalam transaksi MySQL
│   ├── routes/apiRoutes.js                     # Peta lengkap seluruh 19 endpoint PRD
│   ├── app.js                                  # Konfigurasi Express & error handler terpusat
│   └── server.js                               # Titik masuk menjalankan HTTP server
└── tests/
    └── api.test.js                             # Pengujian otomatis kalkulator HKOS & kontrak API
```

## 2. Cara Menjalankan Database & Server Lokal

1. **Import Database MySQL / MariaDB:**
   ```bash
   mysql -u root -p < backend/database/pab_skoring_mahjongyuks.sql
   ```
2. **Buat File `.env`:**
   ```bash
   cp backend/.env.example backend/.env
   ```
   Sesuaikan `DB_USER` dan `DB_PASSWORD` di dalam `backend/.env` dengan kredensial MySQL lokal Anda.
3. **Jalankan Server Express:**
   ```bash
   cd backend
   npm install
   npm start
   ```
   Server berjalan di `http://localhost:3000` (untuk Android Emulator nanti gunakan `http://10.0.2.2:3000`).

## 3. Akun Demo Awal (Seeder `mahjongyuks.sql`)

| Peran | Email | Password |
| :--- | :--- | :--- |
| **Admin Panitia** | `admin@mahjongyuks.id` | `password123` |
| **Pemain 1** | `hendra@mahjongyuks.id` | `password123` |
| **Pemain 2** | `meilin@mahjongyuks.id` | `password123` |

## 4. Cara Menguji dengan Postman

1. Buka aplikasi **Postman** lalu klik **Import**.
2. Pilih file `backend/docs/Mahjongyuks_API.postman_collection.json`.
3. Buka folder **1. Autentikasi & Sesi** dan klik **Send** pada `2A. POST Login sebagai Admin` atau `2B. POST Login sebagai Pemain`. Token Bearer otomatis tersimpan ke variabel koleksi `{{admin_token}}` dan `{{user_token}}`.
4. Uji seluruh endpoint CRUD Event, Pemain, Skoring HKOS, dan Leaderboard secara langsung.
