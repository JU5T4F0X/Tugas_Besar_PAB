const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const app = require('../src/app');
const { setPoolForTesting } = require('../src/config/db');
const {
  discardBasePoints,
  zimoTotalPoints,
  computeRoundResult,
  recalculateTotalsMap,
} = require('../src/utils/hkosCalculator');

/**
 * Pool MySQL tiruan berbasis memori untuk menguji seluruh alur HTTP Express,
 * middleware JWT, RBAC Admin/User, revokasi logout, dan transaksi skor HKOS.
 */
function createInMemoryMysqlPool() {
  const state = {
    users: [
      {
        id: 1,
        name: 'Panitia Mahjongyuks',
        email: 'admin@mahjongyuks.id',
        password_hash: '$2a$10$AdonnOwkx8TcywZ/.6TwieE4XBbuLEPb1SAzChdxWK2pX56taCtcS',
        role: 'admin',
        avatar_url: null,
        created_at: '2026-12-20 10:00:00',
        updated_at: '2026-12-20 10:00:00',
      },
    ],
    events: [
      {
        id: 1,
        created_by: 1,
        title: 'Turnamen Akhir Tahun HKOS',
        event_date: '20 Des 2026',
        start_time: '13:00',
        end_time: '16:00',
        total_tables: 1,
        location: 'Mahjongyuks Club, Bandung',
        banner_url: null,
        min_fan: 3,
        max_fan: 10,
        status: 'ongoing',
        created_at: '2026-12-20 10:00:00',
      },
    ],
    players: [
      { id: 1, event_id: 1, user_id: null, player_name: 'Hendra Tan', table_number: 1, seat_wind: 'East', total_score: 0 },
      { id: 2, event_id: 1, user_id: null, player_name: 'Meilin Zhou', table_number: 1, seat_wind: 'South', total_score: 0 },
      { id: 3, event_id: 1, user_id: null, player_name: 'Arif Pratama', table_number: 1, seat_wind: 'West', total_score: 0 },
      { id: 4, event_id: 1, user_id: null, player_name: 'Sinta Halim', table_number: 1, seat_wind: 'North', total_score: 0 },
    ],
    matches: [],
    match_scores: [],
    revoked_tokens: new Set(),
    counters: { user: 2, event: 2, player: 5, match: 1, score: 1 },
  };

  async function query(sql, params = []) {
    const normalized = sql.replace(/\s+/g, ' ').trim();

    if (normalized === 'SELECT 1') {
      return [[{ 1: 1 }]];
    }

    if (normalized.startsWith('SELECT id FROM revoked_tokens')) {
      const exists = state.revoked_tokens.has(params[0]);
      return [exists ? [{ id: 1 }] : []];
    }

    if (normalized.startsWith('INSERT IGNORE INTO revoked_tokens')) {
      state.revoked_tokens.add(params[0]);
      return [{ affectedRows: 1 }];
    }

    if (normalized.startsWith('SELECT id FROM users WHERE email =')) {
      return [state.users.filter((u) => u.email === params[0])];
    }

    if (normalized.startsWith('SELECT id, name, email, password_hash, role, avatar_url FROM users WHERE email =')) {
      return [state.users.filter((u) => u.email === params[0])];
    }

    if (normalized.startsWith('INSERT INTO users')) {
      const id = state.counters.user++;
      state.users.push({
        id,
        name: params[0],
        email: params[1],
        password_hash: params[2],
        role: params[3],
        avatar_url: null,
        created_at: '2026-12-24 12:00:00',
        updated_at: '2026-12-24 12:00:00',
      });
      return [{ insertId: id }];
    }

    if (normalized.startsWith('SELECT id, name, email, role, avatar_url, created_at, updated_at FROM users WHERE id =')) {
      return [state.users.filter((u) => u.id === Number(params[0])).map(({ password_hash, ...rest }) => rest)];
    }

    if (normalized.startsWith('UPDATE users SET avatar_url =')) {
      const u = state.users.find((x) => x.id === Number(params[1]));
      if (u) u.avatar_url = params[0];
      return [{ affectedRows: u ? 1 : 0 }];
    }

    if (normalized.startsWith('UPDATE users SET name =')) {
      const u = state.users.find((x) => x.id === Number(params[1]));
      if (u) u.name = params[0];
      return [{ affectedRows: u ? 1 : 0 }];
    }

    if (normalized.startsWith("SELECT id, name, email, role, avatar_url FROM users WHERE role = 'user'")) {
      return [
        state.users
          .filter((u) => u.role === 'user')
          .map(({ password_hash, created_at, updated_at, ...rest }) => rest),
      ];
    }

    if (normalized.includes('FROM events e') && normalized.includes('GROUP BY e.id') && !normalized.includes('WHERE e.id = ?')) {
      let list = [...state.events];
      if (normalized.includes('e.title LIKE ?')) {
        const needle = String(params[0]).replace(/%/g, '').toLowerCase();
        list = list.filter(
          (e) => e.title.toLowerCase().includes(needle) || e.location.toLowerCase().includes(needle)
        );
      }
      const enriched = list.map((e) => {
        const evPlayers = state.players.filter((p) => p.event_id === e.id);
        const maxTable = evPlayers.reduce((m, p) => Math.max(m, p.table_number), 0);
        const evMatches = state.matches.filter((m) => m.event_id === e.id && m.status === 'completed');
        return {
          ...e,
          player_count: evPlayers.length,
          table_count: Math.max(e.total_tables || 1, maxTable),
          round_count: evMatches.length,
        };
      });
      return [enriched];
    }

    if (normalized.includes('FROM events e') && normalized.includes('WHERE e.id = ?')) {
      const e = state.events.find((x) => x.id === Number(params[0]));
      if (!e) return [[]];
      const evPlayers = state.players.filter((p) => p.event_id === e.id);
      const tables = new Set(evPlayers.map((p) => p.table_number));
      const evMatches = state.matches.filter((m) => m.event_id === e.id);
      return [[{ ...e, creator_name: 'Panitia Mahjongyuks', player_count: evPlayers.length, table_count: tables.size, round_count: evMatches.length }]];
    }

    if (normalized.startsWith('INSERT INTO events')) {
      const id = state.counters.event++;
      state.events.push({
        id,
        created_by: params[0],
        title: params[1],
        event_date: params[2],
        start_time: params[3],
        end_time: params[4],
        total_tables: params[5],
        location: params[6],
        banner_url: params[7],
        min_fan: params[8],
        max_fan: params[9],
        status: params[10],
        created_at: '2026-12-24 12:00:00',
      });
      return [{ insertId: id }];
    }

    if (normalized.startsWith('SELECT id, total_tables FROM events WHERE id =')) {
      return [state.events.filter((e) => e.id === Number(params[0]))];
    }

    if (normalized.startsWith('UPDATE events SET total_tables =')) {
      const targetId = Number(params[1]);
      const ev = state.events.find((x) => x.id === targetId);
      if (ev) {
        const nextVal = Number(params[0]);
        ev.total_tables = normalized.includes('GREATEST')
          ? Math.max(Number(ev.total_tables || 1), nextVal)
          : nextVal;
      }
      return [{ affectedRows: ev ? 1 : 0 }];
    }

    if (normalized.startsWith('SELECT * FROM events WHERE id =')) {
      return [state.events.filter((e) => e.id === Number(params[0]))];
    }

    if (normalized.startsWith('SELECT id, min_fan, max_fan FROM events WHERE id =')) {
      return [state.events.filter((e) => e.id === Number(params[0]))];
    }

    if (normalized.startsWith('SELECT id, title, status, min_fan, max_fan FROM events WHERE id =')) {
      return [state.events.filter((e) => e.id === Number(params[0]))];
    }

    if (normalized.startsWith('SELECT id FROM events WHERE id =')) {
      return [state.events.filter((e) => e.id === Number(params[0]))];
    }

    if (normalized.startsWith('SELECT id, player_name, seat_wind FROM players WHERE event_id =')) {
      return [
        state.players.filter(
          (p) => p.event_id === Number(params[0]) && p.table_number === Number(params[1])
        ),
      ];
    }

    if (normalized.startsWith('SELECT id FROM players WHERE event_id =')) {
      return [state.players.filter((p) => p.event_id === Number(params[0]))];
    }

    if (normalized.includes('ORDER BY total_score DESC, player_name ASC')) {
      const list = state.players
        .filter((p) => p.event_id === Number(params[0]))
        .sort((a, b) => b.total_score - a.total_score || a.player_name.localeCompare(b.player_name));
      return [list];
    }

    if (normalized.startsWith('SELECT COALESCE(MAX(round_number), 0)')) {
      const matching = state.matches.filter(
        (m) => m.event_id === Number(params[0]) && m.table_number === Number(params[1])
      );
      const max = matching.reduce((acc, m) => Math.max(acc, m.round_number), 0);
      return [[{ last_round: max }]];
    }

    if (normalized.startsWith('INSERT INTO matches')) {
      const id = state.counters.match++;
      state.matches.push({
        id,
        event_id: Number(params[0]),
        table_number: Number(params[1]),
        round_number: Number(params[2]),
        wind_round: params[3],
        status: 'completed',
        created_at: '2026-12-24 12:30:00',
      });
      return [{ insertId: id }];
    }

    if (normalized.startsWith('INSERT INTO match_scores')) {
      const id = state.counters.score++;
      state.match_scores.push({
        id,
        match_id: Number(params[0]),
        winner_player_id: params[1],
        discarder_player_id: params[2],
        win_type: params[3],
        fan_count: params[4],
        points_delta: params[5],
        loser_payment_each: params[6],
        opponent_ids_json: params[7],
        winning_hands: params[8] || null,
        created_at: '2026-12-24 12:30:00',
      });
      return [{ insertId: id }];
    }

    if (normalized.startsWith('SELECT ms.win_type, ms.winner_player_id')) {
      const eventId = Number(params[0]);
      const rows = state.match_scores
        .map((ms) => {
          const m = state.matches.find((x) => x.id === ms.match_id);
          return m && m.event_id === eventId && m.status === 'completed' ? ms : null;
        })
        .filter(Boolean);
      return [rows];
    }

    if (normalized.startsWith('UPDATE players SET total_score =')) {
      const p = state.players.find((x) => x.id === Number(params[1]));
      if (p) p.total_score = Number(params[0]);
      return [{ affectedRows: p ? 1 : 0 }];
    }

    if (normalized.includes('SELECT ms.id AS score_id')) {
      let joined = state.match_scores.map((ms) => {
        const m = state.matches.find((x) => x.id === ms.match_id);
        const pw = state.players.find((p) => p.id === ms.winner_player_id);
        const pd = state.players.find((p) => p.id === ms.discarder_player_id);
        return {
          score_id: ms.id,
          match_id: ms.match_id,
          event_id: m.event_id,
          table_number: m.table_number,
          round_number: m.round_number,
          wind_round: m.wind_round,
          win_type: ms.win_type,
          winner_player_id: ms.winner_player_id,
          winner_name: pw ? pw.player_name : null,
          discarder_player_id: ms.discarder_player_id,
          discarder_name: pd ? pd.player_name : null,
          fan_count: ms.fan_count,
          points_delta: ms.points_delta,
          loser_payment_each: ms.loser_payment_each,
          opponent_ids_json: ms.opponent_ids_json,
          winning_hands: ms.winning_hands || null,
          created_at: ms.created_at,
        };
      });
      if (normalized.includes('WHERE ms.id = ?')) {
        joined = joined.filter((r) => r.score_id === Number(params[0]));
      }
      return [joined];
    }

    throw new Error(`Query mock belum dipetakan: ${normalized}`);
  }

  return {
    query,
    async getConnection() {
      return {
        query,
        beginTransaction: async () => {},
        commit: async () => {},
        rollback: async () => {},
        release: () => {},
      };
    },
  };
}

