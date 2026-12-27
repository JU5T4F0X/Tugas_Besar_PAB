const jwt = require('jsonwebtoken');
const { getPool } = require('../config/db');
const { sendError } = require('../utils/response');

const JWT_SECRET = process.env.JWT_SECRET || 'mahjongyuks_hkos_secret_key_2026';

/**
 * Middleware proteksi Bearer Token untuk endpoint User maupun Admin.
 */
async function verifyToken(req, res, next) {
  try {
    const authHeader = req.headers.authorization || '';
    if (!authHeader.startsWith('Bearer ')) {
      return sendError(res, 'Autentikasi gagal: Bearer Token tidak ditemukan.', 401);
    }

    const token = authHeader.slice(7).trim();
    if (!token) {
      return sendError(res, 'Autentikasi gagal: Token kosong.', 401);
    }

    // Cek apakah token sudah di-logout (direvokasi)
    const pool = getPool();
    const [revoked] = await pool.query(
      'SELECT id FROM revoked_tokens WHERE token = ? LIMIT 1',
      [token]
    );
    if (revoked.length > 0) {
      return sendError(res, 'Sesi telah berakhir (token sudah logout). Silakan login kembali.', 401);
    }

    const payload = jwt.verify(token, JWT_SECRET);
    req.user = {
      id: payload.id,
      email: payload.email,
      role: payload.role,
    };
    req.rawToken = token;
    return next();
  } catch (err) {
    return sendError(res, 'Token tidak valid atau sudah kedaluwarsa.', 401);
  }
}

/**
 * Middleware pembatas peran khusus Admin panitia Mahjongyuks.
 */
function requireAdmin(req, res, next) {
  if (!req.user || req.user.role !== 'admin') {
    return sendError(res, 'Akses ditolak: endpoint ini hanya dapat diakses oleh Admin.', 403);
  }
  return next();
}

module.exports = {
  JWT_SECRET,
  verifyToken,
  requireAdmin,
};
