package com.example.devicesimbindingdemo

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.biometric.BiometricManager
import android.Manifest
import android.content.pm.PackageManager
import com.example.devicesimbinding.DeviceBindingManager

class DebugLogger(private val context: Context) {

    companion object {
        private const val TAG = "DeviceSimBinding"
        private const val SEPARATOR = "=========================================="
    }

    /**
     * Log ALL device information at once
     */
    fun logAllDeviceInfo() {
        Log.d(TAG, SEPARATOR)
        Log.d(TAG, "📱 DEVICE INFORMATION")
        Log.d(TAG, SEPARATOR)

        // Hardware Info
        Log.d(TAG, "🏷️ BRAND: ${Build.BRAND}")
        Log.d(TAG, "🏷️ MODEL: ${Build.MODEL}")
        Log.d(TAG, "🏷️ DEVICE: ${Build.DEVICE}")
        Log.d(TAG, "🏷️ PRODUCT: ${Build.PRODUCT}")
        Log.d(TAG, "🏷️ MANUFACTURER: ${Build.MANUFACTURER}")
        Log.d(TAG, "🏷️ HARDWARE: ${Build.HARDWARE}")
        Log.d(TAG, "🏷️ BOARD: ${Build.BOARD}")

        // OS Info
        Log.d(TAG, "🖥️ OS VERSION: ${Build.VERSION.RELEASE}")
        Log.d(TAG, "🖥️ SDK VERSION: ${Build.VERSION.SDK_INT}")
        Log.d(TAG, "🖥️ SECURITY PATCH: ${Build.VERSION.SECURITY_PATCH}")

        // Android ID
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        )
        Log.d(TAG, "🔑 ANDROID ID: $androidId")

        // Device Fingerprint
        val deviceBindingManager = DeviceBindingManager(context)
        val fingerprint = deviceBindingManager.generateDeviceFingerprint()
        Log.d(TAG, "🔐 DEVICE FINGERPRINT: $fingerprint")

        // Check binding status
        val bindingInfo = deviceBindingManager.getBindingInfo()
        Log.d(TAG, "📌 DEVICE BOUND: ${bindingInfo.isBound}")
        if (bindingInfo.isBound) {
            Log.d(TAG, "📌 BOUND AT: ${java.util.Date(bindingInfo.boundTimestamp)}")
            Log.d(TAG, "📌 SAVED FINGERPRINT: ${bindingInfo.deviceFingerprint}")
        }

