const { getPool } = require('../config/db');
const { computeRoundResult } = require('../utils/hkosCalculator');
const { syncEventPlayerScores } = require('../utils/scoreSync');
const { sendSuccess, sendError } = require('../utils/response');

const VALID_WINDS = ['East', 'South', 'West', 'North'];

function formatScoreRow(row) {
  let opponentIds = [];
  if (row.opponent_ids_json) {
    try {
      opponentIds = JSON.parse(row.opponent_ids_json).map(Number);
    } catch (_) {
      opponentIds = [];
    }
  }
  return {
    id: row.score_id,
    match_id: row.match_id,
    event_id: row.event_id,
    table_number: row.table_number,
    round_number: row.round_number,
    wind_round: row.wind_round,
    win_type: row.win_type,
    winner_player_id: row.winner_player_id,
    winner_name: row.winner_name || null,
    discarder_player_id: row.discarder_player_id,
    discarder_name: row.discarder_name || null,
    fan_count: row.fan_count,
    points_delta: row.points_delta,
    loser_payment_each: row.loser_payment_each,
    opponent_ids: opponentIds,
    winning_hands: row.winning_hands || null,
    created_at: row.created_at,
  };
}

const SCORE_JOIN_SELECT = `
  SELECT ms.id AS score_id, ms.match_id, m.event_id, m.table_number, m.round_number,
         m.wind_round, ms.win_type, ms.winner_player_id, pw.player_name AS winner_name,
         ms.discarder_player_id, pd.player_name AS discarder_name,
         ms.fan_count, ms.points_delta, ms.loser_payment_each, ms.opponent_ids_json,
         ms.winning_hands, ms.created_at
  FROM match_scores ms
  INNER JOIN matches m ON m.id = ms.match_id
  LEFT JOIN players pw ON pw.id = ms.winner_player_id
  LEFT JOIN players pd ON pd.id = ms.discarder_player_id
`;

/**
 * Endpoint #15: GET /api/events/:id/scores?table_number= (Publik / Guest)
 */
async function listEventScores(req, res, next) {
  try {
    const eventId = Number(req.params.id);
    const tableFilter = req.query.table_number ? Number(req.query.table_number) : null;

    if (!eventId) {
      return sendError(res, 'ID event tidak valid.', 400);
    }

    const pool = getPool();
    const [events] = await pool.query('SELECT id FROM events WHERE id = ? LIMIT 1', [eventId]);
    if (events.length === 0) {
      return sendError(res, 'Event tidak ditemukan.', 404);
    }

    const params = [eventId];
    let tableClause = '';
    if (tableFilter) {
      tableClause = 'AND m.table_number = ?';
      params.push(tableFilter);
    }

    const [rows] = await pool.query(
      `${SCORE_JOIN_SELECT}
       WHERE m.event_id = ? AND m.status = 'completed' ${tableClause}
       ORDER BY ms.id DESC`,
      params
    );

    return sendSuccess(res, 'Riwayat skor permainan berhasil diambil.', rows.map(formatScoreRow), 200);
  } catch (err) {
    return next(err);
  }
}

/**
 * Endpoint #16: POST /api/events/:id/scores (Token: Admin)
 * Menghitung konversi Fan ke Poin HKOS secara otomatis & menyinkronkan skor pemain dalam transaksi.
 */
