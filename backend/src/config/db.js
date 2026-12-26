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

module.exports = {
  getPool,
  setPoolForTesting,
};
