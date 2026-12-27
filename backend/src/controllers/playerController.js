const { getPool } = require('../config/db');
const { syncEventPlayerScores } = require('../utils/scoreSync');
const { sendSuccess, sendError } = require('../utils/response');

const VALID_WINDS = ['East', 'South', 'West', 'North'];

/**
 * Pendukung Penetapan Pemain oleh Admin: GET /api/users/players (Token: Admin)
 * Mengambil daftar akun pemain terdaftar agar Admin bisa memilih nama pemain dengan cepat ke meja.
 */
async function listRegisteredUsers(_req, res, next) {
  try {
    const pool = getPool();
    const [users] = await pool.query(
      "SELECT id, name, email, role, avatar_url FROM users WHERE role = 'user' ORDER BY name ASC"
    );
    return sendSuccess(res, 'Daftar akun pemain terdaftar berhasil diambil.', users, 200);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint #11: GET /api/events/:id/players (Publik / Guest)
 */
async function listEventPlayers(req, res, next) {
  try {
    const eventId = Number(req.params.id);
    if (!eventId) {
      return sendError(res, 'ID event tidak valid.', 400);
    }

    const pool = getPool();
    const [events] = await pool.query('SELECT id FROM events WHERE id = ? LIMIT 1', [eventId]);
    if (events.length === 0) {
      return sendError(res, 'Event tidak ditemukan.', 404);
    }

    const [players] = await pool.query(
      `SELECT id, event_id, user_id, player_name, table_number, seat_wind, total_score
       FROM players
       WHERE event_id = ?
       ORDER BY table_number ASC, FIELD(seat_wind, 'East', 'South', 'West', 'North')`,
      [eventId]
    );

    return sendSuccess(res, 'Daftar pemain berhasil diambil.', players, 200);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint #12: POST /api/events/:id/players (Token: Admin)
 */
async function addPlayerToEvent(req, res, next) {
  try {
    const eventId = Number(req.params.id);
    const playerName = String(req.body.player_name || '').trim();
    const tableNumber = Number(req.body.table_number);
    const seatWind = String(req.body.seat_wind || '').trim();
    const userId = req.body.user_id ? Number(req.body.user_id) : null;

    if (!eventId) {
      return sendError(res, 'ID event tidak valid.', 400);
    }
    if (playerName.length < 2) {
      return sendError(res, 'Nama pemain minimal 2 karakter.', 400);
    }
    if (!Number.isInteger(tableNumber) || tableNumber < 1 || tableNumber > 30) {
      return sendError(res, 'Nomor meja harus berupa angka bulat antara 1 sampai 30.', 400);
    }
    if (!VALID_WINDS.includes(seatWind)) {
      return sendError(res, 'Kursi mata angin harus salah satu dari East, South, West, atau North.', 400);
    }

    const pool = getPool();
    const [events] = await pool.query('SELECT id, total_tables FROM events WHERE id = ? LIMIT 1', [eventId]);
    if (events.length === 0) {
      return sendError(res, 'Event tidak ditemukan.', 404);
    }

    if (tableNumber > Number(events[0].total_tables || 1)) {
      await pool.query('UPDATE events SET total_tables = ? WHERE id = ?', [tableNumber, eventId]);
    }

    const [seatTaken] = await pool.query(
      'SELECT player_name FROM players WHERE event_id = ? AND table_number = ? AND seat_wind = ? LIMIT 1',
      [eventId, tableNumber, seatWind]
    );
    if (seatTaken.length > 0) {
      return sendError(
        res,
        `Kursi ${seatWind} pada Meja ${tableNumber} sudah ditempati oleh ${seatTaken[0].player_name}.`,
        409
      );
    }

    const [nameTaken] = await pool.query(
      'SELECT table_number FROM players WHERE event_id = ? AND LOWER(player_name) = LOWER(?) LIMIT 1',
      [eventId, playerName]
    );
    if (nameTaken.length > 0) {
      return sendError(
        res,
        `Pemain bernama ${playerName} sudah terdaftar pada Meja ${nameTaken[0].table_number}.`,
        409
      );
    }

    const [result] = await pool.query(
      `INSERT INTO players (event_id, user_id, player_name, table_number, seat_wind, total_score)
       VALUES (?, ?, ?, ?, ?, 0)`,
      [eventId, userId, playerName, tableNumber, seatWind]
    );

    const [created] = await pool.query('SELECT * FROM players WHERE id = ? LIMIT 1', [result.insertId]);
    return sendSuccess(res, 'Pemain berhasil ditempatkan ke meja.', created[0], 201);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint #13: PUT /api/players/:id (Token: Admin)
 */
async function updatePlayer(req, res, next) {
  try {
    const playerId = Number(req.params.id);
    if (!playerId) {
      return sendError(res, 'ID pemain tidak valid.', 400);
    }

    const pool = getPool();
    const [existingRows] = await pool.query('SELECT * FROM players WHERE id = ? LIMIT 1', [playerId]);
    if (existingRows.length === 0) {
      return sendError(res, 'Data pemain tidak ditemukan.', 404);
    }

    const current = existingRows[0];
    const playerName = req.body.player_name !== undefined ? String(req.body.player_name).trim() : current.player_name;
    const tableNumber = req.body.table_number !== undefined ? Number(req.body.table_number) : Number(current.table_number);
    const seatWind = req.body.seat_wind !== undefined ? String(req.body.seat_wind).trim() : current.seat_wind;

    if (playerName.length < 2) {
      return sendError(res, 'Nama pemain minimal 2 karakter.', 400);
    }
    if (!Number.isInteger(tableNumber) || tableNumber < 1) {
      return sendError(res, 'Nomor meja harus berupa angka bulat minimal 1.', 400);
    }
    if (!VALID_WINDS.includes(seatWind)) {
      return sendError(res, 'Kursi mata angin harus salah satu dari East, South, West, atau North.', 400);
    }

    const [seatConflict] = await pool.query(
      `SELECT player_name FROM players
       WHERE event_id = ? AND table_number = ? AND seat_wind = ? AND id <> ? LIMIT 1`,
      [current.event_id, tableNumber, seatWind, playerId]
    );
    if (seatConflict.length > 0) {
      return sendError(
        res,
        `Kursi ${seatWind} pada Meja ${tableNumber} sudah ditempati oleh ${seatConflict[0].player_name}.`,
        409
      );
    }

    const [nameConflict] = await pool.query(
      `SELECT table_number FROM players
       WHERE event_id = ? AND LOWER(player_name) = LOWER(?) AND id <> ? LIMIT 1`,
      [current.event_id, playerName, playerId]
    );
    if (nameConflict.length > 0) {
      return sendError(
        res,
        `Pemain bernama ${playerName} sudah terdaftar pada Meja ${nameConflict[0].table_number}.`,
        409
      );
    }

    await pool.query(
      'UPDATE players SET player_name = ?, table_number = ?, seat_wind = ? WHERE id = ?',
      [playerName, tableNumber, seatWind, playerId]
    );
    await pool.query(
      'UPDATE events SET total_tables = GREATEST(total_tables, ?) WHERE id = ?',
      [tableNumber, current.event_id]
    );

    const [updated] = await pool.query('SELECT * FROM players WHERE id = ? LIMIT 1', [playerId]);
    return sendSuccess(res, 'Data kursi pemain berhasil diperbarui.', updated[0], 200);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint #14: DELETE /api/players/:id (Token: Admin)
 */
async function deletePlayer(req, res, next) {
  const pool = getPool();
  const conn = await pool.getConnection();
  try {
    const playerId = Number(req.params.id);
    if (!playerId) {
      conn.release();
      return sendError(res, 'ID pemain tidak valid.', 400);
    }

    await conn.beginTransaction();

    const [rows] = await conn.query('SELECT * FROM players WHERE id = ? LIMIT 1', [playerId]);
    if (rows.length === 0) {
      await conn.rollback();
      conn.release();
      return sendError(res, 'Data pemain tidak ditemukan.', 404);
    }

    const eventId = rows[0].event_id;

    // Hapus ronde yang melibatkan pemain tersebut agar saldo skor meja tetap konsisten
    const [involvedMatches] = await conn.query(
      `SELECT m.id, ms.opponent_ids_json, ms.winner_player_id, ms.discarder_player_id
       FROM matches m
       INNER JOIN match_scores ms ON ms.match_id = m.id
       WHERE m.event_id = ?`,
      [eventId]
    );

    for (const m of involvedMatches) {
      let oppIds = [];
      if (m.opponent_ids_json) {
        try {
          oppIds = JSON.parse(m.opponent_ids_json).map(Number);
        } catch (_) {
          oppIds = [];
        }
      }
      if (
        Number(m.winner_player_id) === playerId ||
        Number(m.discarder_player_id) === playerId ||
        oppIds.includes(playerId)
      ) {
        await conn.query('DELETE FROM matches WHERE id = ?', [m.id]);
      }
    }

    await conn.query('DELETE FROM players WHERE id = ?', [playerId]);
    await syncEventPlayerScores(conn, eventId);

    await conn.commit();
    conn.release();
    return sendSuccess(res, 'Pemain berhasil dihapus dari daftar meja.', null, 200);
  } catch (err) {
    await conn.rollback();
    conn.release();
    return next(err);
  }
}

/**
 * Endpoint #19: GET /api/events/:id/leaderboard?search= (Publik / Guest)
 */
async function getEventLeaderboard(req, res, next) {
  try {
    const eventId = Number(req.params.id);
    const search = String(req.query.search || '').trim().toLowerCase();

    if (!eventId) {
      return sendError(res, 'ID event tidak valid.', 400);
    }

    const pool = getPool();
    const [events] = await pool.query(
      'SELECT id, title, status, min_fan, max_fan FROM events WHERE id = ? LIMIT 1',
      [eventId]
    );
    if (events.length === 0) {
      return sendError(res, 'Event tidak ditemukan.', 404);
    }

    const [players] = await pool.query(
      `SELECT id, event_id, user_id, player_name, table_number, seat_wind, total_score
       FROM players
       WHERE event_id = ?
       ORDER BY total_score DESC, player_name ASC`,
      [eventId]
    );

    const ranked = players.map((p, index) => ({
      rank: index + 1,
      ...p,
    }));

    const filtered = search
      ? ranked.filter((p) => p.player_name.toLowerCase().includes(search))
      : ranked;

    return sendSuccess(
      res,
      'Data leaderboard berhasil diambil.',
      {
        event: events[0],
        leaderboard: filtered,
      },
      200
    );
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint Pendukung: GET /api/leaderboard?search= (Publik)
 * Akumulasi total poin keseluruhan pemain dari seluruh event tanpa mengubah struktur database.
 */
async function getGlobalLeaderboard(req, res, next) {
  try {
    const search = String(req.query.search || '').trim().toLowerCase();
    const pool = getPool();

    const [players] = await pool.query(
      'SELECT id, event_id, player_name, total_score FROM players ORDER BY id ASC'
    );
    const [winningScores] = await pool.query(
      "SELECT winner_player_id FROM match_scores WHERE win_type <> 'draw' AND winner_player_id IS NOT NULL"
    );

    const winsByPlayerId = new Map();
    for (const row of winningScores) {
      const pid = Number(row.winner_player_id);
      winsByPlayerId.set(pid, (winsByPlayerId.get(pid) || 0) + 1);
    }

    const grouped = new Map();
    for (const p of players) {
      const cleanName = String(p.player_name || '').trim();
      const key = cleanName.toLowerCase();
      if (!grouped.has(key)) {
        grouped.set(key, {
          player_name: cleanName,
          eventIds: new Set(),
          rounds_won: 0,
          total_score: 0,
        });
      }
      const bucket = grouped.get(key);
      bucket.eventIds.add(Number(p.event_id));
      bucket.total_score += Number(p.total_score || 0);
      bucket.rounds_won += winsByPlayerId.get(Number(p.id)) || 0;
    }

    const ranked = Array.from(grouped.values())
      .sort(
        (a, b) =>
          b.total_score - a.total_score ||
          b.rounds_won - a.rounds_won ||
          a.player_name.localeCompare(b.player_name)
      )
      .map((entry, idx) => ({
        rank: idx + 1,
        player_name: entry.player_name,
        events_played: entry.eventIds.size,
        rounds_won: entry.rounds_won,
        total_score: entry.total_score,
      }));

    const filtered = search
      ? ranked.filter((row) => row.player_name.toLowerCase().includes(search))
      : ranked;

    return sendSuccess(res, 'Leaderboard global komunitas berhasil diambil.', filtered, 200);
  } catch (err) {
    return next(err);
  }
}

module.exports = {
  listRegisteredUsers,
  listEventPlayers,
  addPlayerToEvent,
  updatePlayer,
  deletePlayer,
  getEventLeaderboard,
  getGlobalLeaderboard,
};
