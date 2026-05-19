package com.example.devicesimbindingdemo

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.*

class MainActivity : AppCompatActivity() {

    private lateinit var tvDeviceStatus: TextView
    private lateinit var tvDeviceFingerprint: TextView
    private lateinit var tvSimStatus: TextView
    private lateinit var tvSimInfo: TextView
    private lateinit var tvResult: TextView
    private lateinit var btnVerify: Button
    private lateinit var btnReset: Button
    private lateinit var btnLogout: Button

    private lateinit var deviceBindingManager: DeviceBindingManager
    private lateinit var simBindingManager: SimBindingManager
    private var currentUserId = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        deviceBindingManager = DeviceBindingManager(this)
        simBindingManager = SimBindingManager(this)

        // Get userId from SharedPreferences or intent
        currentUserId = getSharedPreferences("DeviceBindingPrefs", MODE_PRIVATE)
            .getString("msisdn", "7249692279") ?: "7249692279"

        initViews()
        setupClickListeners()
        updateUI()
        verifyWithServer()
    }

    private fun initViews() {
        tvDeviceStatus = findViewById(R.id.tvDeviceStatus)
        tvDeviceFingerprint = findViewById(R.id.tvDeviceFingerprint)
        tvSimStatus = findViewById(R.id.tvSimStatus)
        tvSimInfo = findViewById(R.id.tvSimInfo)
        tvResult = findViewById(R.id.tvResult)
        btnVerify = findViewById(R.id.btnVerify)
        btnReset = findViewById(R.id.btnReset)
        btnLogout = findViewById(R.id.btnLogout)
    }

    private fun setupClickListeners() {
        btnVerify.setOnClickListener { verifyWithServer() }
        btnReset.setOnClickListener { resetBindings() }
        btnLogout.setOnClickListener { logout() }
    }

    private fun verifyWithServer() {
        tvResult.visibility = TextView.VISIBLE
        tvResult.text = "Verifying with server..."

        val deviceHash = deviceBindingManager.generateDeviceFingerprint()
        val simHash = simBindingManager.generateSimHash()
        val simOperator = simBindingManager.getSimOperatorName() ?: ""

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val response = ApiClient.api.verifyBinding(
                    VerifyBindingRequest(
                        userId = currentUserId,
                        deviceHash = deviceHash,
                        simHash = simHash,
                        simOperator = simOperator
                    )
                )

                withContext(Dispatchers.Main) {
                    when {
                        response.needsRegistration -> {
                            tvResult.text = "⚠️ No binding found. Please login again."
                            tvResult.setTextColor(0xFFFF9800.toInt())
                            showReAuthDialog("No binding found. Please login again.")
                        }
                        response.simMismatch -> {
                            tvResult.text = "⚠️ SIM CHANGED! Please re-verify your identity."
                            tvResult.setTextColor(0xFFFF5722.toInt())
                            showReAuthDialog("SIM card has been changed! Please re-verify.")
                        }
                        response.deviceMismatch -> {
                            tvResult.text = "❌ DEVICE CHANGED! Please re-register."
                            tvResult.setTextColor(0xFFF44336.toInt())
                            showReAuthDialog("Device has been changed! Please login again.")
                        }
                        response.verified -> {
                            tvResult.text = "✅ VERIFIED! Device and SIM match."
                            tvResult.setTextColor(0xFF4CAF50.toInt())
                            Toast.makeText(this@MainActivity, "✅ Verified with server!", Toast.LENGTH_SHORT).show()
                        }
                        else -> {
                            tvResult.text = response.message
                            tvResult.setTextColor(0xFFF44336.toInt())
                        }
                    }
                    updateUI()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    tvResult.text = "Server error: ${e.message}"
                    tvResult.setTextColor(0xFFF44336.toInt())
                    Toast.makeText(this@MainActivity, "Cannot connect to server", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun resetBindings() {
        AlertDialog.Builder(this)
            .setTitle("Reset Bindings")
            .setMessage("Are you sure you want to clear all local bindings?")
            .setPositiveButton("Reset") { _, _ ->
                deviceBindingManager.clearBinding()
                simBindingManager.clearBinding()
                updateUI()
                tvResult.visibility = TextView.VISIBLE
                tvResult.text = "🗑️ Local bindings cleared"
                tvResult.setTextColor(0xFF4CAF50.toInt())
                Toast.makeText(this, "Bindings cleared", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showReAuthDialog(message: String) {
        AlertDialog.Builder(this)
            .setTitle("Authentication Required")
            .setMessage(message)
            .setPositiveButton("Login Again") { _, _ ->
                logout()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun logout() {
        // Clear local data
        deviceBindingManager.clearBinding()
        simBindingManager.clearBinding()

        // Go to login screen
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun updateUI() {
        val deviceInfo = deviceBindingManager.getBindingInfo()
        val simInfo = simBindingManager.getBindingInfo()
        val currentSimOperator = simBindingManager.getSimOperatorName()

        if (deviceInfo.isBound) {
            tvDeviceStatus.text = "Status: ✓ BOUND"
            tvDeviceStatus.setTextColor(0xFF4CAF50.toInt())
            tvDeviceFingerprint.text = "Fingerprint: ${deviceInfo.deviceFingerprint?.take(32)}..."
        } else {
            tvDeviceStatus.text = "Status: ❌ NOT BOUND"
            tvDeviceStatus.setTextColor(0xFFF44336.toInt())
            tvDeviceFingerprint.text = "Fingerprint: --"
        }

        if (simInfo.isBound) {
            tvSimStatus.text = "Status: ✓ BOUND"
            tvSimStatus.setTextColor(0xFF4CAF50.toInt())
            tvSimInfo.text = "Operator: ${currentSimOperator ?: "Unknown"}\nPhone: ${simInfo.msisdn ?: "Unknown"}"
        } else {
            tvSimStatus.text = "Status: ❌ NOT BOUND"
            tvSimStatus.setTextColor(0xFFF44336.toInt())
            tvSimInfo.text = "SIM Info: --"
        }
    }
}