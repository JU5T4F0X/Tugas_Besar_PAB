const express = require('express');
const { verifyToken, requireAdmin } = require('../middleware/authMiddleware');
const { uploadAvatar, uploadBanner } = require('../middleware/uploadMiddleware');
const authController = require('../controllers/authController');
const profileController = require('../controllers/profileController');
const eventController = require('../controllers/eventController');
const playerController = require('../controllers/playerController');
const scoreController = require('../controllers/scoreController');
const { getPool } = require('../config/db');
const { sendSuccess, sendError } = require('../utils/response');

const router = express.Router();

// Endpoint pengecekan kesehatan server & database
router.get('/health', async (_req, res) => {
  try {
    await getPool().query('SELECT 1');
    return sendSuccess(res, 'Server REST API Mahjongyuks dan MySQL aktif.', { status: 'ok' }, 200);
  } catch (err) {
    return sendError(res, `Server aktif tetapi koneksi MySQL gagal: ${err.message}`, 503);
  }
});

// ============================================================================
// DAFTAR 19 ENDPOINT UTAMA SESUAI PRD BAGIAN 8
// ============================================================================

// 1-3. Autentikasi & Sesi
router.post('/auth/register', authController.register);                        // #1 Publik
router.post('/auth/login', authController.login);                              // #2 Publik
router.post('/auth/logout', verifyToken, authController.logout);               // #3 Token (User/Admin)

// 4-5. Profil Pengguna & Unggah Foto Profil
router.get('/profile', verifyToken, profileController.getProfile);             // #4 Token (User/Admin)
router.put('/profile', verifyToken, profileController.updateProfile);          // Pendukung edit nama profil
router.post(
  '/profile/avatar',
  verifyToken,
  uploadAvatar.single('avatar'),
  profileController.uploadProfileAvatar
);                                                                             // #5 Token (User/Admin)

// 6-10. Manajemen Event & Pencarian
router.get('/events', eventController.listEvents);                             // #6 Publik / Guest (?search=)
router.get('/events/:id', eventController.getEventDetail);                     // #7 Publik / Guest
router.post(
  '/events',
  verifyToken,
  requireAdmin,
  uploadBanner.single('banner'),
  eventController.createEvent
);                                                                             // #8 Token (Admin)
router.put(
  '/events/:id',
  verifyToken,
  requireAdmin,
  uploadBanner.single('banner'),
  eventController.updateEvent
);                                                                             // #9 Token (Admin)
router.delete('/events/:id', verifyToken, requireAdmin, eventController.deleteEvent); // #10 Token (Admin)

// 11-14. Manajemen Pemain & Pembagian Meja 4 Mata Angin
router.get('/users/players', verifyToken, requireAdmin, playerController.listRegisteredUsers); // Daftar akun member untuk penetapan cepat
router.get('/events/:id/players', playerController.listEventPlayers);          // #11 Publik / Guest
router.post(
  '/events/:id/players',
  verifyToken,
  requireAdmin,
  playerController.addPlayerToEvent
);                                                                             // #12 Token (Admin)
router.put('/players/:id', verifyToken, requireAdmin, playerController.updatePlayer);    // #13 Token (Admin)
router.delete('/players/:id', verifyToken, requireAdmin, playerController.deletePlayer); // #14 Token (Admin)

// 15-18. Skoring Ronde Mahjong Hong Kong Style (HKOS)
router.get('/events/:id/scores', scoreController.listEventScores);             // #15 Publik / Guest
router.post(
  '/events/:id/scores',
  verifyToken,
  requireAdmin,
  scoreController.createEventScore
);                                                                             // #16 Token (Admin)
router.put('/scores/:id', verifyToken, requireAdmin, scoreController.updateScore);       // #17 Token (Admin)
router.delete('/scores/:id', verifyToken, requireAdmin, scoreController.deleteScore);    // #18 Token (Admin)

// 19. Leaderboard Per Event & Leaderboard Global Komunitas
router.get('/leaderboard', playerController.getGlobalLeaderboard);             // Akumulasi seluruh event (?search=)
router.get('/events/:id/leaderboard', playerController.getEventLeaderboard);   // #19 Publik / Guest (?search=)

module.exports = router;
