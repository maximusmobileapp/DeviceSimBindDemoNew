package com.example.devicesimbindingdemo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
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

    companion object {
        private const val TAG = "LoginActivity"
    }

    private lateinit var etMobileNumber: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnLogin: Button
    private lateinit var tvSimStatus: TextView
    private lateinit var tvLogs: TextView

    private lateinit var deviceBindingManager: DeviceBindingManager
    private lateinit var simBindingManager: SimBindingManager

    private val PERMISSION_REQUEST_CODE = 100
    private var currentPhoneNumber = ""
    private var selectedSimNumber = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        Log.d(TAG, "═══════════════════════════════════════════════════════════════")
        Log.d(TAG, "🚀 APP STARTED - Login Screen")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")

        deviceBindingManager = DeviceBindingManager(this)
        simBindingManager = SimBindingManager(this)

        initViews()
        setupClickListeners()
        checkPermissions()
    }

    private fun initViews() {
        etMobileNumber = findViewById(R.id.etMobileNumber)
        etPassword = findViewById(R.id.etPassword)
        btnLogin = findViewById(R.id.btnLogin)
        tvSimStatus = findViewById(R.id.tvSimStatus)
        tvLogs = findViewById(R.id.tvLogs)

        // Set default test number
        etMobileNumber.setText("7249692279")
        etPassword.setText("password123")

        Log.d(TAG, "✅ UI Initialized")
    }

    private fun setupClickListeners() {
        btnLogin.setOnClickListener {
            val mobileNumber = etMobileNumber.text.toString().trim()
            val password = etPassword.text.toString().trim()

            Log.d(TAG, "")
            Log.d(TAG, "═══════════════════════════════════════════════════════════════")
            Log.d(TAG, "🔘 LOGIN BUTTON CLICKED")
            Log.d(TAG, "═══════════════════════════════════════════════════════════════")
            Log.d(TAG, "📱 Entered Mobile: $mobileNumber")
            Log.d(TAG, "🔐 Entered Password: ${password.map { "*" }.joinToString("")}")

            if (mobileNumber.isEmpty() || mobileNumber.length < 10) {
                Log.d(TAG, "❌ Validation Failed: Invalid mobile number")
                Toast.makeText(this, "Enter valid mobile number", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password.isEmpty()) {
                Log.d(TAG, "❌ Validation Failed: Password empty")
                Toast.makeText(this, "Enter password", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            Log.d(TAG, "✅ Validation Passed")
            currentPhoneNumber = mobileNumber
            checkSimAndLogin(mobileNumber, password)
        }
    }

    private fun checkSimAndLogin(mobileNumber: String, password: String) {
        Log.d(TAG, "")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")
        Log.d(TAG, "🔍 STEP 1: CHECKING SIM PRESENCE")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")

        if (!simBindingManager.hasPhonePermission()) {
            Log.d(TAG, "❌ Phone permission not granted - Requesting...")
            checkPermissions()
            return
        }

        Log.d(TAG, "✅ Phone permission granted")

        // Get all available SIMs
        val sims = simBindingManager.getAvailableSims()

        if (sims.isEmpty()) {
            Log.d(TAG, "❌ NO SIM CARD DETECTED!")
            tvSimStatus.visibility = TextView.VISIBLE
            tvSimStatus.text = "⚠️ NO SIM CARD DETECTED! Please insert a SIM."
            tvSimStatus.setTextColor(0xFFFF5722.toInt())
            showNoSimDialog(mobileNumber, password)
        } else {
            Log.d(TAG, "✅ SIM CARD DETECTED!")
            Log.d(TAG, "📱 Found ${sims.size} SIM card(s):")
            sims.forEachIndexed { index, sim ->
                Log.d(TAG, "   SIM ${index + 1}: ${sim.operatorName} - ${sim.phoneNumber}")
            }

            if (sims.size > 1) {
                Log.d(TAG, "⚠️ MULTIPLE SIMS DETECTED - Showing selection dialog")
                showSimSelectionDialog(sims, mobileNumber, password)
            } else {
                Log.d(TAG, "✅ Single SIM detected - Using default SIM")
                selectedSimNumber = sims[0].phoneNumber
                tvSimStatus.visibility = TextView.VISIBLE
                tvSimStatus.text = "✅ SIM Detected: ${sims[0].operatorName} (${sims[0].phoneNumber})"
                tvSimStatus.setTextColor(0xFF4CAF50.toInt())
                performLogin(mobileNumber, password)
            }
        }
    }

    private fun showSimSelectionDialog(sims: List<SimBindingManager.SimInfo>, mobileNumber: String, password: String) {
        Log.d(TAG, "")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")
        Log.d(TAG, "📱 STEP 2: MULTIPLE SIM DETECTED - USER SELECTION REQUIRED")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")

        val simOptions = sims.mapIndexed { index, sim ->
            "${index + 1}. ${sim.operatorName} (${sim.phoneNumber})${if (sim.isDefault) " [DEFAULT]" else ""}"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Select SIM Card")
            .setMessage("Multiple SIMs detected. Please select the SIM you want to use:")
            .setItems(simOptions) { _, which ->
                val selectedSim = sims[which]
                selectedSimNumber = selectedSim.phoneNumber
                Log.d(TAG, "✅ User selected: SIM ${which + 1} - ${selectedSim.operatorName} (${selectedSim.phoneNumber})")

                tvSimStatus.visibility = TextView.VISIBLE
                tvSimStatus.text = "✅ Selected SIM: ${selectedSim.operatorName} (${selectedSim.phoneNumber})"
                tvSimStatus.setTextColor(0xFF4CAF50.toInt())

                performLogin(mobileNumber, password)
            }
            .setNegativeButton("Cancel") { _, _ ->
                Log.d(TAG, "❌ User cancelled SIM selection")
                btnLogin.isEnabled = true
                btnLogin.text = "LOGIN"
            }
            .show()
    }

    private fun performLogin(mobileNumber: String, password: String) {
        Log.d(TAG, "")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")
        Log.d(TAG, "🌐 STEP 3: SENDING LOGIN REQUEST TO BACKEND")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")

        btnLogin.isEnabled = false
        btnLogin.text = "Verifying..."

        CoroutineScope(Dispatchers.IO).launch {
            try {
                Log.d(TAG, "📤 API Request: POST /api/login")
                Log.d(TAG, "   Body: {mobileNumber: $mobileNumber, password: ****}")

                val loginResponse = ApiClient.api.login(LoginRequest(mobileNumber, password))

                withContext(Dispatchers.Main) {
                    if (loginResponse.success) {
                        Log.d(TAG, "✅ Login successful! Proceeding to OTP step...")
                        sendOtpForVerification(mobileNumber)
                    } else {
                        Log.d(TAG, "❌ Login failed: ${loginResponse.message}")
                        btnLogin.isEnabled = true
                        btnLogin.text = "LOGIN"
                        Toast.makeText(this@LoginActivity, "Invalid credentials", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Login error: ${e.message}")
                withContext(Dispatchers.Main) {
                    btnLogin.isEnabled = true
                    btnLogin.text = "LOGIN"
                    Toast.makeText(this@LoginActivity, "Login failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun sendOtpForVerification(phoneNumber: String) {
        Log.d(TAG, "")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")
        Log.d(TAG, "📱 STEP 4: SENDING OTP VIA SMS TO ${selectedSimNumber.ifEmpty { phoneNumber }}")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Use the selected SIM number for OTP
                val numberToSend = selectedSimNumber.ifEmpty { phoneNumber }
                Log.d(TAG, "📤 API Request: POST /api/send-otp")
                Log.d(TAG, "   Sending OTP to: $numberToSend")

                val response = ApiClient.api.sendOtp(SendOtpRequest(numberToSend))

                withContext(Dispatchers.Main) {
                    if (response.success) {
                        Log.d(TAG, "✅ OTP sent successfully to $numberToSend")
                        Log.d(TAG, "   OTP Code: ${response.otp ?: "123456"}")
                        showOtpDialog(phoneNumber, response.otp ?: "123456")
                    } else {
                        Log.d(TAG, "❌ Failed to send OTP: ${response.message}")
                        btnLogin.isEnabled = true
                        btnLogin.text = "LOGIN"
                        Toast.makeText(this@LoginActivity, "Failed to send OTP", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ OTP error: ${e.message}")
                withContext(Dispatchers.Main) {
                    btnLogin.isEnabled = true
                    btnLogin.text = "LOGIN"
                    Toast.makeText(this@LoginActivity, "OTP error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showOtpDialog(phoneNumber: String, defaultOtp: String) {
        Log.d(TAG, "")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")
        Log.d(TAG, "📱 STEP 5: WAITING FOR USER TO ENTER OTP")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")

        val dialogView = layoutInflater.inflate(R.layout.dialog_otp, null)
        val etOtp = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etOtp)
        val tvOtpMessage = dialogView.findViewById<TextView>(R.id.tvOtpMessage)

        tvOtpMessage.text = "SMS sent to ${selectedSimNumber.ifEmpty { phoneNumber }}\nDemo OTP: $defaultOtp\n\nCheck your SMS inbox!"

        AlertDialog.Builder(this)
            .setTitle("Enter OTP")
            .setView(dialogView)
            .setPositiveButton("Verify") { _, _ ->
                val otp = etOtp.text.toString()
                Log.d(TAG, "📝 User entered OTP: $otp")
                if (otp.isEmpty()) {
                    Log.d(TAG, "❌ Empty OTP entered")
                    Toast.makeText(this, "Enter OTP", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                verifyOtpAndBindDevice(phoneNumber, otp)
            }
            .setNegativeButton("Cancel") { _, _ ->
                Log.d(TAG, "❌ User cancelled OTP verification")
                btnLogin.isEnabled = true
                btnLogin.text = "LOGIN"
            }
            .setCancelable(false)
            .show()
    }

    private fun verifyOtpAndBindDevice(phoneNumber: String, otp: String) {
        Log.d(TAG, "")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")
        Log.d(TAG, "🔐 STEP 6: VERIFYING OTP WITH BACKEND")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")

        CoroutineScope(Dispatchers.IO).launch {
            try {
                Log.d(TAG, "📤 API Request: POST /api/verify-otp")
                Log.d(TAG, "   Phone: $phoneNumber, OTP: $otp")

                val otpResponse = ApiClient.api.verifyOtp(VerifyOtpRequest(phoneNumber, otp))

                withContext(Dispatchers.Main) {
                    if (otpResponse.success) {
                        Log.d(TAG, "✅ OTP VERIFIED SUCCESSFULLY!")
                        bindDeviceAndSimToBackend(phoneNumber)
                    } else {
                        Log.d(TAG, "❌ OTP verification failed: Invalid OTP")
                        btnLogin.isEnabled = true
                        btnLogin.text = "LOGIN"
                        Toast.makeText(this@LoginActivity, "Invalid OTP", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Verification error: ${e.message}")
                withContext(Dispatchers.Main) {
                    btnLogin.isEnabled = true
                    btnLogin.text = "LOGIN"
                    Toast.makeText(this@LoginActivity, "Verification failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun bindDeviceAndSimToBackend(phoneNumber: String) {
        Log.d(TAG, "")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")
        Log.d(TAG, "🔐 STEP 7: GENERATING DEVICE AND SIM FINGERPRINTS")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")

        val deviceHash = deviceBindingManager.generateDeviceFingerprint()
        Log.d(TAG, "📱 Device Fingerprint Generated:")
        Log.d(TAG, "   ${deviceHash.take(48)}...")

        val simHash = simBindingManager.generateSimHash()
        Log.d(TAG, "💳 SIM Fingerprint Generated:")
        Log.d(TAG, "   ${simHash.take(48)}...")

        val simOperator = simBindingManager.getSimOperatorName() ?: ""
        Log.d(TAG, "📡 SIM Operator: $simOperator")

        Log.d(TAG, "")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")
        Log.d(TAG, "🔐 STEP 8: REGISTERING BINDING WITH BACKEND")
        Log.d(TAG, "═══════════════════════════════════════════════════════════════")

        CoroutineScope(Dispatchers.IO).launch {
            try {
                Log.d(TAG, "📤 API Request: POST /api/register-binding")
                Log.d(TAG, "   UserId: $phoneNumber")
                Log.d(TAG, "   DeviceHash: ${deviceHash.take(32)}...")
                Log.d(TAG, "   SIM Hash: ${simHash.take(32)}...")
                Log.d(TAG, "   SIM Operator: $simOperator")

                val response = ApiClient.api.registerBinding(
                    RegisterBindingRequest(
                        userId = phoneNumber,
                        mobileNumber = phoneNumber,
                        deviceHash = deviceHash,
                        simHash = simHash,
                        simOperator = simOperator
                    )
                )

                withContext(Dispatchers.Main) {
                    btnLogin.isEnabled = true
                    btnLogin.text = "LOGIN"

                    if (response.success) {
                        deviceBindingManager.saveDeviceBinding(deviceHash)
                        simBindingManager.saveSimBinding(simHash, phoneNumber)

                        Log.d(TAG, "✅ BINDING REGISTERED SUCCESSFULLY!")
                        Log.d(TAG, "   Device + SIM bound to account: $phoneNumber")

                        Toast.makeText(this@LoginActivity, "✅ Login successful! Device & SIM bound.", Toast.LENGTH_LONG).show()

                        val intent = Intent(this@LoginActivity, MainActivity::class.java)
                        startActivity(intent)
                        finish()
                    } else {
                        Log.d(TAG, "❌ Binding failed: ${response.message}")
                        Toast.makeText(this@LoginActivity, "Binding failed: ${response.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Binding error: ${e.message}")
                withContext(Dispatchers.Main) {
                    btnLogin.isEnabled = true
                    btnLogin.text = "LOGIN"
                    Toast.makeText(this@LoginActivity, "Binding error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showNoSimDialog(mobileNumber: String, password: String) {
        AlertDialog.Builder(this)
            .setTitle("No SIM Detected")
            .setMessage("No SIM card found. Please insert a SIM card to continue.")
            .setPositiveButton("Retry") { _, _ ->
                Log.d(TAG, "🔄 User retrying SIM check")
                checkSimAndLogin(mobileNumber, password)
            }
            .setNegativeButton("Exit", null)
            .show()
    }

    private fun checkPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.READ_PHONE_STATE),
                PERMISSION_REQUEST_CODE
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "✅ Phone permission granted by user")
                Toast.makeText(this, "✅ Permission granted!", Toast.LENGTH_SHORT).show()
            } else {
                Log.d(TAG, "❌ Phone permission denied by user")
                Toast.makeText(this, "❌ Permission denied. SIM binding won't work.", Toast.LENGTH_LONG).show()
            }
        }
    }
}