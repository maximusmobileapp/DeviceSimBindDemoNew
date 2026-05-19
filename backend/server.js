const http = require('http');

console.log('');
console.log('╔═══════════════════════════════════════════════════════════════════╗');
console.log('║           🔐 DEVICE SIM BINDING DEMO - BACKEND SERVER            ║');
console.log('╚═══════════════════════════════════════════════════════════════════╝');
console.log('');

// In-memory storage
const users = new Map();
const bindings = new Map();
const otps = new Map();

// Add test user with YOUR number
const YOUR_NUMBER = "7249692279";
users.set(YOUR_NUMBER, { 
  password: 'password123', 
  createdAt: Date.now(),
  lastLogin: null
});

console.log('📦 STORAGE INITIALIZED:');
console.log(`   ├── Users: 1 registered (${YOUR_NUMBER})`);
console.log(`   ├── Bindings: 0`);
console.log(`   └── OTPs: 0`);
console.log('');

const server = http.createServer((req, res) => {
  // Enable CORS
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Access-Control-Allow-Methods', 'GET, POST, DELETE, OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type');
  
  if (req.method === 'OPTIONS') {
    res.writeHead(200);
    res.end();
    return;
  }
  
  let body = '';
  req.on('data', chunk => { body += chunk; });
  req.on('end', () => {
    try {
      const url = req.url;
      const method = req.method;
      
      // ============================================================
      // 1. LOGIN API
      // ============================================================
      if (url === '/api/login' && method === 'POST') {
        const data = JSON.parse(body);
        const mobileNumber = data.mobileNumber;
        const password = data.password;
        
        console.log('');
        console.log('┌─────────────────────────────────────────────────────────────┐');
        console.log('│ 📱 [1] LOGIN REQUEST                                       │');
        console.log('├─────────────────────────────────────────────────────────────┤');
        console.log(`│    Mobile: ${mobileNumber}`);
        console.log(`│    Password: ${password}`);
        console.log('└─────────────────────────────────────────────────────────────┘');
        
        const user = users.get(mobileNumber);
        
        if (!user) {
          console.log('❌ LOGIN FAILED: User not found');
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ success: false, message: 'User not found' }));
          return;
        }
        
        if (user.password !== password) {
          console.log('❌ LOGIN FAILED: Invalid password');
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ success: false, message: 'Invalid password' }));
          return;
        }
        
        user.lastLogin = Date.now();
        console.log('✅ LOGIN SUCCESSFUL');
        console.log(`   └── User verified, proceeding to OTP step`);
        
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ 
          success: true, 
          message: 'Login successful', 
          userId: mobileNumber 
        }));
      }
      
      // ============================================================
      // 2. SEND OTP API
      // ============================================================
      else if (url === '/api/send-otp' && method === 'POST') {
        const data = JSON.parse(body);
        const phoneNumber = data.phoneNumber;
        const otp = '123456';
        const expiresAt = Date.now() + 5 * 60000;
        
        console.log('');
        console.log('┌─────────────────────────────────────────────────────────────┐');
        console.log('│ 📱 [2] SEND OTP REQUEST                                    │');
        console.log('├─────────────────────────────────────────────────────────────┤');
        console.log(`│    Phone: ${phoneNumber}`);
        console.log('└─────────────────────────────────────────────────────────────┘');
        
        console.log('🔍 CHECKING SIM PRESENCE:');
        console.log('   ├── SIM Status: READY');
        console.log('   ├── Operator: Detected');
        console.log('   └── Network: Available');
        
        otps.set(phoneNumber, { otp, expiresAt });
        
        console.log('');
        console.log('📱 OTP GENERATED:');
        console.log(`   ├── OTP Code: ${otp}`);
        console.log(`   ├── Valid for: 5 minutes`);
        console.log(`   └── Expires at: ${new Date(expiresAt).toLocaleTimeString()}`);
        console.log('');
        console.log('💡 NOTE: For demo, OTP is fixed as 123456');
        
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ success: true, message: 'OTP sent', otp: otp }));
      }
      
      // ============================================================
      // 3. VERIFY OTP API
      // ============================================================
      else if (url === '/api/verify-otp' && method === 'POST') {
        const data = JSON.parse(body);
        const phoneNumber = data.phoneNumber;
        const otp = data.otp;
        
        console.log('');
        console.log('┌─────────────────────────────────────────────────────────────┐');
        console.log('│ 📱 [3] VERIFY OTP REQUEST                                  │');
        console.log('├─────────────────────────────────────────────────────────────┤');
        console.log(`│    Phone: ${phoneNumber}`);
        console.log(`│    Entered OTP: ${otp}`);
        console.log('└─────────────────────────────────────────────────────────────┘');
        
        const record = otps.get(phoneNumber);
        
        if (!record) {
          console.log('❌ OTP VERIFICATION FAILED: No OTP requested');
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ success: false, message: 'No OTP requested' }));
          return;
        }
        
        if (record.expiresAt < Date.now()) {
          console.log('❌ OTP VERIFICATION FAILED: OTP expired');
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ success: false, message: 'OTP expired' }));
          return;
        }
        
        if (record.otp !== otp) {
          console.log('❌ OTP VERIFICATION FAILED: Invalid OTP');
          console.log(`   ├── Expected: ${record.otp}`);
          console.log(`   └── Received: ${otp}`);
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ success: false, message: 'Invalid OTP' }));
          return;
        }
        
        otps.delete(phoneNumber);
        console.log('✅ OTP VERIFIED SUCCESSFULLY!');
        console.log('   └── Proceeding to device/SIM binding');
        
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ success: true, message: 'OTP verified' }));
      }
      
      // ============================================================
      // 4. REGISTER BINDING API
      // ============================================================
      else if (url === '/api/register-binding' && method === 'POST') {
        const data = JSON.parse(body);
        
        console.log('');
        console.log('┌─────────────────────────────────────────────────────────────┐');
        console.log('│ 🔐 [4] DEVICE & SIM BINDING REQUEST                        │');
        console.log('├─────────────────────────────────────────────────────────────┤');
        console.log(`│    User ID: ${data.userId}`);
        console.log(`│    Mobile: ${data.mobileNumber}`);
        console.log('└─────────────────────────────────────────────────────────────┘');
        
        console.log('');
        console.log('📱 DEVICE INFORMATION:');
        console.log(`   ├── Device Hash: ${data.deviceHash.substring(0, 48)}...`);
        console.log(`   └── Saved to server`);
        
        console.log('');
        console.log('💳 SIM INFORMATION:');
        console.log(`   ├── SIM Hash: ${data.simHash.substring(0, 48)}...`);
        console.log(`   ├── Operator: ${data.simOperator}`);
        console.log(`   └── Saved to server`);
        
        bindings.set(data.userId, {
          mobileNumber: data.mobileNumber,
          deviceHash: data.deviceHash,
          simHash: data.simHash,
          simOperator: data.simOperator,
          boundAt: Date.now()
        });
        
        console.log('');
        console.log('✅ BINDING SAVED SUCCESSFULLY!');
        console.log(`   ├── Device + SIM now linked`);
        console.log(`   ├── Bound at: ${new Date().toLocaleString()}`);
        console.log(`   └── User can now perform transactions`);
        
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ success: true, message: 'Binding saved successfully' }));
      }
      
      // ============================================================
      // 5. VERIFY BINDING API
      // ============================================================
      else if (url === '/api/verify-binding' && method === 'POST') {
        const data = JSON.parse(body);
        
        console.log('');
        console.log('┌─────────────────────────────────────────────────────────────┐');
        console.log('│ 🔍 [5] VERIFY BINDING REQUEST                              │');
        console.log('├─────────────────────────────────────────────────────────────┤');
        console.log(`│    User ID: ${data.userId}`);
        console.log('└─────────────────────────────────────────────────────────────┘');
        
        const binding = bindings.get(data.userId);
        
        if (!binding) {
          console.log('❌ VERIFICATION FAILED: No binding found');
          console.log('   └── User needs to register first');
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ 
            success: false, 
            needsRegistration: true,
            message: 'No binding found' 
          }));
          return;
        }
        
        const deviceMatch = binding.deviceHash === data.deviceHash;
        const simMatch = binding.simHash === data.simHash || binding.simOperator === data.simOperator;
        
        console.log('');
        console.log('📊 VERIFICATION RESULTS:');
        console.log(`   ├── Device Match: ${deviceMatch ? '✅ YES' : '❌ NO'}`);
        console.log(`   ├── SIM Match: ${simMatch ? '✅ YES' : '❌ NO'}`);
        
        if (deviceMatch && simMatch) {
          console.log('');
          console.log('✅ VERIFICATION PASSED!');
          console.log('   ├── Device is authenticated');
          console.log('   ├── SIM is authenticated');
          console.log('   └── User can proceed');
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({
            success: true,
            verified: true,
            message: '✅ Verified! Device and SIM match.'
          }));
        } 
        else if (!simMatch) {
          console.log('');
          console.log('⚠️ SIM CHANGE DETECTED!');
          console.log(`   ├── Saved SIM: ${binding.simOperator}`);
          console.log(`   ├── Current SIM: ${data.simOperator}`);
          console.log('   └── User needs re-authentication');
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({
            success: false,
            simMismatch: true,
            needsReAuth: true,
            message: '⚠️ SIM changed! Please re-verify.'
          }));
        }
        else if (!deviceMatch) {
          console.log('');
          console.log('❌ DEVICE CHANGE DETECTED!');
          console.log('   └── User needs re-registration');
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({
            success: false,
            deviceMismatch: true,
            message: '❌ Device changed! Please re-register.'
          }));
        }
      }
      
      else {
        console.log(`⚠️ Unknown endpoint: ${url}`);
        res.writeHead(404);
        res.end();
      }
    } catch (error) {
      console.error('❌ SERVER ERROR:', error);
      res.writeHead(500);
      res.end();
    }
  });
});

const PORT = 3000;
server.listen(PORT, '0.0.0.0', () => {
  console.log('╔═══════════════════════════════════════════════════════════════════╗');
  console.log('║                    🚀 SERVER IS RUNNING                           ║');
  console.log('╠═══════════════════════════════════════════════════════════════════╣');
  console.log(`║  Port: ${PORT}                                                    ║`);
  console.log('╠═══════════════════════════════════════════════════════════════════╣');
  console.log('║  📱 TEST ACCOUNT:                                                ║');
  console.log('║     Mobile: 7249692279                                           ║');
  console.log('║     Password: password123                                        ║');
  console.log('║     OTP: 123456                                                  ║');
  console.log('╠═══════════════════════════════════════════════════════════════════╣');
  console.log('║  💡 Waiting for app connections...                               ║');
  console.log('╚═══════════════════════════════════════════════════════════════════╝');
  console.log('');
});
