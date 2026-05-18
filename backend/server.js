//const express = require('express');
//const cors = require('cors');
//const sqlite3 = require('sqlite3').verbose();
//
//const app = express();
//app.use(cors());
//app.use(express.json());
//
//const db = new sqlite3.Database('./bindings.db');
//
//db.run(`CREATE TABLE IF NOT EXISTS user_bindings (
//  user_id TEXT PRIMARY KEY,
//  device_hash TEXT NOT NULL,
//  sim_hash TEXT NOT NULL,
//  sim_operator TEXT NOT NULL,
//  phone_number TEXT,
//  bound_at INTEGER NOT NULL
//)`);
//
//db.run(`CREATE TABLE IF NOT EXISTS otp_codes (
//  phone_number TEXT PRIMARY KEY,
//  otp_code TEXT NOT NULL,
//  expires_at INTEGER NOT NULL
//)`);
//
//// MODIFIED: Send default OTP "123456" instead of random
//app.post('/api/send-otp', (req, res) => {
//  const { phoneNumber } = req.body;
//
//  // CHANGE THIS LINE: Use fixed OTP "123456" instead of random
//  const otp = "123456";  // ← Default OTP for testing
//  const expiresAt = Date.now() + 5 * 60000; // 5 minutes expiry
//
//  db.run('INSERT OR REPLACE INTO otp_codes (phone_number, otp_code, expires_at) VALUES (?, ?, ?)',
//    [phoneNumber, otp, expiresAt]);
//
//  console.log(`📱 OTP for ${phoneNumber}: ${otp}`);
//  res.json({ success: true, message: 'OTP sent', otp: otp });
//});
//
//// This endpoint remains the same - it will verify "123456"
//app.post('/api/verify-otp', (req, res) => {
//  const { phoneNumber, otp } = req.body;
//
//  db.get('SELECT * FROM otp_codes WHERE phone_number = ? AND otp_code = ?', [phoneNumber, otp], (err, row) => {
//    if (!row || row.expires_at < Date.now()) {
//      return res.json({ success: false, message: 'Invalid or expired OTP' });
//    }
//    db.run('DELETE FROM otp_codes WHERE phone_number = ?', [phoneNumber]);
//    res.json({ success: true, message: 'OTP verified' });
//  });
//});
//
//app.post('/api/register-binding', (req, res) => {
//  const { userId, deviceHash, simHash, simOperator, phoneNumber } = req.body;
//
//  db.run(`INSERT OR REPLACE INTO user_bindings
//    (user_id, device_hash, sim_hash, sim_operator, phone_number, bound_at)
//    VALUES (?, ?, ?, ?, ?, ?)`,
//    [userId, deviceHash, simHash, simOperator, phoneNumber, Date.now()],
//    (err) => {
//      if (err) return res.json({ success: false, message: err.message });
//      res.json({ success: true, message: 'Binding saved' });
//    });
//});
//
//app.post('/api/verify-binding', (req, res) => {
//  const { userId, deviceHash, simHash, simOperator } = req.body;
//
//  db.get('SELECT * FROM user_bindings WHERE user_id = ?', [userId], (err, row) => {
//    if (!row) {
//      return res.json({ success: false, message: 'No binding found', needsRegistration: true });
//    }
//
//    const deviceMatch = row.device_hash === deviceHash;
//    const simMatch = row.sim_hash === simHash || row.sim_operator === simOperator;
//
//    if (deviceMatch && simMatch) {
//      res.json({ success: true, message: '✅ Verified!', verified: true });
//    } else if (!deviceMatch && !simMatch) {
//      res.json({ success: false, message: '❌ Device and SIM mismatch!', deviceMismatch: true, simMismatch: true });
//    } else if (!deviceMatch) {
//      res.json({ success: false, message: '❌ Device mismatch!', deviceMismatch: true });
//    } else {
//      res.json({ success: false, message: '⚠️ SIM changed! Re-authenticate', simMismatch: true, needsReAuth: true });
//    }
//  });
//});
//
//app.listen(3000, () => {
//  console.log('🚀 Server running on http://localhost:3000');
//  console.log('💡 Default OTP is: 123456');
//});

const express = require('express');
const cors = require('cors');

const app = express();
app.use(cors());
app.use(express.json());

// In-memory storage (simple objects)
const bindings = new Map();
const otps = new Map();

app.post('/api/send-otp', (req, res) => {
  const { phoneNumber } = req.body;
  const otp = "123456";
  otps.set(phoneNumber, { otp, expiresAt: Date.now() + 300000 });
  console.log(`📱 OTP for ${phoneNumber}: ${otp}`);
  res.json({ success: true, message: 'OTP sent', otp: otp });
});

app.post('/api/verify-otp', (req, res) => {
  const { phoneNumber, otp } = req.body;
  const record = otps.get(phoneNumber);
  if (!record || record.otp !== otp || record.expiresAt < Date.now()) {
    return res.json({ success: false, message: 'Invalid or expired OTP' });
  }
  otps.delete(phoneNumber);
  res.json({ success: true, message: 'OTP verified' });
});

app.post('/api/register-binding', (req, res) => {
  const { userId, deviceHash, simHash, simOperator, phoneNumber } = req.body;
  bindings.set(userId, { deviceHash, simHash, simOperator, phoneNumber, boundAt: Date.now() });
  res.json({ success: true, message: 'Binding saved' });
});

app.post('/api/verify-binding', (req, res) => {
  const { userId, deviceHash, simHash, simOperator } = req.body;
  const binding = bindings.get(userId);
  if (!binding) {
    return res.json({ success: false, message: 'No binding found', needsRegistration: true });
  }
  const deviceMatch = binding.deviceHash === deviceHash;
  const simMatch = binding.simHash === simHash || binding.simOperator === simOperator;
  if (deviceMatch && simMatch) {
    res.json({ success: true, message: '✅ Verified!', verified: true });
  } else {
    res.json({ success: false, message: 'Mismatch!', deviceMismatch: !deviceMatch, simMismatch: !simMatch });
  }
});

app.listen(3000, '0.0.0.0', () => {
  console.log('🚀 Server running on http://localhost:3000');
  console.log('💡 Default OTP: 123456');
  console.log('📦 Using in-memory storage');
});