async function createEventScore(req, res, next) {
  const pool = getPool();
  const conn = await pool.getConnection();
  try {
    const eventId = Number(req.params.id);
    const tableNumber = Number(req.body.table_number);
    const windRound = String(req.body.wind_round || 'East').trim();
    const winType = String(req.body.win_type || '').trim().toLowerCase();

    if (!eventId) {
      conn.release();
      return sendError(res, 'ID event tidak valid.', 400);
    }
    if (!Number.isInteger(tableNumber) || tableNumber < 1) {
      conn.release();
      return sendError(res, 'Nomor meja tidak valid.', 400);
    }
    if (!VALID_WINDS.includes(windRound)) {
      conn.release();
      return sendError(res, 'Putaran angin harus berupa East, South, West, atau North.', 400);
    }

    await conn.beginTransaction();

    const [events] = await conn.query(
      'SELECT id, min_fan, max_fan FROM events WHERE id = ? LIMIT 1',
      [eventId]
    );
    if (events.length === 0) {
      await conn.rollback();
      conn.release();
      return sendError(res, 'Event tidak ditemukan.', 404);
    }

    const event = events[0];
    const [tablePlayers] = await conn.query(
      'SELECT id, player_name, seat_wind FROM players WHERE event_id = ? AND table_number = ?',
      [eventId, tableNumber]
    );

    let computed;
    try {
      computed = computeRoundResult({
        winType,
        fanCount: req.body.fan_count,
        winnerPlayerId: req.body.winner_player_id,
        discarderPlayerId: req.body.discarder_player_id,
        tablePlayers,
        minFan: Number(event.min_fan),
        maxFan: Number(event.max_fan),
      });
    } catch (calcErr) {
      await conn.rollback();
      conn.release();
      return sendError(res, calcErr.message, 400);
    }

    const [roundMax] = await conn.query(
      'SELECT COALESCE(MAX(round_number), 0) AS last_round FROM matches WHERE event_id = ? AND table_number = ?',
      [eventId, tableNumber]
    );
    const nextRoundNumber = Number(roundMax[0].last_round) + 1;

    const [matchResult] = await conn.query(
      `INSERT INTO matches (event_id, table_number, round_number, wind_round, status)
       VALUES (?, ?, ?, ?, 'completed')`,
      [eventId, tableNumber, nextRoundNumber, windRound]
    );

    const [scoreResult] = await conn.query(
      `INSERT INTO match_scores
         (match_id, winner_player_id, discarder_player_id, win_type, fan_count, points_delta, loser_payment_each, opponent_ids_json, winning_hands)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      [
        matchResult.insertId,
        computed.winnerId,
        computed.discarderId,
        winType,
        computed.effectiveFan,
        computed.pointsDelta,
        computed.loserPaymentEach,
        JSON.stringify(computed.opponentIds),
        winType === 'draw' ? null : (String(req.body.winning_hands || '').trim() || null),
      ]
    );

    await syncEventPlayerScores(conn, eventId);
    await conn.commit();

    const [createdRows] = await conn.query(
      `${SCORE_JOIN_SELECT} WHERE ms.id = ? LIMIT 1`,
      [scoreResult.insertId]
    );
    conn.release();

    return sendSuccess(res, 'Skor ronde berhasil dicatat dan poin pemain diperbarui.', formatScoreRow(createdRows[0]), 201);
  } catch (err) {
    await conn.rollback();
    conn.release();
    return next(err);
  }
}

/**
 * Endpoint #17: PUT /api/scores/:id (Token: Admin)
 */
async function updateScore(req, res, next) {
  const pool = getPool();
  const conn = await pool.getConnection();
  try {
    const scoreId = Number(req.params.id);
    if (!scoreId) {
      conn.release();
      return sendError(res, 'ID skor ronde tidak valid.', 400);
    }

    await conn.beginTransaction();

    const [existingRows] = await conn.query(
      `SELECT ms.id AS score_id, ms.match_id, ms.win_type, ms.fan_count,
              ms.winner_player_id, ms.discarder_player_id, ms.winning_hands,
              m.event_id, m.table_number, m.wind_round,
              e.min_fan, e.max_fan
       FROM match_scores ms
       INNER JOIN matches m ON m.id = ms.match_id
       INNER JOIN events e ON e.id = m.event_id
       WHERE ms.id = ?
       LIMIT 1`,
      [scoreId]
    );

    if (existingRows.length === 0) {
      await conn.rollback();
      conn.release();
      return sendError(res, 'Data skor ronde tidak ditemukan.', 404);
    }

    const current = existingRows[0];
    const tableNumber = req.body.table_number !== undefined ? Number(req.body.table_number) : Number(current.table_number);
    const windRound = req.body.wind_round !== undefined ? String(req.body.wind_round).trim() : current.wind_round;
    const winType = req.body.win_type !== undefined ? String(req.body.win_type).trim().toLowerCase() : current.win_type;

    if (!Number.isInteger(tableNumber) || tableNumber < 1) {
      await conn.rollback();
      conn.release();
      return sendError(res, 'Nomor meja tidak valid.', 400);
    }
    if (!VALID_WINDS.includes(windRound)) {
      await conn.rollback();
      conn.release();
      return sendError(res, 'Putaran angin harus berupa East, South, West, atau North.', 400);
    }

    const [tablePlayers] = await conn.query(
      'SELECT id, player_name, seat_wind FROM players WHERE event_id = ? AND table_number = ?',
      [current.event_id, tableNumber]
    );

    let computed;
    try {
      computed = computeRoundResult({
        winType,
        fanCount: req.body.fan_count !== undefined ? req.body.fan_count : current.fan_count,
        winnerPlayerId: req.body.winner_player_id !== undefined ? req.body.winner_player_id : current.winner_player_id,
        discarderPlayerId: req.body.discarder_player_id !== undefined ? req.body.discarder_player_id : current.discarder_player_id,
        tablePlayers,
        minFan: Number(current.min_fan),
        maxFan: Number(current.max_fan),
      });
    } catch (calcErr) {
      await conn.rollback();
      conn.release();
      return sendError(res, calcErr.message, 400);
    }

    await conn.query(
      'UPDATE matches SET table_number = ?, wind_round = ? WHERE id = ?',
      [tableNumber, windRound, current.match_id]
    );

    const winningHands = winType === 'draw'
      ? null
      : (req.body.winning_hands !== undefined
          ? (String(req.body.winning_hands || '').trim() || null)
          : current.winning_hands || null);

    await conn.query(
      `UPDATE match_scores
       SET winner_player_id = ?, discarder_player_id = ?, win_type = ?,
           fan_count = ?, points_delta = ?, loser_payment_each = ?, opponent_ids_json = ?,
           winning_hands = ?
       WHERE id = ?`,
      [
        computed.winnerId,
        computed.discarderId,
        winType,
        computed.effectiveFan,
        computed.pointsDelta,
        computed.loserPaymentEach,
        JSON.stringify(computed.opponentIds),
        winningHands,
        scoreId,
      ]
    );

    await syncEventPlayerScores(conn, current.event_id);
    await conn.commit();

    const [updatedRows] = await conn.query(
      `${SCORE_JOIN_SELECT} WHERE ms.id = ? LIMIT 1`,
      [scoreId]
    );
    conn.release();

    return sendSuccess(res, 'Skor ronde berhasil diperbarui dan klasemen disinkronkan.', formatScoreRow(updatedRows[0]), 200);
  } catch (err) {
    await conn.rollback();
    conn.release();
    return next(err);
  }
}

/**
 * Endpoint #18: DELETE /api/scores/:id (Token: Admin)
 */
async function deleteScore(req, res, next) {
  const pool = getPool();
  const conn = await pool.getConnection();
  try {
    const scoreId = Number(req.params.id);
    if (!scoreId) {
      conn.release();
      return sendError(res, 'ID skor ronde tidak valid.', 400);
    }

    await conn.beginTransaction();

    const [rows] = await conn.query(
      `SELECT ms.match_id, m.event_id
       FROM match_scores ms
       INNER JOIN matches m ON m.id = ms.match_id
       WHERE ms.id = ?
       LIMIT 1`,
      [scoreId]
    );

    if (rows.length === 0) {
      await conn.rollback();
      conn.release();
      return sendError(res, 'Data skor ronde tidak ditemukan.', 404);
    }

    const { match_id: matchId, event_id: eventId } = rows[0];
    await conn.query('DELETE FROM matches WHERE id = ?', [matchId]);
    await syncEventPlayerScores(conn, eventId);

    await conn.commit();
    conn.release();
    return sendSuccess(res, 'Skor ronde berhasil dihapus dan poin pemain telah dihitung ulang.', null, 200);
  } catch (err) {
    await conn.rollback();
    conn.release();
    return next(err);
  }
}

module.exports = {
  listEventScores,
  createEventScore,
  updateScore,
  deleteScore,
};
