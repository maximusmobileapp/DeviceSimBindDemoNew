package com.example.devicesimbindingdemo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.telephony.TelephonyManager
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*

class LoginActivity : AppCompatActivity() {

    private lateinit var etMobile: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var tvStatus: TextView

    private lateinit var deviceBindingManager: DeviceBindingManager
    private lateinit var simBindingManager: SimBindingManager
    private lateinit var smsConsentHelper: SmsConsentHelper

    private val PERMISSION_REQUEST_CODE = 100
    private var isSmsListenerStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        Log.d("LIFECYCLE", "🔵 LoginActivity onCreate")

        deviceBindingManager = DeviceBindingManager(this)
        simBindingManager = SimBindingManager(this)

        // Initialize SMS Consent Helper (for production)
        smsConsentHelper = SmsConsentHelper(
            activity = this,
            onOtpReceived = { otp ->
                Log.d("FLOW_STEPS", "✅ OTP auto-received via SMS Consent API: $otp")
                runOnUiThread {
                    verifyOtpAndLogin(etMobile.text.toString().trim(), otp)
                }
            },
            onError = { error ->
                Log.e("FLOW_STEPS", "❌ SMS Consent API error: $error")
                runOnUiThread {
                    tvStatus.text = "SMS auto-read failed. Please enter OTP manually."
                    // Don't show manual dialog here, let the flow continue
                }
            }
        )

        etMobile = findViewById(R.id.etMobile)
        etPassword = findViewById(R.id.etPassword)
        btnLogin = findViewById(R.id.btnLogin)
        tvStatus = findViewById(R.id.tvLoginStatus)

        btnLogin.setOnClickListener { startLoginFlow() }

