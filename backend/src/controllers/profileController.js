const { getPool } = require('../config/db');
const { buildFileUrl } = require('../middleware/uploadMiddleware');
const { sendSuccess, sendError } = require('../utils/response');

/**
 * Endpoint #4: GET /api/profile (Token: User / Admin)
 */
async function getProfile(req, res, next) {
  try {
    const pool = getPool();
    const [rows] = await pool.query(
      'SELECT id, name, email, role, avatar_url, created_at, updated_at FROM users WHERE id = ? LIMIT 1',
      [req.user.id]
    );

    if (rows.length === 0) {
      return sendError(res, 'Data profil pengguna tidak ditemukan.', 404);
    }

    return sendSuccess(res, 'Data profil berhasil diambil.', rows[0], 200);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint pendukung: PUT /api/profile (Token: User / Admin)
 */
async function updateProfile(req, res, next) {
  try {
    const name = String(req.body.name || '').trim();
    if (name.length < 2) {
      return sendError(res, 'Nama tampilan minimal 2 karakter.', 400);
    }

    const pool = getPool();
    await pool.query('UPDATE users SET name = ? WHERE id = ?', [name, req.user.id]);

    const [rows] = await pool.query(
      'SELECT id, name, email, role, avatar_url, created_at, updated_at FROM users WHERE id = ? LIMIT 1',
      [req.user.id]
    );

    return sendSuccess(res, 'Profil berhasil diperbarui.', rows[0], 200);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint #5: POST /api/profile/avatar (Token: User / Admin - Multipart)
 */
async function uploadProfileAvatar(req, res, next) {
  try {
    if (!req.file) {
      return sendError(res, 'Pilih file gambar avatar (field: avatar) terlebih dahulu.', 400);
    }

    const avatarUrl = buildFileUrl(req, 'avatars', req.file.filename);
    const pool = getPool();
    await pool.query('UPDATE users SET avatar_url = ? WHERE id = ?', [avatarUrl, req.user.id]);

    const [rows] = await pool.query(
      'SELECT id, name, email, role, avatar_url, created_at, updated_at FROM users WHERE id = ? LIMIT 1',
      [req.user.id]
    );

    return sendSuccess(res, 'Foto profil berhasil diunggah.', rows[0], 200);
  } catch (err) {
    return next(err);
  }
}

module.exports = {
  getProfile,
  updateProfile,
  uploadProfileAvatar,
};
