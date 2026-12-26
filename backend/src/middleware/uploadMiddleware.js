const path = require('path');
const fs = require('fs');
const multer = require('multer');

const ALLOWED_MIMES = ['image/jpeg', 'image/jpg', 'image/png', 'image/webp'];
const MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024; // 5 MB

function createUploader(subfolder, prefix) {
  const destinationDir = path.resolve(__dirname, '../../uploads', subfolder);
  fs.mkdirSync(destinationDir, { recursive: true });

  const storage = multer.diskStorage({
    destination: (_req, _file, cb) => cb(null, destinationDir),
    filename: (_req, file, cb) => {
      const ext = path.extname(file.originalname || '').toLowerCase() || '.jpg';
      const unique = `${Date.now()}-${Math.round(Math.random() * 1e6)}`;
      cb(null, `${prefix}-${unique}${ext}`);
    },
  });

  return multer({
    storage,
    limits: { fileSize: MAX_FILE_SIZE_BYTES },
    fileFilter: (_req, file, cb) => {
      if (ALLOWED_MIMES.includes(file.mimetype)) {
        cb(null, true);
      } else {
        cb(new Error('Format gambar harus berupa JPG, PNG, atau WEBP.'));
      }
    },
  });
}

const uploadAvatar = createUploader('avatars', 'avatar');
const uploadBanner = createUploader('banners', 'banner');

function buildFileUrl(req, subfolder, filename) {
  const base = process.env.BASE_URL || `${req.protocol}://${req.get('host')}`;
  return `${base.replace(/\/$/, '')}/uploads/${subfolder}/${filename}`;
}

module.exports = {
  uploadAvatar,
  uploadBanner,
  buildFileUrl,
};