        checkPermissions()
    }

    private fun startLoginFlow() {
        Log.d("FLOW_STEPS", "═══════════════════════════════════════════════════════════════")
        Log.d("FLOW_STEPS", "🚀 STARTING LOGIN FLOW")
        Log.d("FLOW_STEPS", "═══════════════════════════════════════════════════════════════")

        val mobile = etMobile.text.toString().trim()
        val password = etPassword.text.toString().trim()

        Log.d("FLOW_STEPS", "📝 Step 1: User Input")
        Log.d("FLOW_STEPS", "   Mobile Number: $mobile")
        Log.d("FLOW_STEPS", "   Password: ${"*".repeat(password.length)} (hidden)")

        // Validation
        if (mobile.isEmpty() || mobile.length < 10) {
            Log.e("FLOW_STEPS", "❌ Validation Failed: Invalid mobile number (length: ${mobile.length})")
            Toast.makeText(this, "Enter valid mobile number", Toast.LENGTH_SHORT).show()
            return
        }
        if (password.isEmpty()) {
            Log.e("FLOW_STEPS", "❌ Validation Failed: Password empty")
            Toast.makeText(this, "Enter password", Toast.LENGTH_SHORT).show()
            return
        }
        Log.d("FLOW_STEPS", "✅ Validation Passed")

        // Step 1: Check SIM presence
        Log.d("FLOW_STEPS", "📡 Step 2: Checking SIM Presence")
        simBindingManager.logSimDetails()

        if (!isSimPresent()) {
            tvStatus.text = "❌ No SIM card detected"
            Log.e("FLOW_STEPS", "❌ SIM Check Failed: No SIM card detected")
            Toast.makeText(this, "No SIM card. Please insert SIM.", Toast.LENGTH_LONG).show()
            return
        }
        Log.d("FLOW_STEPS", "✅ SIM Check Passed: SIM card is present and ready")
        Log.d("FLOW_STEPS", "   SIM Operator: ${simBindingManager.getSimOperatorName()}")
        Log.d("FLOW_STEPS", "   SIM Operator Code: ${simBindingManager.getSimOperatorCode()}")

        // Step 2: Start SMS listener (optional - for production)
        if (!isSmsListenerStarted) {
            Log.d("FLOW_STEPS", "📡 Step 2a: Starting SMS User Consent API listener")
            smsConsentHelper.startListening()
            isSmsListenerStarted = true
        }

        // Step 3: Send OTP and auto-verify
        Log.d("FLOW_STEPS", "📨 Step 3: Generating OTP for $mobile")
        tvStatus.text = "Generating OTP..."
        sendOtpAndVerify(mobile)
    }

    private fun sendOtpAndVerify(mobile: String) {
        Log.d("API_CALL", "📤 Sending OTP Request to Backend")
        Log.d("API_CALL", "   Endpoint: POST /api/send-otp")
        Log.d("API_CALL", "   Request Body: {\"phoneNumber\":\"$mobile\"}")

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val response = ApiClient.api.sendOtp(SendOtpRequest(mobile))
                withContext(Dispatchers.Main) {
                    Log.d("API_CALL", "📥 OTP Response Received")
                    Log.d("API_CALL", "   Success: ${response.success}")
                    Log.d("API_CALL", "   Message: ${response.message}")
                    Log.d("API_CALL", "   OTP: ${response.otp}")

                    if (response.success && response.otp != null) {
                        val receivedOtp = response.otp
                        Log.d("FLOW_STEPS", "✅ OTP Generated Successfully!")
                        Log.d("FLOW_STEPS", "   📱 OTP Value: $receivedOtp")
                        Log.d("FLOW_STEPS", "   🚀 Auto-verifying OTP...")

                        // Show OTP in a toast for visibility (testing only)
                        Toast.makeText(this@LoginActivity, "OTP: $receivedOtp", Toast.LENGTH_SHORT).show()
                        tvStatus.text = "OTP generated! Verifying..."

                        // Directly verify OTP without waiting for SMS
                        verifyOtpAndLogin(mobile, receivedOtp)
                    } else {
                        Log.e("FLOW_STEPS", "❌ Failed to generate OTP")
                        tvStatus.text = "Failed to generate OTP"
                        showManualOtpDialog(mobile)
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Log.e("API_CALL", "💥 OTP API Exception: ${e.message}")
                    Log.e("FLOW_STEPS", "❌ OTP send error: ${e.message}")
                    tvStatus.text = "Server error: ${e.message}"
                    showManualOtpDialog(mobile)
                }
            }
        }
    }

    private fun verifyOtpAndLogin(mobile: String, otp: String) {
        Log.d("FLOW_STEPS", "═══════════════════════════════════════════════════════════════")
        Log.d("FLOW_STEPS", "🔐 Step 4: Verifying OTP and Checking Bindings")
        Log.d("FLOW_STEPS", "═══════════════════════════════════════════════════════════════")

        val deviceHash = deviceBindingManager.generateDeviceFingerprint()
        val simHash = simBindingManager.generateSimHash()
        val simOperator = simBindingManager.getSimOperatorName() ?: ""
        val userId = "user_${mobile}"

        Log.d("FLOW_STEPS", "📱 Device Information:")
        Log.d("FLOW_STEPS", "   Device Hash: ${deviceHash.take(32)}...")
        Log.d("FLOW_STEPS", "   Full Device Hash: $deviceHash")

        Log.d("FLOW_STEPS", "📇 SIM Information:")
        Log.d("FLOW_STEPS", "   SIM Hash: ${simHash.take(32)}...")
        Log.d("FLOW_STEPS", "   SIM Operator: $simOperator")

        Log.d("FLOW_STEPS", "👤 User Information:")
        Log.d("FLOW_STEPS", "   User ID: $userId")
        Log.d("FLOW_STEPS", "   Mobile Number: $mobile")
        Log.d("FLOW_STEPS", "   OTP: $otp")

        Log.d("FLOW_STEPS", "🌐 Step 5: Calling Backend API - POST /api/verify-login")
        Log.d("API_CALL", "📤 Request: POST /api/verify-login")
        Log.d("API_CALL", "   Body: {\"userId\":\"$userId\",\"deviceHash\":\"${deviceHash.take(32)}...\",\"mobileNumber\":\"$mobile\",\"simHash\":\"${simHash.take(32)}...\",\"otp\":\"$otp\",\"simOperator\":\"$simOperator\"}")

        tvStatus.text = "Verifying OTP..."

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val response = ApiClient.api.verifyLogin(
                    VerifyLoginRequest(
                        userId = userId,
                        deviceHash = deviceHash,
                        mobileNumber = mobile,
                        simHash = simHash,
                        otp = otp,
                        simOperator = simOperator
                    )
                )
                withContext(Dispatchers.Main) {
                    Log.d("API_CALL", "📥 Response: POST /api/verify-login")
                    Log.d("API_CALL", "   Success: ${response.success}")
                    Log.d("API_CALL", "   Is Registered: ${response.isRegistered}")
                    Log.d("API_CALL", "   Device Match: ${response.deviceMatch}")
                    Log.d("API_CALL", "   SIM Match: ${response.simMatch}")
                    Log.d("API_CALL", "   Mobile Match: ${response.mobileMatch}")
                    Log.d("API_CALL", "   SIM Hash Match: ${response.simHashMatch}")

                    if (!response.success) {
                        Log.e("FLOW_STEPS", "❌ OTP verification failed on backend")
                        tvStatus.text = "OTP verification failed"
                        Toast.makeText(this@LoginActivity, "Invalid OTP", Toast.LENGTH_SHORT).show()
                        return@withContext
                    }

                    if (!response.isRegistered) {
                        Log.d("FLOW_STEPS", "🆕 New User Detected - No existing binding found")
                        Log.d("FLOW_STEPS", "   This is first time login for this mobile number")
                        Log.d("FLOW_STEPS", "Step 6: Registering new binding...")
                        registerBinding(userId, deviceHash, simHash, mobile, simOperator)
                    } else {
                        Log.d("FLOW_STEPS", "👤 Existing User Detected - Checking bindings")

                        when {
                            response.deviceMatch && response.simMatch -> {
                                Log.d("FLOW_STEPS", "✅✅ LOGIN SUCCESS - Device and SIM both match!")
                                Log.d("FLOW_STEPS", "   Device: ✅ Verified")
                                Log.d("FLOW_STEPS", "   SIM: ✅ Verified")
                                tvStatus.text = "✅ Login successful!"

                                // Save login session
                                saveLoginSession(userId, mobile)

                                Toast.makeText(this@LoginActivity, "Login Successful!", Toast.LENGTH_SHORT).show()
                                startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                                finish()
                            }
                            !response.deviceMatch && !response.simMatch -> {
                                Log.w("FLOW_STEPS", "⚠️⚠️ COMPLETE MISMATCH - Both Device and SIM changed!")
                                tvStatus.text = "Complete mismatch detected"
                                showFullReRegistrationDialog()
                            }
                            !response.deviceMatch -> {
                                Log.w("FLOW_STEPS", "⚠️ DEVICE MISMATCH - Device changed but SIM matches")
                                tvStatus.text = "Device changed. Re-binding required."
                                showDeviceReBindingDialog(userId, mobile, simHash, simOperator)
                            }
                            !response.simMatch -> {
                                Log.w("FLOW_STEPS", "⚠️ SIM MISMATCH - SIM changed but device matches")
                                tvStatus.text = "SIM changed. Re-binding required."
                                showSimReBindingDialog(userId, deviceHash, mobile, simHash, simOperator)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Log.e("API_CALL", "💥 Exception during verification: ${e.message}")
                    Log.e("FLOW_STEPS", "💥 Exception: ${e.message}")
                    tvStatus.text = "Server error: ${e.message}"
                    Toast.makeText(this@LoginActivity, "Server error. Check if backend is running.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun registerBinding(userId: String, deviceHash: String, simHash: String, mobile: String, simOperator: String) {
        Log.d("FLOW_STEPS", "═══════════════════════════════════════════════════════════════")
        Log.d("FLOW_STEPS", "📝 Step 6: Registering New Binding on Backend")
        Log.d("FLOW_STEPS", "═══════════════════════════════════════════════════════════════")
        Log.d("FLOW_STEPS", "   User ID: $userId")
        Log.d("FLOW_STEPS", "   Device Hash (short): ${deviceHash.take(32)}...")
        Log.d("FLOW_STEPS", "   SIM Hash (short): ${simHash.take(32)}...")
        Log.d("FLOW_STEPS", "   Mobile Number: $mobile")
        Log.d("FLOW_STEPS", "   SIM Operator: $simOperator")

        Log.d("API_CALL", "📤 Request: POST /api/register-binding")

        tvStatus.text = "Registering device..."

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val response = ApiClient.api.registerBinding(
                    RegisterBindingRequest(
                        userId = userId,
                        deviceHash = deviceHash,
                        simHash = simHash,
                        mobileNumber = mobile,
                        simOperator = simOperator,
                        phoneNumber = mobile
                    )
                )
                withContext(Dispatchers.Main) {
                    Log.d("API_CALL", "📥 Response: POST /api/register-binding")
                    Log.d("API_CALL", "   Success: ${response.success}")
                    Log.d("API_CALL", "   Message: ${response.message}")

                    if (response.success) {
                        Log.d("FLOW_STEPS", "✅✅ REGISTRATION SUCCESSFUL!")
                        Log.d("FLOW_STEPS", "   Device and SIM have been bound to user account")

                        // Save login session
                        saveLoginSession(userId, mobile)

                        tvStatus.text = "✅ Registration complete!"
                        Toast.makeText(this@LoginActivity, "Registration Successful! Logging in...", Toast.LENGTH_LONG).show()

                        // Auto-login after registration
                        startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                        finish()
                    } else {
                        Log.e("FLOW_STEPS", "❌ Registration Failed: ${response.message}")
                        tvStatus.text = "Registration failed: ${response.message}"
                        Toast.makeText(this@LoginActivity, "Registration failed: ${response.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Log.e("FLOW_STEPS", "💥 Registration error: ${e.message}")
                    tvStatus.text = "Registration error: ${e.message}"
                    Toast.makeText(this@LoginActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun saveLoginSession(userId: String, mobileNumber: String) {
        val sharedPref = getSharedPreferences("app_prefs", MODE_PRIVATE)
        sharedPref.edit().apply {
            putBoolean("is_logged_in", true)
            putString("user_id", userId)
            putString("mobile_number", mobileNumber)
            putLong("login_time", System.currentTimeMillis())
            apply()
        }
        Log.d("SESSION", "✅ Login session saved for user: $userId")
    }

    private fun showManualOtpDialog(mobile: String) {
        Log.d("FLOW_STEPS", "📱 Showing manual OTP dialog")
        tvStatus.text = "Please enter OTP manually"

        OtpDialog(this, mobile) { otp ->
            Log.d("FLOW_STEPS", "Manual OTP entered: $otp")
            verifyOtpAndLogin(mobile, otp)
        }.show()
    }

    private fun showDeviceReBindingDialog(userId: String, mobile: String, simHash: String, simOperator: String) {
        AlertDialog.Builder(this)
            .setTitle("Device Changed")
            .setMessage("This device is not recognized. We will send an OTP to verify and re‑bind.")
            .setPositiveButton("Continue") { _, _ ->
                Log.d("DIALOG", "User accepted device re-binding")
                sendOtpAndVerify(mobile)
            }
            .setNegativeButton("Cancel") { _, _ ->
                Log.d("DIALOG", "User cancelled device re-binding")
            }
            .show()
    }

    private fun showSimReBindingDialog(userId: String, deviceHash: String, newMobile: String, simHash: String, simOperator: String) {
        AlertDialog.Builder(this)
            .setTitle("SIM Changed")
            .setMessage("A different SIM or operator was detected. We will send an OTP to the new number and update your account.")
            .setPositiveButton("Continue") { _, _ ->
                Log.d("DIALOG", "User accepted SIM re-binding")
                sendOtpAndVerify(newMobile)
            }
            .setNegativeButton("Cancel") { _, _ ->
                Log.d("DIALOG", "User cancelled SIM re-binding")
            }
            .show()
    }

    private fun showFullReRegistrationDialog() {
        AlertDialog.Builder(this)
            .setTitle("Complete Mismatch")
            .setMessage("Both device and SIM are new. Please register as a new user.")
            .setPositiveButton("OK") { _, _ ->
                Log.d("DIALOG", "User acknowledged complete mismatch")
                // Clear any saved sessions and restart
                getSharedPreferences("app_prefs", MODE_PRIVATE).edit().clear().apply()
                recreate()
            }
            .show()
    }

    private fun isSimPresent(): Boolean {
        if (!simBindingManager.hasPhonePermission()) {
            Log.w("FLOW_STEPS", "⚠️ Cannot check SIM: READ_PHONE_STATE permission not granted")
            return false
        }
        val tm = getSystemService(TELEPHONY_SERVICE) as TelephonyManager
        val state = tm.simState
        Log.d("FLOW_STEPS", "   SIM State Code: $state (${simBindingManager.getSimStateString()})")
        return state == TelephonyManager.SIM_STATE_READY
    }

    private fun checkPermissions() {
        Log.d("PERMISSION", "🔐 Checking READ_PHONE_STATE permission")
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED) {
            Log.d("PERMISSION", "⚠️ Permission not granted, requesting...")
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.READ_PHONE_STATE,
                    Manifest.permission.RECEIVE_SMS,
                    Manifest.permission.READ_SMS
                ),
                PERMISSION_REQUEST_CODE
            )
        } else {
            Log.d("PERMISSION", "✅ Permission already granted")
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("PERMISSION", "✅ READ_PHONE_STATE permission granted by user")
                Log.d("FLOW_STEPS", "Permission granted, SIM details can now be accessed")
            } else {
                Log.e("PERMISSION", "❌ READ_PHONE_STATE permission denied")
                Log.e("FLOW_STEPS", "SIM binding will not work without permission")
                Toast.makeText(this, "Phone permission needed for SIM verification", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        smsConsentHelper.stopListening()
        Log.d("LIFECYCLE", "LoginActivity destroyed - SMS listener stopped")
    }
}