const { execFile } = require('child_process');
const app = require('./app');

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

app.listen(PORT, '0.0.0.0', () => {
  console.log(`REST API Mahjongyuks berjalan di http://localhost:${PORT}`);
  syncAdbReverse();
  setInterval(syncAdbReverse, 10000).unref();
});
