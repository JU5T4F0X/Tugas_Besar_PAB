const { getPool } = require('../config/db');
const { buildFileUrl } = require('../middleware/uploadMiddleware');
const { sendSuccess, sendError } = require('../utils/response');

const VALID_STATUSES = ['upcoming', 'ongoing', 'finished'];

function validateEventInput({ title, eventDate, location, minFan, maxFan, status }) {
  if (!title || title.length < 3) {
    return 'Nama event minimal 3 karakter.';
  }
  if (!eventDate) {
    return 'Tanggal event wajib diisi.';
  }
  if (!location) {
    return 'Lokasi pertandingan wajib diisi.';
  }
  if (!Number.isInteger(minFan) || minFan < 0 || minFan > 13) {
    return 'Minimal Fan harus berupa angka bulat antara 0 sampai 13.';
  }
  if (!Number.isInteger(maxFan) || maxFan < 1 || maxFan > 13) {
    return 'Maksimal Fan harus berupa angka bulat antara 1 sampai 13.';
  }
  if (maxFan < minFan) {
    return 'Maksimal Fan tidak boleh lebih kecil dari Minimal Fan.';
  }
  if (!VALID_STATUSES.includes(status)) {
    return 'Status event harus berupa upcoming, ongoing, atau finished.';
  }
  return null;
}

/**
 * Endpoint #6: GET /api/events?search=&status= (Publik / Guest)
 */
