# Product Requirements Document (PRD)
## Aplikasi Skoring Mahjongyuks (Hong Kong Style)

### 1. Informasi Dokumen

| Atribut | Detail |
| :--- | :--- |
| **Nama Produk** | Aplikasi Skoring Mahjongyuks |
| **Mitra / UMKM** | Mahjongyuks |
| **Konteks Proyek** | Tugas Besar Pengembangan Aplikasi Bergerak (Kelas 23-01 & 23-02) |
| **Platform** | Mobile Application (Android Native) + Custom REST API |
| **Teknologi Utama** | Kotlin (Android Studio), REST API (Framework Bebas), MySQL |
| **Versi Dokumen** | 1.4 (Spesifikasi Produk & Kebutuhan Sistem) |
| **Tanggal** | 14 Desember 2026 |

---

### 2. Ringkasan Eksekutif, Latar Belakang & Ruang Lingkup

**Mahjongyuks** adalah mitra UMKM/komunitas penyelenggara permainan dan turnamen Mahjong bergaya Hong Kong (*Hong Kong Style Mahjong*). Selama ini, pencatatan skor, pengaturan jadwal pertandingan, serta pembaruan papan peringkat (*leaderboard*) masih dilakukan secara manual yang rentan terhadap kesalahan pencatatan dan lambat dalam menyampaikan informasi ke pemain.

**Tujuan Produk:**
1. Mendigitalisasi operasional UMKM **Mahjongyuks** dalam mengelola jadwal/event, mendata pemain, dan mencatat skor pertandingan sesuai aturan **Mahjong Hong Kong Style**.
2. Memberikan transparansi bagi pemain (User) dan pengunjung (Guest) untuk memantau skor pertandingan dan *leaderboard* secara cepat melalui aplikasi Android.
3. Memenuhi standar teknis mata kuliah Pengembangan Aplikasi Bergerak (integrasi Android Kotlin dengan Web Service REST API & MySQL).

**Ruang Lingkup & Batasan:**
* Mencakup analisis kebutuhan, perancangan, pengembangan aplikasi Android, hingga integrasi pertukaran data dengan Web Service melalui REST API.
* **Tidak termasuk:** Publikasi ke Google Play Store dan *deployment* ke server produksi (aplikasi cukup dijalankan pada emulator/HP Android yang terhubung ke server lokal).

---

### 3. Peran Pengguna (User Roles)

Aplikasi ini menyediakan **3 peran pengguna** (memenuhi syarat minimal 2 peran):

1. **Admin (Pemilik / Panitia Mahjongyuks)**
   * Akses penuh (CRUD) untuk mengelola Event/Jadwal, mendaftarkan/mengelola Pemain, mengunggah gambar (banner event), serta menginput/mengedit/menghapus Skor Match.
2. **Registered User (Member / Pemain)**
   * Pengguna yang melakukan registrasi dan login (menggunakan token).
   * Dapat melihat & mencari daftar event, membaca skor permainan, melihat & mencari *leaderboard*, serta mengelola profil pribadi (termasuk unggah foto profil).
3. **Guest (Pengunjung / Penonton)**
   * Pengguna yang masuk tanpa membuat akun (*Guest Mode*).
   * Memiliki akses baca (*read-only*) untuk melihat daftar event, membaca skor permainan, dan memantau *leaderboard*.

---

### 4. Alur Proses Bisnis (Business Process Flow)

Berdasarkan diagram BPMN **Sistem Skoring Mahjongyuks** yang dipadukan dengan alur autentikasi:

1. **Gerbang Masuk (Authentication Gate):**
   * Pengguna membuka aplikasi dan memilih: **Login** (Admin/User), **Register** (User baru), atau **Masuk sebagai Guest**.
2. **Persiapan Pertandingan (Admin):**
   * Admin membuat **Event / Jadwal Permainan** baru (termasuk unggah banner event).
   * Admin **menginput nama-nama pemain** yang berpartisipasi ke dalam event/meja.
3. **Eksekusi & Pemantauan Paralel (Parallel Gateway):**
   * **Admin:** Melakukan **Input Skor Match** berdasarkan hasil setiap ronde permainan Mahjong Hong Kong Style.
   * **User / Guest:** Dapat **Membaca Skor Permainan** dan **Membaca Leaderboard** (dilengkapi fitur pencarian) yang terhubung ke REST API.
4. **Penyelesaian (End):**
   * Event selesai, skor akhir tersimpan di database MySQL, dan *leaderboard* final dapat dilihat oleh seluruh pengguna.

---

### 5. Kebutuhan Fungsional (Functional Requirements)

#### 5.1. Autentikasi & Manajemen Sesi
* **FR-01 (Register):** Pengguna mendaftar dengan Nama, Email/Username, dan Password (dengan validasi input). Password wajib di-*hash* di sisi server.
* **FR-02 (Login dengan Token):** Admin dan User login untuk mendapatkan **Auth Token** (JWT / Sanctum) yang disimpan lokal (misal: DataStore / SharedPreferences) untuk mengakses endpoint terproteksi.
* **FR-03 (Guest Mode):** Tombol "Lanjutkan sebagai Guest" agar pengguna dapat langsung mengakses endpoint publik (*read-only*) tanpa login.
* **FR-04 (Logout):** Menghapus sesi/token dari perangkat dan memanggil endpoint logout di server.

