const { execFile } = require('child_process');
const app = require('./app');
const { ensureSchemaUpToDate } = require('./config/db');

const PORT = Number(process.env.PORT || 3000);

function syncAdbReverse() {
  const adbCandidates = [
    process.env.ANDROID_HOME ? `${process.env.ANDROID_HOME}/platform-tools/adb` : null,
    '/home/dexter/Android/Sdk/platform-tools/adb',
    'adb',
  ].filter(Boolean);

  for (const adbBin of adbCandidates) {
    execFile(adbBin, ['reverse', `tcp:${PORT}`, `tcp:${PORT}`], () => {});
  }
}

async function startServer() {
  try {
    await ensureSchemaUpToDate();
  } catch (err) {
    console.warn('[DB Migration Warning] Gagal memeriksa migrasi kolom events:', err.message);
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`REST API Mahjongyuks berjalan di http://localhost:${PORT}`);
    syncAdbReverse();
    setInterval(syncAdbReverse, 10000).unref();
  });
}

startServer();
