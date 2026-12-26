const { recalculateTotalsMap } = require('./hkosCalculator');

/**
 * Sinkronisasi ulang kolom total_score seluruh pemain di satu event menggunakan koneksi transaksi.
 * Menjamin leaderboard selalu akurat 100% baik setelah input, edit, maupun hapus skor/pemain.
 */
async function syncEventPlayerScores(conn, eventId) {
  const [players] = await conn.query(
    'SELECT id FROM players WHERE event_id = ?',
    [eventId]
  );

  if (players.length === 0) return;

  const [scoreRows] = await conn.query(
    `SELECT ms.win_type, ms.winner_player_id, ms.discarder_player_id,
            ms.points_delta, ms.loser_payment_each, ms.opponent_ids_json
     FROM match_scores ms
     INNER JOIN matches m ON m.id = ms.match_id
     WHERE m.event_id = ? AND m.status = 'completed'`,
    [eventId]
  );

  const totalsMap = recalculateTotalsMap(players, scoreRows);

  for (const [playerId, totalScore] of totalsMap.entries()) {
    await conn.query(
      'UPDATE players SET total_score = ? WHERE id = ?',
      [totalScore, playerId]
    );
  }
}

module.exports = {
  syncEventPlayerScores,
};
