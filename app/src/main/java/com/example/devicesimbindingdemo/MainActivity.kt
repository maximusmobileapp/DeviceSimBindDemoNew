package com.example.devicesimbindingdemo

import android.Manifest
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
import com.example.devicesimbinding.DeviceBindingManager
import kotlinx.coroutines.*

class MainActivity : AppCompatActivity() {

    private lateinit var deviceBindingManager: DeviceBindingManager
    private lateinit var simBindingManager: SimBindingManager
    private lateinit var biometricAuthManager: BiometricAuthManager

    private lateinit var tvDeviceStatus: TextView
    private lateinit var tvDeviceFingerprint: TextView
    private lateinit var tvSimStatus: TextView
    private lateinit var tvSimInfo: TextView
    private lateinit var tvVerificationResult: TextView
    private lateinit var etPhoneNumber: EditText

    private val PERMISSION_REQUEST_CODE = 100
    private val currentUserId = "user_123" // In production, get from login

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        deviceBindingManager = DeviceBindingManager(this)
        simBindingManager = SimBindingManager(this)
        biometricAuthManager = BiometricAuthManager(this)

        initializeViews()
        setupClickListeners()
        checkPermissions()

        // On app start, verify with server
        verifyWithServer()


        // Quick debug logging
        val logger = DebugLogger(this)
        logger.logEverything()
    }

    private fun initializeViews() {
        tvDeviceStatus = findViewById(R.id.tvDeviceStatus)
        tvDeviceFingerprint = findViewById(R.id.tvDeviceFingerprint)
        tvSimStatus = findViewById(R.id.tvSimStatus)
        tvSimInfo = findViewById(R.id.tvSimInfo)
        tvVerificationResult = findViewById(R.id.tvVerificationResult)
        etPhoneNumber = findViewById(R.id.etPhoneNumber)
    }

    private fun setupClickListeners() {
        findViewById<Button>(R.id.btnBindDevice).setOnClickListener { startDeviceBinding() }
        findViewById<Button>(R.id.btnBindSim).setOnClickListener { startSimBinding() }
        findViewById<Button>(R.id.btnVerify).setOnClickListener { verifyWithServer() }
        findViewById<Button>(R.id.btnReset).setOnClickListener { resetAllBindings() }
    }

    // ==================== DEVICE BINDING WITH SERVER ====================

    private fun startDeviceBinding() {
        val phoneNumber = etPhoneNumber.text.toString()
        if (phoneNumber.isEmpty() || phoneNumber.length < 10) {
            Toast.makeText(this, "Enter valid phone number", Toast.LENGTH_SHORT).show()
            return
        }

        // Step 1: Biometric authentication
        if (biometricAuthManager.isBiometricAvailable()) {
            biometricAuthManager.authenticate(
                activity = this,
                title = "Verify Identity",
                onSuccess = {
                    // Step 2: Show OTP dialog
                    showOtpDialog(phoneNumber) {
                        // Step 3: Register to server
                        registerDeviceOnServer(phoneNumber)
                    }
                },
                onFailure = { Toast.makeText(this, "Authentication failed", Toast.LENGTH_SHORT).show() }
            )
        } else {
            // No biometric, directly show OTP
            showOtpDialog(phoneNumber) {
                registerDeviceOnServer(phoneNumber)
            }
        }
    }

    private fun registerDeviceOnServer(phoneNumber: String) {
        val deviceHash = deviceBindingManager.generateDeviceFingerprint()
        val simHash = simBindingManager.generateSimHash()
        val simOperator = simBindingManager.getSimOperatorName() ?: ""

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // 🔴 API CALL: Register binding to server
                val response = ApiClient.api.registerBinding(
                    RegisterBindingRequest(
                        userId = currentUserId,
                        deviceHash = deviceHash,
                        simHash = simHash,
                        simOperator = simOperator,
                        phoneNumber = phoneNumber
                    )
                )

                withContext(Dispatchers.Main) {
                    if (response.success) {
                        // Also save locally
                        deviceBindingManager.saveDeviceBinding(deviceHash)
                        simBindingManager.saveSimBinding(simHash, phoneNumber)

                        Toast.makeText(this@MainActivity, "✅ Device & SIM registered on server!", Toast.LENGTH_LONG).show()
                        updateUI()
                        verifyWithServer()
                    } else {
                        Toast.makeText(this@MainActivity, "Registration failed: ${response.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "Server error: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("API", "registerBinding error", e)
                }
            }
        }
    }

    // ==================== SIM BINDING WITH SERVER ====================

    private fun startSimBinding() {
        if (!simBindingManager.hasPhonePermission()) {
            checkPermissions()
            return
        }

        val operator = simBindingManager.getSimOperatorName()
        if (operator.isNullOrEmpty()) {
            Toast.makeText(this, "No SIM detected", Toast.LENGTH_SHORT).show()
            return
        }

        val phoneNumber = etPhoneNumber.text.toString()
        if (phoneNumber.isEmpty() || phoneNumber.length < 10) {
            Toast.makeText(this, "Enter phone number first", Toast.LENGTH_SHORT).show()
            return
        }

        biometricAuthManager.authenticate(
            activity = this,
            title = "Bind SIM: $operator",
            onSuccess = {
                showOtpDialog(phoneNumber) {
                    registerSimOnServer(phoneNumber)
                }
            }
        )
    }

    private fun registerSimOnServer(phoneNumber: String) {
        val deviceHash = deviceBindingManager.generateDeviceFingerprint()
        val simHash = simBindingManager.generateSimHash()
        val simOperator = simBindingManager.getSimOperatorName() ?: ""

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // 🔴 API CALL: Register/Update SIM binding
                val response = ApiClient.api.registerBinding(
                    RegisterBindingRequest(
                        userId = currentUserId,
                        deviceHash = deviceHash,
                        simHash = simHash,
                        simOperator = simOperator,
                        phoneNumber = phoneNumber
                    )
                )

                withContext(Dispatchers.Main) {
                    if (response.success) {
                        simBindingManager.saveSimBinding(simHash, phoneNumber)
                        Toast.makeText(this@MainActivity, "✅ SIM registered on server!", Toast.LENGTH_LONG).show()
                        updateUI()
                        verifyWithServer()
                    } else {
                        Toast.makeText(this@MainActivity, "Failed: ${response.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ==================== VERIFICATION WITH SERVER ====================

    private fun verifyWithServer() {
        val deviceHash = deviceBindingManager.generateDeviceFingerprint()
        val simHash = simBindingManager.generateSimHash()
        val simOperator = simBindingManager.getSimOperatorName() ?: ""

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // 🔴 API CALL: Verify binding with server
                val response = ApiClient.api.verifyBinding(
                    VerifyBindingRequest(
                        userId = currentUserId,
                        deviceHash = deviceHash,
                        simHash = simHash,
                        simOperator = simOperator
                    )
                )

                withContext(Dispatchers.Main) {
                    tvVerificationResult.text = response.message

                    when {
                        response.needsRegistration -> {
                            Toast.makeText(this@MainActivity, "No binding found. Please register.", Toast.LENGTH_LONG).show()
                            showRegistrationDialog()
                        }
                        response.deviceMismatch && response.simMismatch -> {
                            Toast.makeText(this@MainActivity, "⚠️ UNAUTHORIZED: Device and SIM changed!", Toast.LENGTH_LONG).show()
                        }
                        response.deviceMismatch -> {
                            Toast.makeText(this@MainActivity, "⚠️ Device changed! Please re-register.", Toast.LENGTH_LONG).show()
                        }
                        response.simMismatch -> {
                            Toast.makeText(this@MainActivity, "⚠️ SIM changed! Please re-verify.", Toast.LENGTH_LONG).show()
                            showSimChangeDialog()
                        }
                        response.verified -> {
                            Toast.makeText(this@MainActivity, "✅ Verified with server!", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    tvVerificationResult.text = "Server not reachable: ${e.message}"
                    Toast.makeText(this@MainActivity, "Cannot connect to server. Check if backend is running.", Toast.LENGTH_LONG).show()
                    Log.e("API", "verifyBinding error", e)
                }
            }
        }
    }

    // ==================== HELPER METHODS ====================

    private fun showOtpDialog(phoneNumber: String, onVerified: () -> Unit) {
        OtpDialog(this, phoneNumber, onVerified).show()
    }

    private fun showRegistrationDialog() {
        AlertDialog.Builder(this)
            .setTitle("Register Device")
            .setMessage("No binding found on server. Register now?")
            .setPositiveButton("Register") { _, _ -> startDeviceBinding() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showSimChangeDialog() {
        AlertDialog.Builder(this)
            .setTitle("⚠️ SIM Changed")
            .setMessage("New SIM detected! Re-verify to continue.")
            .setPositiveButton("Verify Now") { _, _ ->
                val phoneNumber = etPhoneNumber.text.toString()
                showOtpDialog(phoneNumber) { registerSimOnServer(phoneNumber) }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun resetAllBindings() {
        // Clear local bindings
        deviceBindingManager.clearBinding()
        simBindingManager.clearBinding()

        // Optional: Also clear server binding (would need DELETE API)
        Toast.makeText(this, "Local bindings cleared", Toast.LENGTH_SHORT).show()
        updateUI()
        tvVerificationResult.text = "Bindings reset locally"

        // Re-verify with server
        verifyWithServer()
    }

    private fun updateUI() {
        val bindingInfo = deviceBindingManager.getBindingInfo()
        if (bindingInfo.isBound) {
            tvDeviceStatus.text = "Status: ✓ BOUND"
            tvDeviceFingerprint.text = "Fingerprint: ${bindingInfo.deviceFingerprint?.take(32)}..."
        } else {
            tvDeviceStatus.text = "Status: ❌ NOT BOUND"
            tvDeviceFingerprint.text = "Fingerprint: --"
        }

        val simBindingInfo = simBindingManager.getBindingInfo()
        if (simBindingInfo.isBound) {
            tvSimStatus.text = "Status: ✓ BOUND"
            tvSimInfo.text = "Operator: ${simBindingManager.getSimOperatorName() ?: "Unknown"}"
        } else {
            tvSimStatus.text = "Status: ❌ NOT BOUND"
            tvSimInfo.text = "SIM Info: --"
        }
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
                Toast.makeText(this, "✅ Permission granted!", Toast.LENGTH_SHORT).show()
                updateUI()
            } else {
                Toast.makeText(this, "❌ Permission denied. SIM binding won't work.", Toast.LENGTH_LONG).show()
            }
        }
    }
}
//package com.example.devicesimbindingdemo
//
//import android.Manifest
//import android.content.pm.PackageManager
//import android.os.Bundle
//import android.util.Log
//import android.widget.Button
//import android.widget.TextView
//import android.widget.Toast
//import androidx.appcompat.app.AlertDialog
//import androidx.appcompat.app.AppCompatActivity
//import androidx.core.app.ActivityCompat
//import androidx.core.content.ContextCompat
//import com.example.devicesimbinding.DeviceBindingManager
//
//class MainActivity : AppCompatActivity() {
//
//    private lateinit var deviceBindingManager: DeviceBindingManager
//    private lateinit var simBindingManager: SimBindingManager
//
//    // UI Elements
//    private lateinit var tvDeviceStatus: TextView
//    private lateinit var tvDeviceFingerprint: TextView
//    private lateinit var tvSimStatus: TextView
//    private lateinit var tvSimInfo: TextView
//    private lateinit var tvVerificationResult: TextView
//
//    private val PERMISSION_REQUEST_CODE = 100
//
//    override fun onCreate(savedInstanceState: Bundle?) {
//        super.onCreate(savedInstanceState)
//        setContentView(R.layout.activity_main)
//
//        // Initialize managers
//        deviceBindingManager = DeviceBindingManager(this)
//        simBindingManager = SimBindingManager(this)
//
//        // Initialize UI
//        initializeViews()
//        setupClickListeners()
//        updateUI()
//
//        // Check and request permissions
//        checkPermissions()
//
//        // Log initial device info
//        logAllDeviceAndSimInfo()
//    }
//
//    private fun initializeViews() {
//        tvDeviceStatus = findViewById(R.id.tvDeviceStatus)
//        tvDeviceFingerprint = findViewById(R.id.tvDeviceFingerprint)
//        tvSimStatus = findViewById(R.id.tvSimStatus)
//        tvSimInfo = findViewById(R.id.tvSimInfo)
//        tvVerificationResult = findViewById(R.id.tvVerificationResult)
//    }
//
//    private fun setupClickListeners() {
//        findViewById<Button>(R.id.btnBindDevice).setOnClickListener { bindDevice() }
//        findViewById<Button>(R.id.btnBindSim).setOnClickListener { bindSim() }
//        findViewById<Button>(R.id.btnVerify).setOnClickListener { verify() }
//        findViewById<Button>(R.id.btnReset).setOnClickListener { resetBindings() }
//    }
//
//    /**
//     * Log all device and SIM information to Logcat
//     */
//    private fun logAllDeviceAndSimInfo() {
//        Log.d("DEMO_APP", "==========================================")
//        Log.d("DEMO_APP", "STARTING DEVICE & SIM DATA COLLECTION")
//        Log.d("DEMO_APP", "==========================================")
//
//        // Log Device Info
//        deviceBindingManager.logAllDeviceInfo()
//
//        // Log SIM Info
//        simBindingManager.logAllSimInfo()
//
//        Log.d("DEMO_APP", "==========================================")
//        Log.d("DEMO_APP", "DATA COLLECTION COMPLETE")
//        Log.d("DEMO_APP", "==========================================")
//    }
//
//    /**
//     * Bind current device
//     */
//    private fun bindDevice() {
//        Log.d("DEMO_APP", "=== DEVICE BINDING STARTED ===")
//
//        val fingerprint = deviceBindingManager.generateDeviceFingerprint()
//        deviceBindingManager.saveDeviceBinding(fingerprint)
//
//        Log.d("DEMO_APP", "Device Fingerprint: $fingerprint")
//        deviceBindingManager.logAllDeviceInfo()
//
//        Toast.makeText(this, "✅ Device bound successfully! Check Logcat", Toast.LENGTH_SHORT).show()
//        updateUI()
//
//        Log.d("DEMO_APP", "=== DEVICE BINDING COMPLETED ===")
//    }
//
//    /**
//     * Bind current SIM card
//     */
////    private fun bindSim() {
////        Log.d("DEMO_APP", "=== SIM BINDING STARTED ===")
////
////        // First check permission
////        if (!simBindingManager.hasPhonePermission()) {
////            Log.d("DEMO_APP", "⚠️ Phone permission not granted")
////            Toast.makeText(this, "⚠️ Phone permission not granted. Requesting now...", Toast.LENGTH_SHORT).show()
////            checkPermissions()
////            return
////        }
////
////        Log.d("DEMO_APP", "✅ Phone permission granted")
////
////        // Log all SIM info before binding
////        simBindingManager.logAllSimInfo()
////
////        // Get SIM information
////        val imsi = simBindingManager.getImsi()
////        val msisdn = simBindingManager.getMsisdn()
////        val simSerial = simBindingManager.getSimSerialNumber()
////        val operator = simBindingManager.getSimOperatorName()
////
////        Log.d("DEMO_APP", "SIM Data Retrieved:")
////        Log.d("DEMO_APP", "  IMSI: ${imsi ?: "null"}")
////        Log.d("DEMO_APP", "  Phone Number: ${msisdn ?: "null"}")
////        Log.d("DEMO_APP", "  SIM Serial: ${simSerial ?: "null"}")
////        Log.d("DEMO_APP", "  Operator: ${operator ?: "null"}")
////
////        if (imsi == null && simSerial == null) {
////            Log.d("DEMO_APP", "❌ SIM BINDING FAILED - No SIM data available")
////            showSimDiagnosticDialog()
////            return
////        }
////
////        // SIM exists, bind it
////        val simHash = simBindingManager.generateSimHash()
////        simBindingManager.saveSimBinding(simHash, msisdn)
////
////        Log.d("DEMO_APP", "✅ SIM BOUND SUCCESSFULLY")
////        Log.d("DEMO_APP", "  SIM Hash: $simHash")
////        Log.d("DEMO_APP", "  Phone: ${msisdn ?: "null"}")
////        Log.d("DEMO_APP", "  Operator: ${operator ?: "Unknown"}")
////
////        Toast.makeText(this, "✅ SIM bound successfully!\nOperator: ${operator ?: "Unknown"}", Toast.LENGTH_LONG).show()
////        updateUI()
////
////        Log.d("DEMO_APP", "=== SIM BINDING COMPLETED ===")
////    }
//
//    /**
//     * Bind current SIM card - PhonePe style
//     */
//    private fun bindSim() {
//        Log.d("DEMO_APP", "=== SIM BINDING STARTED ===")
//
//        // First check permission
//        if (!simBindingManager.hasPhonePermission()) {
//            Log.d("DEMO_APP", "⚠️ Phone permission not granted")
//            Toast.makeText(this, "⚠️ Phone permission not granted. Requesting now...", Toast.LENGTH_SHORT).show()
//            checkPermissions()
//            return
//        }
//
//        Log.d("DEMO_APP", "✅ Phone permission granted")
//
//        // Log all SIM info before binding
//        simBindingManager.logAllSimInfo()
//
//        // Get SIM information (what's available on Android 10+)
//        val operator = simBindingManager.getSimOperatorName()
//        val operatorCode = simBindingManager.getSimOperatorCode()
//        val country = simBindingManager.getSimCountryIso()
//        val subscriptionId = simBindingManager.getSubscriptionId()
//
//        Log.d("DEMO_APP", "SIM Data Retrieved (Available on Android 10+):")
//        Log.d("DEMO_APP", "  Operator Name: ${operator ?: "null"}")
//        Log.d("DEMO_APP", "  Operator Code: ${operatorCode ?: "null"}")
//        Log.d("DEMO_APP", "  Country: ${country ?: "null"}")
//        Log.d("DEMO_APP", "  Subscription ID: ${subscriptionId ?: "null"}")
//
//        // Check if SIM is present (based on operator name)
//        if (operator == null || operator == "null" || operator.isEmpty()) {
//            Log.d("DEMO_APP", "❌ SIM BINDING FAILED - No SIM operator detected")
//            showSimDiagnosticDialog()
//            return
//        }
//
//        // SIM exists, bind it using operator info (PhonePe style)
//        val simHash = simBindingManager.generateSimHash()
//        simBindingManager.saveSimBinding(simHash, null)  // Phone number may be null on Android 10+
//
//        Log.d("DEMO_APP", "✅ SIM BOUND SUCCESSFULLY (PhonePe style)!")
//        Log.d("DEMO_APP", "  SIM Hash: $simHash")
//        Log.d("DEMO_APP", "  Operator: $operator")
//        Log.d("DEMO_APP", "  Operator Code: $operatorCode")
//        Log.d("DEMO_APP", "  Country: $country")
//
//        Toast.makeText(
//            this,
//            "✅ SIM bound successfully!\nOperator: $operator\n(Like PhonePe SIM detection)",
//            Toast.LENGTH_LONG
//        ).show()
//        updateUI()
//
//        Log.d("DEMO_APP", "=== SIM BINDING COMPLETED ===")
//    }
//
//    /**
//     * Verify both device and SIM bindings
//     */
////    private fun verify() {
////        Log.d("DEMO_APP", "=== VERIFICATION STARTED ===")
////
////        val deviceResult = deviceBindingManager.verifyCurrentDevice()
////        val simResult = simBindingManager.verifyCurrentSim()
////
////        Log.d("DEMO_APP", "Device Verification Result: $deviceResult")
////        Log.d("DEMO_APP", "SIM Verification Result: $simResult")
////
////        val message = when {
////            deviceResult is DeviceBindingManager.VerificationResult.NotBound ->
////                "⚠️ Device not bound yet. Please bind device first."
////
////            deviceResult is DeviceBindingManager.VerificationResult.Mismatch -> {
////                Log.d("DEMO_APP", "❌ Device mismatch detected!")
////                "❌ DEVICE MISMATCH! This device is not the bound device."
////            }
////
////            deviceResult is DeviceBindingManager.VerificationResult.Verified &&
////                    simResult is SimBindingManager.SimVerificationResult.NotBound -> {
////                Log.d("DEMO_APP", "✓ Device verified, SIM not bound")
////                "✓ Device verified! ⚠️ SIM not bound yet."
////            }
////
////            deviceResult is DeviceBindingManager.VerificationResult.Verified &&
////                    simResult is SimBindingManager.SimVerificationResult.Mismatch -> {
////                Log.d("DEMO_APP", "❌ SIM mismatch detected!")
////                "⚠️ Device verified! ❌ SIM MISMATCH! Different SIM detected."
////            }
////
////            deviceResult is DeviceBindingManager.VerificationResult.Verified &&
////                    simResult is SimBindingManager.SimVerificationResult.Verified -> {
////                Log.d("DEMO_APP", "✅ Full verification passed!")
////                "✅ FULL VERIFICATION PASSED! Device and SIM both match."
////            }
////
////            simResult is SimBindingManager.SimVerificationResult.PermissionDenied -> {
////                Log.d("DEMO_APP", "⚠️ Permission denied for SIM verification")
////                "⚠️ Phone permission denied. Cannot verify SIM."
////            }
////
////            else -> {
////                Log.d("DEMO_APP", "Unknown verification state")
////                "Unknown verification state"
////            }
////        }
////
////        tvVerificationResult.text = message
////        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
////
////        Log.d("DEMO_APP", "=== VERIFICATION COMPLETED ===")
////    }
//// Replace the SIM verification section in verify() function
//    private fun verify() {
//        Log.d("DEMO_APP", "=== VERIFICATION STARTED ===")
//
//        val deviceResult = deviceBindingManager.verifyCurrentDevice()
//        val simResult = simBindingManager.verifyCurrentSim()
//
//        Log.d("DEMO_APP", "Device Verification Result: $deviceResult")
//        Log.d("DEMO_APP", "SIM Verification Result: $simResult")
//
//        val currentOperator = simBindingManager.getSimOperatorName()
//        val savedOperator = simBindingManager.getSavedOperator()
//
//        val message = when {
//            deviceResult is DeviceBindingManager.VerificationResult.NotBound ->
//                "⚠️ Device not bound yet. Please bind device first."
//
//            deviceResult is DeviceBindingManager.VerificationResult.Mismatch -> {
//                Log.d("DEMO_APP", "❌ Device mismatch detected!")
//                "❌ DEVICE MISMATCH! This device is not the bound device."
//            }
//
//            deviceResult is DeviceBindingManager.VerificationResult.Verified &&
//                    simResult is SimBindingManager.SimVerificationResult.NotBound -> {
//                Log.d("DEMO_APP", "✓ Device verified, SIM not bound")
//                "✓ Device verified! ⚠️ SIM not bound yet.\nCurrent SIM: ${currentOperator ?: "Unknown"}"
//            }
//
//            deviceResult is DeviceBindingManager.VerificationResult.Verified &&
//                    simResult is SimBindingManager.SimVerificationResult.Mismatch -> {
//                Log.d("DEMO_APP", "❌ SIM mismatch detected! Saved: $savedOperator, Current: $currentOperator")
//                "⚠️ SIM CHANGED DETECTED!\nOld: $savedOperator\nNew: ${currentOperator ?: "Unknown"}\nPlease re-bind SIM."
//            }
//
//            deviceResult is DeviceBindingManager.VerificationResult.Verified &&
//                    simResult is SimBindingManager.SimVerificationResult.Verified -> {
//                Log.d("DEMO_APP", "✅ Full verification passed! SIM: $currentOperator")
//                "✅ FULL VERIFICATION PASSED!\nDevice and SIM both match.\nSIM: $currentOperator"
//            }
//
//            simResult is SimBindingManager.SimVerificationResult.PermissionDenied -> {
//                Log.d("DEMO_APP", "⚠️ Permission denied for SIM verification")
//                "⚠️ Phone permission denied. Cannot verify SIM."
//            }
//
//            else -> {
//                Log.d("DEMO_APP", "Unknown verification state")
//                "Unknown verification state"
//            }
//        }
//
//        tvVerificationResult.text = message
//        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
//
//        Log.d("DEMO_APP", "=== VERIFICATION COMPLETED ===")
//    }
//    /**
//     * Reset all bindings
//     */
//    private fun resetBindings() {
//        Log.d("DEMO_APP", "=== RESETTING ALL BINDINGS ===")
//
//        deviceBindingManager.clearBinding()
//        simBindingManager.clearBinding()
//
//        Log.d("DEMO_APP", "Device binding cleared")
//        Log.d("DEMO_APP", "SIM binding cleared")
//
//        Toast.makeText(this, "All bindings cleared", Toast.LENGTH_SHORT).show()
//        updateUI()
//        tvVerificationResult.text = "Bindings reset. Tap Verify to check."
//
//        Log.d("DEMO_APP", "=== RESET COMPLETED ===")
//    }
//
//    /**
//     * Update UI with current binding status
//     */
//    private fun updateUI() {
//        // Update Device UI
//        val bindingInfo = deviceBindingManager.getBindingInfo()
//
//        if (bindingInfo.isBound) {
//            tvDeviceStatus.text = "Status: ✓ BOUND"
//            tvDeviceFingerprint.text = "Fingerprint: ${bindingInfo.deviceFingerprint?.take(32)}..."
//            Log.d("DEMO_APP", "UI Update - Device: BOUND (${bindingInfo.deviceFingerprint?.take(16)}...)")
//        } else {
//            tvDeviceStatus.text = "Status: ❌ NOT BOUND"
//            tvDeviceFingerprint.text = "Fingerprint: --"
//            Log.d("DEMO_APP", "UI Update - Device: NOT BOUND")
//        }
//
//        // Update SIM UI
//        val simBindingInfo = simBindingManager.getBindingInfo()
//        if (simBindingInfo.isBound) {
//            tvSimStatus.text = "Status: ✓ BOUND"
//            tvSimInfo.text = "SIM Hash: ${simBindingInfo.simHash?.take(32)}...\nPhone: ${simBindingInfo.msisdn ?: "Unknown"}"
//            Log.d("DEMO_APP", "UI Update - SIM: BOUND (${simBindingInfo.simHash?.take(16)}...)")
//        } else {
//            tvSimStatus.text = "Status: ❌ NOT BOUND"
//            tvSimInfo.text = "SIM Info: --"
//            Log.d("DEMO_APP", "UI Update - SIM: NOT BOUND")
//        }
//    }
//
//    /**
//     * Show diagnostic dialog for SIM issues
//     */
//    private fun showSimDiagnosticDialog() {
//        Log.d("DEMO_APP", "Showing SIM diagnostic dialog")
//
//        val diagnosticInfo = """
//            SIM DIAGNOSTIC RESULTS:
//
//            ┌─────────────────────────────────┐
//            │ PERMISSION STATUS               │
//            ├─────────────────────────────────┤
//            │ Phone Permission: ${if (simBindingManager.hasPhonePermission()) "✅ GRANTED" else "❌ DENIED"}
//            │
//            │ SIM CARD STATUS                 │
//            ├─────────────────────────────────┤
//            │ SIM State: ${simBindingManager.getSimStateString()}
//            │
//            │ DATA RETRIEVED                  │
//            ├─────────────────────────────────┤
//            │ IMSI: ${simBindingManager.getImsi() ?: "❌ null"}
//            │ Phone Number: ${simBindingManager.getMsisdn() ?: "❌ null"}
//            │ SIM Serial: ${simBindingManager.getSimSerialNumber() ?: "❌ null"}
//            │ Operator: ${simBindingManager.getSimOperatorName() ?: "❌ null"}
//            │ Operator Code: ${simBindingManager.getSimOperatorCode() ?: "❌ null"}
//            │ Country: ${simBindingManager.getSimCountryIso() ?: "❌ null"}
//            │
//            │ NETWORK INFORMATION             │
//            ├─────────────────────────────────┤
//            │ Network Operator: ${simBindingManager.getNetworkOperatorName() ?: "❌ null"}
//            │ Phone Type: ${simBindingManager.getPhoneTypeString()}
//            │ Network Type: ${simBindingManager.getNetworkTypeString()}
//            │
//            │ SOLUTIONS                       │
//            ├─────────────────────────────────┤
//            │ 1. Check SIM is inserted
//            │ 2. Grant Phone permission in Settings
//            │ 3. Restart the app
//            │ 4. Restart the device
//            │ 5. For Android 10+, some data is restricted
//            └─────────────────────────────────┘
//        """.trimIndent()
//
//        Log.d("DEMO_APP", diagnosticInfo)
//
//        AlertDialog.Builder(this)
//            .setTitle("📱 SIM Diagnosis")
//            .setMessage(diagnosticInfo)
//            .setPositiveButton("OK") { _, _ ->
//                Log.d("DEMO_APP", "Diagnostic dialog closed")
//            }
//            .setNeutralButton("Request Permission") { _, _ ->
//                Log.d("DEMO_APP", "Requesting permission from dialog")
//                checkPermissions()
//            }
//            .show()
//    }
//
//    /**
//     * Check and request phone permissions
//     */
//    private fun checkPermissions() {
//        Log.d("DEMO_APP", "Checking phone permissions")
//
//        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
//            != PackageManager.PERMISSION_GRANTED) {
//            Log.d("DEMO_APP", "Phone permission not granted, requesting...")
//            ActivityCompat.requestPermissions(
//                this,
//                arrayOf(Manifest.permission.READ_PHONE_STATE),
//                PERMISSION_REQUEST_CODE
//            )
//        } else {
//            Log.d("DEMO_APP", "Phone permission already granted")
//        }
//    }
//
//    /**
//     * Handle permission request result
//     */
//    override fun onRequestPermissionsResult(
//        requestCode: Int,
//        permissions: Array<out String>,
//        grantResults: IntArray
//    ) {
//        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
//
//        when (requestCode) {
//            PERMISSION_REQUEST_CODE -> {
//                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
//                    Log.d("DEMO_APP", "✅ Phone permission granted by user")
//                    Toast.makeText(this, "✅ Permission granted! You can now bind SIM", Toast.LENGTH_SHORT).show()
//                    updateUI()
//                    // Log SIM info now that permission is granted
//                    simBindingManager.logAllSimInfo()
//                } else {
//                    Log.d("DEMO_APP", "❌ Phone permission denied by user")
//                    Toast.makeText(this, "❌ Permission denied. SIM binding will not work", Toast.LENGTH_LONG).show()
//                }
//            }
//        }
//    }
//
//    /**
//     * Log lifecycle for debugging
//     */
//    override fun onResume() {
//        super.onResume()
//        Log.d("DEMO_APP", "App resumed - Refreshing UI")
//        updateUI()
//    }
//}