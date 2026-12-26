const app = require('./app');

const PORT = Number(process.env.PORT || 3000);

app.listen(PORT, '0.0.0.0', () => {
  console.log(`REST API Mahjongyuks berjalan di http://localhost:${PORT}`);
  console.log(`Untuk Android Emulator, gunakan base URL: http://10.0.2.2:${PORT}/`);
});