test('HkosCalculator menghitung konversi Fan ke Poin akumulatif tanpa minus sesuai PRD FR-08', () => {
  assert.equal(discardBasePoints(3), 16);
  assert.equal(zimoTotalPoints(3), 24);
  assert.equal(discardBasePoints(5), 64);
  assert.equal(zimoTotalPoints(5), 96);
  assert.equal(discardBasePoints(8), 256);
  assert.equal(zimoTotalPoints(10), 384);

  const tablePlayers = [{ id: 1 }, { id: 2 }, { id: 3 }, { id: 4 }];
  const zimo = computeRoundResult({
    winType: 'zimo',
    fanCount: 4,
    winnerPlayerId: 1,
    discarderPlayerId: null,
    tablePlayers,
    minFan: 3,
    maxFan: 10,
  });
  assert.equal(zimo.pointsDelta, 48);
  assert.equal(zimo.loserPaymentEach, 0);
  assert.deepEqual(zimo.opponentIds, [2, 3, 4]);

  const discard = computeRoundResult({
    winType: 'discard',
    fanCount: 4,
    winnerPlayerId: 2,
    discarderPlayerId: 4,
    tablePlayers,
    minFan: 3,
    maxFan: 10,
  });
  assert.equal(discard.pointsDelta, 32);
  assert.equal(discard.loserPaymentEach, 0);
  assert.equal(discard.discarderId, 4);

  const totals = recalculateTotalsMap(tablePlayers, [
    {
      win_type: 'zimo',
      winner_player_id: 1,
      discarder_player_id: null,
      points_delta: 48,
      loser_payment_each: 0,
      opponent_ids_json: '[2,3,4]',
    },
    {
      win_type: 'discard',
      winner_player_id: 2,
      discarder_player_id: 4,
      points_delta: 32,
      loser_payment_each: 0,
      opponent_ids_json: '[4]',
    },
  ]);
  assert.equal(totals.get(1), 48);
  assert.equal(totals.get(2), 32);
  assert.equal(totals.get(3), 0);
  assert.equal(totals.get(4), 0);
});