#### 5.2. Manajemen Event & Pemain (CRUD Entitas 1 & 2 - Khusus Admin)
* **FR-05 (CRUD Event/Jadwal):** Admin dapat membuat, melihat, mengedit, dan menghapus Event (Nama Event, Tanggal, Lokasi, Min/Max Fan, dan **Unggah Gambar Banner Event**).
* **FR-06 (CRUD Pemain):** Admin dapat menambah, melihat, mengedit, dan menghapus daftar nama pemain pada suatu event serta mengelompokkannya ke dalam meja (4 pemain: *East, South, West, North*).

#### 5.3. Sistem Skoring Mahjong Hong Kong Style (CRUD Entitas 3 - Khusus Admin)
* **FR-07 (Input Hasil Ronde):** Admin memilih Pemenang (*Winner*), Tipe Kemenangan (*Discard / Chut Chung*, *Self-Draw / Zimo*, atau *Draw*), dan Jumlah *Fan* (minimal 3 Fan hingga limit 8/10/13 Fan).
* **FR-08 (Kalkulasi Poin Otomatis):** Sistem otomatis mengonversi *Fan* menjadi poin secara **akumulatif tanpa pengurangan (non-judi / tanpa nilai minus)**. Pemenang *Self-Draw (Zimo)* menerima 1,5x poin *Discard*, sedangkan pemain lain tetap `0` (identitas *Discarder* tetap dicatat sebagai riwayat ronde).
  * *Referensi Tabel Konversi Poin Akumulatif Mahjongyuks (Hong Kong Style):*

    | Fan | Poin *Discard* (buangan lawan) | Poin *Self-Draw / Zimo* (ambil sendiri) | Pemain lain |
    | :--- | :--- | :--- | :--- |
    | 3 Fan | +16 poin | +24 poin | 0 |
    | 4 Fan | +32 poin | +48 poin | 0 |
    | 5 Fan | +64 poin | +96 poin | 0 |
    | 6 Fan | +96 poin | +144 poin | 0 |
    | 7 Fan | +128 poin | +192 poin | 0 |
    | 8-10 Fan (Limit) | +256 poin | +384 poin | 0 |

* **FR-09 (Riwayat, Edit & Hapus Skor):** Admin dapat melihat log skor per ronde, mengubah, atau menghapus skor jika terjadi kesalahan input.

#### 5.4. Pemantauan, Pencarian & Unggah Gambar (User, Guest, Admin)
* **FR-10 (Daftar Data & Pencarian / Search):**
  * Fitur pencarian (*search bar*) pada daftar **Event** (berdasarkan nama event/lokasi).
  * Fitur pencarian (*search bar*) pada **Leaderboard** (berdasarkan nama pemain).
* **FR-11 (Unggah Gambar / Image Upload):**
  * Admin dapat mengunggah gambar **Banner Event** saat membuat/mengedit event.
  * Registered User & Admin dapat mengunggah **Foto Profil** pada halaman Profile.
* **FR-12 (Validasi Input, Loading & Error Handling):**
  * Semua form (Login, Register, Buat Event, Input Skor) wajib memiliki **validasi input** (field kosong, format email, batas minimal/maksimal Fan).
  * Setiap panggilan API wajib menampilkan **Loading State** (ProgressBar/Shimmer), **Empty State**, dan **Error State** (pesan error jelas + tombol *Retry*).

---

### 6. Spesifikasi Teknis Wajib (Android & Web Service)

#### 6.1. Aplikasi Android (Kotlin)
* **IDE & Bahasa:** Android Studio, **Kotlin** (100%).
* **UI Toolkit:** Jetpack Compose (direkomendasikan) atau XML dengan Material Design 3.
* **Arsitektur:** **MVVM (*Model-View-ViewModel*)** + Repository Pattern.
* **Networking:** Retrofit 2 + OkHttp (dengan *Auth Interceptor* untuk menyisipkan Bearer Token) + Gson/Moshi.
* **Image Loading & Upload:** Coil / Glide untuk menampilkan gambar, serta `MultipartBody.Part` (Retrofit) untuk unggah gambar ke API.
* **Version Control:** Git (wajib untuk penilaian kualitas kode & kolaborasi tim).
* **Minimum SDK:** Android 8.0 (API Level 26).

#### 6.2. Web Service (REST API & MySQL)
* **Framework Backend:** Bebas (Rekomendasi: **Laravel / Express.js / NestJS / Spring Boot**).
* **Database:** **MySQL** (disertai file `.sql` untuk pengumpulan).
* **Keamanan:**
  * Password di-*hash* (misal: `bcrypt`).
  * Autentikasi menggunakan **Token** (JWT / Laravel Sanctum) untuk memproteksi endpoint *write* dan profil.