        Log.d(TAG, SEPARATOR)
    }

    /**
     * Log ALL SIM information at once
     */
    fun logAllSimInfo() {
        Log.d(TAG, SEPARATOR)
        Log.d(TAG, "📱 SIM INFORMATION")
        Log.d(TAG, SEPARATOR)

        val simManager = SimBindingManager(context)

        // Check permission
        if (!simManager.hasPhonePermission()) {
            Log.d(TAG, "⚠️ READ_PHONE_STATE PERMISSION NOT GRANTED")
            Log.d(TAG, "   Add to AndroidManifest.xml and request permission")
            Log.d(TAG, SEPARATOR)
            return
        }

        // SIM Basic Info
        Log.d(TAG, "💳 SIM STATE: ${simManager.getSimStateString()}")
        Log.d(TAG, "💳 OPERATOR NAME: ${simManager.getSimOperatorName() ?: "null"}")
        Log.d(TAG, "💳 OPERATOR CODE: ${simManager.getSimOperatorCode() ?: "null"}")
        Log.d(TAG, "💳 COUNTRY ISO: ${simManager.getSimCountryIso() ?: "null"}")
        Log.d(TAG, "💳 SIM SERIAL (ICCID): ${simManager.getSimSerialNumber() ?: "null"}")
        Log.d(TAG, "💳 IMSI: ${simManager.getImsi() ?: "null"}")
        Log.d(TAG, "💳 PHONE NUMBER (MSISDN): ${simManager.getMsisdn() ?: "null"}")

        // Network Info
        Log.d(TAG, "📶 NETWORK OPERATOR: ${simManager.getNetworkOperatorName() ?: "null"}")
        Log.d(TAG, "📶 PHONE TYPE: ${simManager.getPhoneTypeString()}")
        Log.d(TAG, "📶 NETWORK TYPE: ${simManager.getNetworkTypeString()}")

        // Subscription ID
        Log.d(TAG, "🆔 SUBSCRIPTION ID: ${simManager.getSubscriptionId() ?: "null"}")

        // SIM Hash
        val simHash = simManager.generateSimHash()
        Log.d(TAG, "🔐 SIM HASH: $simHash")

        // Binding Status
        val bindingInfo = simManager.getBindingInfo()
        Log.d(TAG, "📌 SIM BOUND: ${bindingInfo.isBound}")
        if (bindingInfo.isBound) {
            Log.d(TAG, "📌 SAVED SIM HASH: ${bindingInfo.simHash}")
            Log.d(TAG, "📌 SAVED PHONE: ${bindingInfo.msisdn ?: "null"}")
            Log.d(TAG, "📌 BOUND AT: ${java.util.Date(bindingInfo.boundTimestamp)}")
            Log.d(TAG, "📌 SAVED OPERATOR: ${simManager.getSavedOperator() ?: "null"}")
        }

        Log.d(TAG, SEPARATOR)
    }

    /**
     * Log biometric availability and status
     */
    fun logBiometricInfo() {
        Log.d(TAG, SEPARATOR)
        Log.d(TAG, "🔐 BIOMETRIC INFORMATION")
        Log.d(TAG, SEPARATOR)

        val biometricManager = BiometricManager.from(context)

        // Check biometric availability
        val canAuthenticate = biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)

        when (canAuthenticate) {
            BiometricManager.BIOMETRIC_SUCCESS -> {
                Log.d(TAG, "✅ BIOMETRIC AVAILABLE")
                Log.d(TAG, "   - Fingerprint/Face recognition is ready")
                Log.d(TAG, "   - Hardware available and enrolled")
            }
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> {
                Log.d(TAG, "❌ NO BIOMETRIC HARDWARE")
                Log.d(TAG, "   - Device doesn't have fingerprint/face sensor")
            }
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> {
                Log.d(TAG, "⚠️ BIOMETRIC HARDWARE UNAVAILABLE")
                Log.d(TAG, "   - Temporarily unavailable")
            }
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                Log.d(TAG, "⚠️ NO BIOMETRICS ENROLLED")
                Log.d(TAG, "   - User hasn't set up fingerprint/face in device settings")
            }
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> {
                Log.d(TAG, "⚠️ SECURITY UPDATE REQUIRED")
            }
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> {
                Log.d(TAG, "❌ BIOMETRIC UNSUPPORTED")
            }
            else -> {
                Log.d(TAG, "❓ UNKNOWN STATUS: $canAuthenticate")
            }
        }

        // Check device locking requirement
        Log.d(TAG, "🔒 DEVICE SECURE: ${isDeviceSecure()}")

        Log.d(TAG, SEPARATOR)
    }

    /**
     * Log ALL information (Device + SIM + Biometric)
     */
    fun logEverything() {
        Log.d(TAG, "")
        Log.d(TAG, "╔══════════════════════════════════════════════════════╗")
        Log.d(TAG, "║         DEVICE SIM BINDING - COMPLETE LOG            ║")
        Log.d(TAG, "╚══════════════════════════════════════════════════════╝")
        Log.d(TAG, "")

        logAllDeviceInfo()
        logAllSimInfo()
        logBiometricInfo()

        Log.d(TAG, "")
        Log.d(TAG, "╔══════════════════════════════════════════════════════╗")
        Log.d(TAG, "║                    LOG COMPLETE                       ║")
        Log.d(TAG, "╚══════════════════════════════════════════════════════╝")
    }

    private fun isDeviceSecure(): Boolean {
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            keyguardManager.isDeviceSecure
        } else {
            keyguardManager.isKeyguardSecure
        }
    }
}