const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const { getPool } = require('../config/db');
const { JWT_SECRET } = require('../middleware/authMiddleware');
const { sendSuccess, sendError } = require('../utils/response');

const EMAIL_REGEX = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

function signUserToken(user) {
  return jwt.sign(
    { id: user.id, email: user.email, role: user.role },
    JWT_SECRET,
    { expiresIn: process.env.JWT_EXPIRES_IN || '7d' }
  );
}

/**
 * Endpoint #1: POST /api/auth/register (Publik)
 */
async function register(req, res, next) {
  try {
    const name = String(req.body.name || '').trim();
    const email = String(req.body.email || '').trim().toLowerCase();
    const password = String(req.body.password || '');

    if (name.length < 3) {
      return sendError(res, 'Nama lengkap minimal 3 karakter.', 400);
    }
    if (!EMAIL_REGEX.test(email)) {
      return sendError(res, 'Format alamat email tidak valid.', 400);
    }
    if (email.includes('admin')) {
      return sendError(res, 'Kata "admin" dicadangkan untuk akun panitia.', 400);
    }
    if (password.length < 6) {
      return sendError(res, 'Password minimal 6 karakter.', 400);
    }

    const pool = getPool();
    const [existing] = await pool.query(
      'SELECT id FROM users WHERE email = ? LIMIT 1',
      [email]
    );
    if (existing.length > 0) {
      return sendError(res, 'Email sudah terdaftar. Silakan masuk menggunakan akun tersebut.', 409);
    }

    const passwordHash = await bcrypt.hash(password, 10);
    const [result] = await pool.query(
      'INSERT INTO users (name, email, password_hash, role) VALUES (?, ?, ?, ?)',
      [name, email, passwordHash, 'user']
    );

    const newUser = {
      id: result.insertId,
      name,
      email,
      role: 'user',
      avatar_url: null,
    };
    const token = signUserToken(newUser);

    return sendSuccess(res, 'Registrasi akun pemain berhasil.', { token, user: newUser }, 201);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint #2: POST /api/auth/login (Publik)
 */
async function login(req, res, next) {
  try {
    const email = String(req.body.email || '').trim().toLowerCase();
    const password = String(req.body.password || '');

    if (!email || !password) {
      return sendError(res, 'Email dan password wajib diisi.', 400);
    }

    const pool = getPool();
    const [rows] = await pool.query(
      'SELECT id, name, email, password_hash, role, avatar_url FROM users WHERE email = ? LIMIT 1',
      [email]
    );

    if (rows.length === 0) {
      return sendError(res, 'Email atau password salah.', 401);
    }

    const account = rows[0];
    const passwordMatches = await bcrypt.compare(password, account.password_hash);
    if (!passwordMatches) {
      return sendError(res, 'Email atau password salah.', 401);
    }

    const user = {
      id: account.id,
      name: account.name,
      email: account.email,
      role: account.role,
      avatar_url: account.avatar_url,
    };
    const token = signUserToken(user);

    return sendSuccess(res, 'Login berhasil.', { token, user }, 200);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint #3: POST /api/auth/logout (Token: User / Admin)
 */
async function logout(req, res, next) {
  try {
    const pool = getPool();
    await pool.query(
      'INSERT IGNORE INTO revoked_tokens (token) VALUES (?)',
      [req.rawToken]
    );
    return sendSuccess(res, 'Logout berhasil dan token telah direvokasi.', null, 200);
  } catch (err) {
    return next(err);
  }
}

module.exports = {
  register,
  login,
  logout,
};