* **Format Respons JSON Seragam:**
  ```json
  {
    "success": true,
    "message": "Data berhasil diambil",
    "data": {}
  }
  ```
* **Dokumentasi API:** Wajib disediakan menggunakan **Postman Collection** atau **Swagger (OpenAPI)**.

---

### 7. Rancangan Database MySQL (Minimal 4 Tabel Berelasi)

Berikut rancangan **5 tabel berelasi** yang memenuhi syarat minimal 4 tabel:

1. **`users`**: `id` (PK), `name`, `email` (UNIQUE), `password_hash`, `role` (`admin` / `user`), `avatar_url`, `created_at`, `updated_at`.
2. **`events`**: `id` (PK), `created_by` (FK -> `users.id`), `title`, `event_date`, `location`, `banner_url`, `min_fan`, `max_fan`, `status` (`upcoming`, `ongoing`, `finished`), `created_at`.
3. **`players`**: `id` (PK), `event_id` (FK -> `events.id`), `user_id` (FK -> `users.id`, nullable), `player_name`, `table_number`, `seat_wind` (`East`, `South`, `West`, `North`), `total_score`.
4. **`matches`**: `id` (PK), `event_id` (FK -> `events.id`), `table_number`, `round_number`, `wind_round`, `status`, `created_at`.
5. **`match_scores`**: `id` (PK), `match_id` (FK -> `matches.id`), `winner_player_id` (FK -> `players.id`, nullable jika draw), `discarder_player_id` (FK -> `players.id`, nullable jika zimo/draw), `win_type` (`zimo`, `discard`, `draw`), `fan_count`, `points_delta`, `created_at`.

---

### 8. Rancangan Daftar Endpoint REST API (Minimal 12 Endpoint)

Total **19 Endpoint** (mencakup `GET`, `POST`, `PUT`, `DELETE`):

| No | Method | Endpoint | Akses / Proteksi | Deskripsi |
| :--- | :--- | :--- | :--- | :--- |
| 1 | `POST` | `/api/auth/register` | Publik | Registrasi user baru |
| 2 | `POST` | `/api/auth/login` | Publik | Login & mendapatkan Bearer Token |
| 3 | `POST` | `/api/auth/logout` | Token (User/Admin) | Logout & revokasi token |
| 4 | `GET` | `/api/profile` | Token (User/Admin) | Melihat data profil pengguna |
| 5 | `POST` | `/api/profile/avatar` | Token (User/Admin) | Unggah gambar foto profil (Multipart) |
| 6 | `GET` | `/api/events?search=` | Publik / Guest | Daftar event + fitur pencarian |
| 7 | `GET` | `/api/events/{id}` | Publik / Guest | Detail event |
| 8 | `POST` | `/api/events` | Token (Admin) | Buat event baru + unggah banner |
| 9 | `PUT` | `/api/events/{id}` | Token (Admin) | Update data event |
| 10 | `DELETE` | `/api/events/{id}` | Token (Admin) | Hapus event |
| 11 | `GET` | `/api/events/{id}/players` | Publik / Guest | Daftar pemain di suatu event |
| 12 | `POST` | `/api/events/{id}/players` | Token (Admin) | Tambah pemain ke event/meja |
| 13 | `PUT` | `/api/players/{id}` | Token (Admin) | Edit data pemain/meja |
| 14 | `DELETE` | `/api/players/{id}` | Token (Admin) | Hapus pemain dari event |
| 15 | `GET` | `/api/events/{id}/scores` | Publik / Guest | Membaca riwayat skor permainan |
| 16 | `POST` | `/api/events/{id}/scores` | Token (Admin) | Input skor ronde (HK Style) |
| 17 | `PUT` | `/api/scores/{id}` | Token (Admin) | Edit skor ronde |
| 18 | `DELETE` | `/api/scores/{id}` | Token (Admin) | Hapus skor ronde |
| 19 | `GET` | `/api/events/{id}/leaderboard?search=` | Publik / Guest | Membaca *leaderboard* + pencarian pemain |

---

### 9. Daftar Halaman Utama / Screen List (Minimal 6 Screen)

Aplikasi ini memiliki **7 halaman utama**:
1. **Splash Screen:** Logo Mahjongyuks & pengecekan token sesi.
2. **Auth Screen (Login / Register / Guest):** Form Login/Register dengan validasi input + tombol "Masuk sebagai Guest".
3. **Home / Event List Screen:** Daftar event dengan Search Bar, loading/error state, serta tombol (+) khusus Admin untuk membuat event (beserta unggah banner).
4. **Event Detail & Leaderboard Screen:** Tab Skor Permainan dan Leaderboard (dilengkapi Search Bar pemain). Admin memiliki akses ke manajemen pemain.
5. **Player Management Screen (Admin):** Halaman CRUD daftar pemain dan pembagian meja.
6. **Match Scoring Screen (Admin & Read-Only View):** Form input skor ronde Mahjong Hong Kong Style (untuk Admin) dan daftar riwayat ronde (untuk semua peran).
7. **Profile Screen:** Info akun (atau status Guest), fitur Unggah Foto Profil, dan tombol Logout.