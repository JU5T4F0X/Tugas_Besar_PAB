const path = require('path');
const express = require('express');
const cors = require('cors');
const multer = require('multer');
const apiRoutes = require('./routes/apiRoutes');
const { sendError } = require('./utils/response');

const app = express();

app.use(cors());
app.use(express.json());
app.use(express.urlencoded({ extended: true }));

// Penyajian file gambar statis untuk Banner Event & Foto Profil
app.use('/uploads', express.static(path.resolve(__dirname, '../uploads')));

// Seluruh endpoint REST API berada di bawah prefix /api
app.use('/api', apiRoutes);

// Penanganan endpoint tidak ditemukan (404 JSON seragam)
app.use((req, res) => {
  return sendError(res, `Endpoint ${req.method} ${req.originalUrl} tidak ditemukan.`, 404);
});

// Penanganan error terpusat (termasuk Multer upload error & error database)
app.use((err, _req, res, _next) => {
  if (err instanceof multer.MulterError) {
    if (err.code === 'LIMIT_FILE_SIZE') {
      return sendError(res, 'Ukuran file gambar maksimal 5 MB.', 400);
    }
    return sendError(res, `Kesalahan unggah file: ${err.message}`, 400);
  }
  if (err && err.message && err.message.includes('Format gambar harus berupa')) {
    return sendError(res, err.message, 400);
  }

  console.error('[API Error]', err);
  return sendError(res, 'Terjadi kesalahan internal pada server.', 500);
});

module.exports = app;