test('Integrasi HTTP Express: Auth, RBAC, Multipart Upload, Skoring HKOS, Leaderboard, & Logout', async () => {
  setPoolForTesting(createInMemoryMysqlPool());
  const server = app.listen(0);
  const port = server.address().port;
  const base = `http://127.0.0.1:${port}`;
  const uploadedFiles = [];

  try {
    // 1. Register menolak kata kunci "admin"
    const badReg = await fetch(`${base}/api/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name: 'Tes Admin', email: 'tes.admin@mail.com', password: 'password123' }),
    });
    assert.equal(badReg.status, 400);
    const badRegJson = await badReg.json();
    assert.equal(badRegJson.success, false);

    // 2. Register pemain baru berhasil (hash bcrypt + token)
    const regRes = await fetch(`${base}/api/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name: 'Denis Hendri', email: 'denis@mahjongyuks.id', password: 'password123' }),
    });
    assert.equal(regRes.status, 201);
    const regJson = await regRes.json();
    assert.equal(regJson.success, true);
    const userToken = regJson.data.token;
    assert.ok(userToken);

    // 3. Pemain biasa ditolak (403) saat mengakses endpoint khusus Admin
    const forbiddenRes = await fetch(`${base}/api/events`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${userToken}`,
      },
      body: JSON.stringify({ title: 'Event Ilegal', event_date: '1 Jan 2027', location: 'Bandung' }),
    });
    assert.equal(forbiddenRes.status, 403);

    // 4. Login Admin menggunakan hash bcrypt dari mahjongyuks.sql
    const adminLoginRes = await fetch(`${base}/api/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: 'admin@mahjongyuks.id', password: 'password123' }),
    });
    assert.equal(adminLoginRes.status, 200);
    const adminLoginJson = await adminLoginRes.json();
    const adminToken = adminLoginJson.data.token;
    assert.equal(adminLoginJson.data.user.role, 'admin');

    // 4b. Validasi menolak jam selesai lebih awal dari jam mulai
    const invalidTimeRes = await fetch(`${base}/api/events`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${adminToken}`,
      },
      body: JSON.stringify({
        title: 'Sesi Jam Terbalik',
        event_date: '14 Feb 2027',
        start_time: '16:00',
        end_time: '13:00',
        total_tables: 2,
        location: 'Dago Tea House, Bandung',
      }),
    });
    assert.equal(invalidTimeRes.status, 400);

    // 5. Admin membuat event baru beserta jam 24h, jumlah meja, & unggah gambar Banner (Multipart)
    const form = new FormData();
    form.append('title', 'Liga Musim Semi HKOS');
    form.append('event_date', '14 Feb 2027');
    form.append('start_time', '13:00');
    form.append('end_time', '16:30');
    form.append('total_tables', '3');
    form.append('location', 'Dago Tea House, Bandung');
    form.append('min_fan', '3');
    form.append('max_fan', '8');
    form.append('status', 'upcoming');
    form.append('banner', new Blob([Buffer.from('fake-png-bytes')], { type: 'image/png' }), 'banner.png');

    const createEvRes = await fetch(`${base}/api/events`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${adminToken}` },
      body: form,
    });
    assert.equal(createEvRes.status, 201);
    const createEvJson = await createEvRes.json();
    assert.equal(createEvJson.data.start_time, '13:00');
    assert.equal(createEvJson.data.end_time, '16:30');
    assert.equal(createEvJson.data.total_tables, 3);
    assert.ok(createEvJson.data.banner_url.includes('/uploads/banners/'));
    const savedFilename = path.basename(createEvJson.data.banner_url);
    uploadedFiles.push(path.resolve(__dirname, '../uploads/banners', savedFilename));

    // 6. Guest / Publik mencari event dengan ?search=Dago
    const searchRes = await fetch(`${base}/api/events?search=Dago`);
    const searchJson = await searchRes.json();
    assert.equal(searchJson.success, true);
    assert.equal(searchJson.data.length, 1);
    assert.equal(searchJson.data[0].title, 'Liga Musim Semi HKOS');

    // 7. Admin mencatat skor ronde 5 Fan Zimo di Meja 1 Event 1 (+96 untuk pemenang, -32 lawan)
    const scoreRes = await fetch(`${base}/api/events/1/scores`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${adminToken}`,
      },
      body: JSON.stringify({
        table_number: 1,
        wind_round: 'East',
        win_type: 'zimo',
        winner_player_id: 2,
        fan_count: 5,
        winning_hands: 'small_three_dragons',
      }),
    });
    assert.equal(scoreRes.status, 201);
    const scoreJson = await scoreRes.json();
    assert.equal(scoreJson.data.points_delta, 96);
    assert.equal(scoreJson.data.winner_name, 'Meilin Zhou');
    assert.equal(scoreJson.data.winning_hands, 'small_three_dragons');

    // 8. Guest / Publik membaca Leaderboard + Search nama pemain (?search=Meilin)
    const lbRes = await fetch(`${base}/api/events/1/leaderboard?search=Meilin`);
    const lbJson = await lbRes.json();
    assert.equal(lbJson.success, true);
    assert.equal(lbJson.data.leaderboard.length, 1);
    assert.equal(lbJson.data.leaderboard[0].rank, 1);
    assert.equal(lbJson.data.leaderboard[0].total_score, 96);

    // 9. Logout merevokasi token sehingga akses /api/profile berikutnya ditolak (401)
    const logoutRes = await fetch(`${base}/api/auth/logout`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${userToken}` },
    });
    assert.equal(logoutRes.status, 200);

    const afterLogoutProfile = await fetch(`${base}/api/profile`, {
      headers: { Authorization: `Bearer ${userToken}` },
    });
    assert.equal(afterLogoutProfile.status, 401);
  } finally {
    server.close();
    for (const f of uploadedFiles) {
      if (fs.existsSync(f)) fs.unlinkSync(f);
    }
  }
});
