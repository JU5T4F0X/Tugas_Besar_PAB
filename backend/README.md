# Backend REST API Aplikasi Skoring Mahjongyuks (Hong Kong Style)

Web Service REST API berbasis **Node.js + Express.js + MySQL** (`pab_skoring_mahjongyuks`) untuk mendukung operasional aplikasi Android **Mahjongyuks** sesuai dokumen `PRD.md`.

## 1. Struktur Folder Backend

```text
backend/
├── .env                                        # Konfigurasi aktif lokal (DB_PASSWORD kosong)
├── .env.example                                # Template konfigurasi environment
├── package.json                                # Daftar dependensi & skrip npm
├── database/
│   └── pab_skoring_mahjongyuks.sql             # Migrasi 5 tabel utama + revoked_tokens + akun user awal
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
│   └── server.js                               # Titik masuk HTTP server + auto ADB reverse
└── tests/
    └── api.test.js                             # Pengujian otomatis kalkulator HKOS & kontrak API
```

## 2. Panduan Perintah Terminal Manual (Saat Demo / Presentasi Dosen)

### Langkah A: Pastikan MySQL Aktif
Pastikan layanan MySQL / MariaDB (misalnya XAMPP / Lampp atau Docker) sudah menyala di port `3306`. Untuk mengecek:
```bash
mariadb -h 127.0.0.1 -P 3306 -u root -e "SHOW DATABASES LIKE 'pab_skoring_mahjongyuks';"
```

### Langkah B: Nyalakan Server Backend Express (Wajib Tetap Dibuka Selama Demo)
Buka Terminal biasa, lalu jalankan:
```bash
cd /home/dexter/AndroidStudioProjects/TubesPABAplikasiSkorMahjongyuks/backend
npm start
```
* Server akan menyala di `http://localhost:3000`.
* `server.js` otomatis menjalankan `adb reverse tcp:3000 tcp:3000` setiap 10 detik, sehingga begitu Emulator Android Studio menyala, aplikasi Android langsung tersambung ke `http://127.0.0.1:3000/api/`.
* Untuk mematikan server setelah selesai demo: tekan **`Ctrl + C`** di terminal tersebut.
* Jika suatu saat muncul error `EADDRINUSE: address already in use :::3000` (port 3000 masih dipakai proses sebelumnya), bersihkan dengan:
  ```bash
  fuser -k 3000/tcp
  ```

### Langkah C: (Opsional) Reset Database ke Kondisi Bersih Sebelum Presentasi
Jika setelah latihan mencoba-coba Anda ingin mengosongkan kembali semua Event, Meja, dan Skor (hanya menyisakan akun `users` awal):
```bash
cd /home/dexter/AndroidStudioProjects/TubesPABAplikasiSkorMahjongyuks
mariadb -h 127.0.0.1 -P 3306 -u root -e "SOURCE backend/database/pab_skoring_mahjongyuks.sql"
```

### Langkah D: (Opsional) Menampilkan Isi Tabel MySQL Lewat Terminal ke Dosen
```bash
mariadb -h 127.0.0.1 -P 3306 -u root -D pab_skoring_mahjongyuks -e "SELECT id, name, email, role FROM users; SELECT id, title, status, min_fan, max_fan FROM events; SELECT * FROM players; SELECT * FROM match_scores;"
```

## 3. Akun Awal Tersedia (Tabel `users`)

| Peran | Nama | Email | Password |
| :--- | :--- | :--- | :--- |
| **Admin Panitia** | Panitia Mahjongyuks | `admin@mahjongyuks.id` | `password123` |
| **Pemain 1** | Hendra Tan | `hendra@mahjongyuks.id` | `password123` |
| **Pemain 2** | Meilin Zhou | `meilin@mahjongyuks.id` | `password123` |
| **Pemain 3** | Kevin Wijaya | `kevin@mahjongyuks.id` | `password123` |
