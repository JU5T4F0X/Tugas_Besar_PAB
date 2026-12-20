# Instruksi Pengembangan untuk Agent Antigravity

### 1. Acuan Utama Proyek
Sebelum menulis kode atau merancang struktur folder, **wajib membaca dan memahami dokumen `PRD.md`** secara menyeluruh. Seluruh fitur, alur bisnis, rancangan tabel MySQL, daftar endpoint REST API, dan daftar halaman Android harus mengacu pada dokumen tersebut.

### 2. Penggunaan Global Skills (Wajib)
* Gunakan seluruh **Skills yang sudah terpasang di global** pada environment Antigravity untuk merancang **tampilan (UI/UX)** maupun membangun **codebase** proyek ini (baik sisi Android Kotlin maupun Web Service).
* Pastikan desain antarmuka modern, responsif, rapi, dan sesuai dengan standar Material Design 3 serta identitas komunitas Mahjongyuks.

### 3. Standar Arsitektur & Kualitas Kode
* **Android (Kotlin):** Terapkan arsitektur **MVVM** + Repository Pattern secara konsisten. Pisahkan layer `data`, `domain` (jika perlu), dan `ui` dengan bersih agar mudah dipahami dan dipresentasikan.
* **Web Service (REST API + MySQL):** Pastikan seluruh endpoint mengembalikan format JSON yang seragam (`success`, `message`, `data`), password di-*hash*, dan endpoint non-publik terproteksi oleh token.
* **Dokumentasi & Database:** Sertakan file migrasi/dump `.sql` untuk MySQL serta dokumentasi API (Postman Collection atau Swagger) agar siap digunakan untuk pengujian.