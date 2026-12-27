const path = require('path');
const dotenv = require('dotenv');
const mysql = require('mysql2/promise');

dotenv.config({ path: path.resolve(__dirname, '../../.env') });

let pool = mysql.createPool({
  host: process.env.DB_HOST || '127.0.0.1',
  port: Number(process.env.DB_PORT || 3306),
  user: process.env.DB_USER || 'root',
  password: process.env.DB_PASSWORD || '',
  database: process.env.DB_NAME || 'pab_skoring_mahjongyuks',
  waitForConnections: true,
  connectionLimit: 10,
  queueLimit: 0,
});

function getPool() {
  return pool;
}

function setPoolForTesting(customPool) {
  pool = customPool;
}

/**
 * Memastikan kolom jadwal jam (start_time, end_time) dan jumlah meja (total_tables)
 * tersedia pada tabel events di database lokal tanpa menghapus data pengguna yang sudah ada.
 */
async function ensureSchemaUpToDate() {
  const activePool = getPool();
  const [cols] = await activePool.query(
    `SELECT COLUMN_NAME
     FROM INFORMATION_SCHEMA.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'events'`
  );
  const existing = new Set(cols.map((c) => c.COLUMN_NAME));

  if (!existing.has('start_time')) {
    await activePool.query(
      "ALTER TABLE events ADD COLUMN start_time VARCHAR(10) NOT NULL DEFAULT '13:00' AFTER event_date"
    );
  }
  if (!existing.has('end_time')) {
    await activePool.query(
      "ALTER TABLE events ADD COLUMN end_time VARCHAR(10) NOT NULL DEFAULT '16:00' AFTER start_time"
    );
  }
  if (!existing.has('total_tables')) {
    await activePool.query(
      'ALTER TABLE events ADD COLUMN total_tables INT NOT NULL DEFAULT 1 AFTER end_time'
    );
  }

  const [scoreCols] = await activePool.query(
    `SELECT COLUMN_NAME
     FROM INFORMATION_SCHEMA.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'match_scores'`
  );
  const existingScoreCols = new Set(scoreCols.map((c) => c.COLUMN_NAME));
  if (!existingScoreCols.has('winning_hands')) {
    await activePool.query(
      'ALTER TABLE match_scores ADD COLUMN winning_hands VARCHAR(512) DEFAULT NULL AFTER opponent_ids_json'
    );
  }
}

module.exports = {
  getPool,
  setPoolForTesting,
  ensureSchemaUpToDate,
};
