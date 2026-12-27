/**
 * Kalkulator poin akumulatif Mahjongyuks (Hong Kong Style - Non-Judi / Tanpa Minus).
 * Pemenang mendapat poin penuh (Zimo = 1,5x Discard), sedangkan pemain lain tetap 0 (tidak dikurangi).
 * Selaras 100% dengan HkosCalculator di aplikasi Android.
 */
function discardBasePoints(fan) {
  if (fan <= 0) return 2;
  if (fan === 1) return 4;
  if (fan === 2) return 8;
  if (fan === 3) return 16;
  if (fan === 4) return 32;
  if (fan === 5) return 64;
  if (fan === 6) return 96;
  if (fan === 7) return 128;
  return 256; // 8-13 Fan (Limit)
}

function zimoTotalPoints(fan) {
  return (discardBasePoints(fan) * 3) / 2;
}

/**
 * Validasi dan hitung hasil poin satu ronde sebelum disimpan ke tabel matches & match_scores.
 */
function computeRoundResult({
  winType,
  fanCount,
  winnerPlayerId,
  discarderPlayerId,
  tablePlayers,
  minFan,
  maxFan,
}) {
  const validWinTypes = ['zimo', 'discard', 'draw'];
  if (!validWinTypes.includes(winType)) {
    throw new Error('Tipe hasil ronde harus berupa zimo, discard, atau draw.');
  }

  if (!Array.isArray(tablePlayers) || tablePlayers.length < 4) {
    throw new Error('Meja harus terisi lengkap 4 pemain (Timur, Selatan, Barat, Utara) sebelum mencatat skor ronde.');
  }

  const playerIds = tablePlayers.map((p) => Number(p.id));

  if (winType === 'draw') {
    return {
      winnerId: null,
      discarderId: null,
      effectiveFan: 0,
      pointsDelta: 0,
      loserPaymentEach: 0,
      opponentIds: [],
    };
  }

  const winId = Number(winnerPlayerId);
  if (!winId || !playerIds.includes(winId)) {
    throw new Error('Pemenang harus dipilih dari pemain yang duduk di meja tersebut.');
  }

  const numericFan = Number(fanCount);
  if (!Number.isInteger(numericFan) || numericFan < minFan || numericFan > maxFan) {
    throw new Error(`Jumlah Fan harus berupa angka bulat di antara ${minFan} sampai ${maxFan} Fan.`);
  }

  if (winType === 'discard') {
    const discId = Number(discarderPlayerId);
    if (!discId || !playerIds.includes(discId)) {
      throw new Error('Pemain pembuang ubin (Discarder) harus dipilih dari meja yang sama.');
    }
    if (discId === winId) {
      throw new Error('Pemenang dan Discarder tidak boleh pemain yang sama.');
    }
    const base = discardBasePoints(numericFan);
    return {
      winnerId: winId,
      discarderId: discId,
      effectiveFan: numericFan,
      pointsDelta: base,
      loserPaymentEach: 0,
      opponentIds: [discId],
    };
  }

  // winType === 'zimo' (akumulatif: pemenang mendapat poin penuh, lawan tidak dikurangi)
  const opponents = playerIds.filter((id) => id !== winId);
  const winnerGain = zimoTotalPoints(numericFan);
  return {
    winnerId: winId,
    discarderId: null,
    effectiveFan: numericFan,
    pointsDelta: winnerGain,
    loserPaymentEach: 0,
    opponentIds: opponents,
  };
}

/**
 * Hitung ulang total_score seluruh pemain di suatu event secara akumulatif (tanpa nilai minus).
 */
function recalculateTotalsMap(players, scoreRows) {
  const totals = new Map();
  for (const player of players) {
    totals.set(Number(player.id), 0);
  }

  for (const row of scoreRows) {
    if (row.win_type === 'draw') continue;

    const winnerId = row.winner_player_id ? Number(row.winner_player_id) : null;
    const delta = Number(row.points_delta || 0);

    if (winnerId !== null && totals.has(winnerId) && delta > 0) {
      totals.set(winnerId, totals.get(winnerId) + delta);
    }
  }

  return totals;
}

module.exports = {
  discardBasePoints,
  zimoTotalPoints,
  computeRoundResult,
  recalculateTotalsMap,
};