async function listEvents(req, res, next) {
  try {
    const search = String(req.query.search || '').trim();
    const status = String(req.query.status || '').trim();

    const conditions = [];
    const params = [];

    if (search) {
      conditions.push('(e.title LIKE ? OR e.location LIKE ?)');
      params.push(`%${search}%`, `%${search}%`);
    }
    if (status && VALID_STATUSES.includes(status)) {
      conditions.push('e.status = ?');
      params.push(status);
    }

    const whereClause = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : '';
    const pool = getPool();

    const [rows] = await pool.query(
      `SELECT e.id, e.created_by, e.title, e.event_date, e.location,
              e.banner_url, e.min_fan, e.max_fan, e.status, e.created_at,
              COUNT(DISTINCT p.id) AS player_count,
              COUNT(DISTINCT p.table_number) AS table_count,
              COUNT(DISTINCT m.id) AS round_count
       FROM events e
       LEFT JOIN players p ON p.event_id = e.id
       LEFT JOIN matches m ON m.event_id = e.id AND m.status = 'completed'
       ${whereClause}
       GROUP BY e.id
       ORDER BY FIELD(e.status, 'ongoing', 'upcoming', 'finished'), e.id DESC`,
      params
    );

    return sendSuccess(res, 'Daftar event berhasil diambil.', rows, 200);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint #7: GET /api/events/:id (Publik / Guest)
 */
async function getEventDetail(req, res, next) {
  try {
    const eventId = Number(req.params.id);
    if (!eventId) {
      return sendError(res, 'ID event tidak valid.', 400);
    }

    const pool = getPool();
    const [rows] = await pool.query(
      `SELECT e.id, e.created_by, e.title, e.event_date, e.location,
              e.banner_url, e.min_fan, e.max_fan, e.status, e.created_at,
              u.name AS creator_name,
              COUNT(DISTINCT p.id) AS player_count,
              COUNT(DISTINCT p.table_number) AS table_count,
              COUNT(DISTINCT m.id) AS round_count
       FROM events e
       LEFT JOIN users u ON u.id = e.created_by
       LEFT JOIN players p ON p.event_id = e.id
       LEFT JOIN matches m ON m.event_id = e.id AND m.status = 'completed'
       WHERE e.id = ?
       GROUP BY e.id
       LIMIT 1`,
      [eventId]
    );

    if (rows.length === 0) {
      return sendError(res, 'Event tidak ditemukan.', 404);
    }

    return sendSuccess(res, 'Detail event berhasil diambil.', rows[0], 200);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint #8: POST /api/events (Token: Admin - JSON atau Multipart dengan banner)
 */
async function createEvent(req, res, next) {
  try {
    const title = String(req.body.title || '').trim();
    const eventDate = String(req.body.event_date || '').trim();
    const location = String(req.body.location || '').trim();
    const minFan = req.body.min_fan !== undefined ? Number(req.body.min_fan) : 3;
    const maxFan = req.body.max_fan !== undefined ? Number(req.body.max_fan) : 10;
    const status = String(req.body.status || 'upcoming').trim();

    const validationErr = validateEventInput({
      title,
      eventDate,
      location,
      minFan,
      maxFan,
      status,
    });
    if (validationErr) {
      return sendError(res, validationErr, 400);
    }

    const bannerUrl = req.file
      ? buildFileUrl(req, 'banners', req.file.filename)
      : (req.body.banner_url || null);

    const pool = getPool();
    const [result] = await pool.query(
      `INSERT INTO events (created_by, title, event_date, location, banner_url, min_fan, max_fan, status)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?)`,
      [req.user.id, title, eventDate, location, bannerUrl, minFan, maxFan, status]
    );

    const [createdRows] = await pool.query(
      'SELECT * FROM events WHERE id = ? LIMIT 1',
      [result.insertId]
    );

    return sendSuccess(res, 'Event baru berhasil dibuat.', createdRows[0], 201);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint #9: PUT /api/events/:id (Token: Admin - JSON atau Multipart dengan banner)
 */
async function updateEvent(req, res, next) {
  try {
    const eventId = Number(req.params.id);
    if (!eventId) {
      return sendError(res, 'ID event tidak valid.', 400);
    }

    const pool = getPool();
    const [existingRows] = await pool.query(
      'SELECT * FROM events WHERE id = ? LIMIT 1',
      [eventId]
    );
    if (existingRows.length === 0) {
      return sendError(res, 'Event tidak ditemukan.', 404);
    }

    const current = existingRows[0];
    const title = req.body.title !== undefined ? String(req.body.title).trim() : current.title;
    const eventDate = req.body.event_date !== undefined ? String(req.body.event_date).trim() : current.event_date;
    const location = req.body.location !== undefined ? String(req.body.location).trim() : current.location;
    const minFan = req.body.min_fan !== undefined ? Number(req.body.min_fan) : Number(current.min_fan);
    const maxFan = req.body.max_fan !== undefined ? Number(req.body.max_fan) : Number(current.max_fan);
    const status = req.body.status !== undefined ? String(req.body.status).trim() : current.status;

    const validationErr = validateEventInput({
      title,
      eventDate,
      location,
      minFan,
      maxFan,
      status,
    });
    if (validationErr) {
      return sendError(res, validationErr, 400);
    }

    let bannerUrl = current.banner_url;
    if (req.file) {
      bannerUrl = buildFileUrl(req, 'banners', req.file.filename);
    } else if (req.body.remove_banner === 'true' || req.body.remove_banner === true) {
      bannerUrl = null;
    } else if (req.body.banner_url !== undefined) {
      bannerUrl = req.body.banner_url || null;
    }

    await pool.query(
      `UPDATE events
       SET title = ?, event_date = ?, location = ?, banner_url = ?,
           min_fan = ?, max_fan = ?, status = ?
       WHERE id = ?`,
      [title, eventDate, location, bannerUrl, minFan, maxFan, status, eventId]
    );

    const [updatedRows] = await pool.query(
      'SELECT * FROM events WHERE id = ? LIMIT 1',
      [eventId]
    );

    return sendSuccess(res, 'Data event berhasil diperbarui.', updatedRows[0], 200);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint #10: DELETE /api/events/:id (Token: Admin)
 */
async function deleteEvent(req, res, next) {
  try {
    const eventId = Number(req.params.id);
    if (!eventId) {
      return sendError(res, 'ID event tidak valid.', 400);
    }

    const pool = getPool();
    const [result] = await pool.query('DELETE FROM events WHERE id = ?', [eventId]);

    if (result.affectedRows === 0) {
      return sendError(res, 'Event tidak ditemukan.', 404);
    }

    return sendSuccess(res, 'Event beserta data meja dan skor terkait berhasil dihapus.', null, 200);
  } catch (err) {
    return next(err);
  }
}

module.exports = {
  listEvents,
  getEventDetail,
  createEvent,
  updateEvent,
  deleteEvent,
};
