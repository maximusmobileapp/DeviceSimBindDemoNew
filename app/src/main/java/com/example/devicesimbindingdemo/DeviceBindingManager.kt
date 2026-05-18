package com.example.devicesimbinding

import android.content.Context
import android.provider.Settings
import android.os.Build
import android.util.Log
import java.security.MessageDigest

class DeviceBindingManager(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "DeviceBindingPrefs"
        private const val KEY_DEVICE_FINGERPRINT = "device_fingerprint"
        private const val KEY_IS_BOUND = "is_device_bound"
        private const val KEY_BOUND_TIMESTAMP = "bound_timestamp"
    }

    /**
     * Generate unique device fingerprint using SHA-256
     */
    fun generateDeviceFingerprint(): String {
        val fingerprint = StringBuilder()

        // 1. Hardware information
        fingerprint.append("BRAND=${Build.BRAND}|")
        fingerprint.append("MODEL=${Build.MODEL}|")
        fingerprint.append("DEVICE=${Build.DEVICE}|")
        fingerprint.append("PRODUCT=${Build.PRODUCT}|")
        fingerprint.append("MANUFACTURER=${Build.MANUFACTURER}|")
        fingerprint.append("HARDWARE=${Build.HARDWARE}|")
        fingerprint.append("BOARD=${Build.BOARD}|")

        // 2. Android ID (unique per app installation)
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        )
        fingerprint.append("ANDROID_ID=$androidId|")

        // 3. OS Information
        fingerprint.append("SDK=${Build.VERSION.SDK_INT}|")
        fingerprint.append("RELEASE=${Build.VERSION.RELEASE}|")

        // Generate SHA-256 hash
        return hashSHA256(fingerprint.toString())
    }

    /**
     * Save device binding locally
     */
    fun saveDeviceBinding(deviceFingerprint: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString(KEY_DEVICE_FINGERPRINT, deviceFingerprint)
            putBoolean(KEY_IS_BOUND, true)
            putLong(KEY_BOUND_TIMESTAMP, System.currentTimeMillis())
            apply()
        }
    }

    /**
     * Verify if current device matches bound device
     */
    fun verifyCurrentDevice(): VerificationResult {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedFingerprint = prefs.getString(KEY_DEVICE_FINGERPRINT, null)
        val isBound = prefs.getBoolean(KEY_IS_BOUND, false)

        if (!isBound || savedFingerprint == null) {
            return VerificationResult.NotBound
        }

        val currentFingerprint = generateDeviceFingerprint()

        return if (savedFingerprint == currentFingerprint) {
            VerificationResult.Verified
        } else {
            VerificationResult.Mismatch
        }
    }

    /**
     * Get saved binding info
     */
    fun getBindingInfo(): BindingInfo {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val fingerprint = prefs.getString(KEY_DEVICE_FINGERPRINT, null)
        val isBound = prefs.getBoolean(KEY_IS_BOUND, false)
        val timestamp = prefs.getLong(KEY_BOUND_TIMESTAMP, 0)

        return BindingInfo(
            isBound = isBound,
            deviceFingerprint = fingerprint,
            boundTimestamp = timestamp
        )
    }

    /**
     * Clear device binding (logout / reset)
     */
    fun clearBinding() {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }

    private fun hashSHA256(input: String): String {
        return try {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            bytes.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }

    /**
     * Log all device information
     */
    fun logAllDeviceInfo() {
        Log.d("DeviceBinding", "========== DEVICE INFORMATION ==========")
        Log.d("DeviceBinding", "Brand: ${Build.BRAND}")
        Log.d("DeviceBinding", "Model: ${Build.MODEL}")
        Log.d("DeviceBinding", "Device: ${Build.DEVICE}")
        Log.d("DeviceBinding", "Product: ${Build.PRODUCT}")
        Log.d("DeviceBinding", "Manufacturer: ${Build.MANUFACTURER}")
        Log.d("DeviceBinding", "Hardware: ${Build.HARDWARE}")
        Log.d("DeviceBinding", "Board: ${Build.BOARD}")
        Log.d("DeviceBinding", "Bootloader: ${Build.BOOTLOADER}")
        Log.d("DeviceBinding", "Host: ${Build.HOST}")
        Log.d("DeviceBinding", "Brand: ${Build.BRAND}")
        Log.d("DeviceBinding", "Display: ${Build.DISPLAY}")
        Log.d("DeviceBinding", "Fingerprint: ${Build.FINGERPRINT}")
        Log.d("DeviceBinding", "ID: ${Build.ID}")
        Log.d("DeviceBinding", "Tags: ${Build.TAGS}")
        Log.d("DeviceBinding", "Type: ${Build.TYPE}")
        Log.d("DeviceBinding", "User: ${Build.USER}")

        // Android ID
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        )
        Log.d("DeviceBinding", "Android ID: $androidId")

        // OS Version
        Log.d("DeviceBinding", "OS Version: ${Build.VERSION.RELEASE}")
        Log.d("DeviceBinding", "SDK Version: ${Build.VERSION.SDK_INT}")
        Log.d("DeviceBinding", "Security Patch: ${Build.VERSION.SECURITY_PATCH}")

        // Generated Fingerprint
        val fingerprint = generateDeviceFingerprint()
        Log.d("DeviceBinding", "Generated Device Fingerprint: $fingerprint")
        Log.d("DeviceBinding", "==========================================")
    }

    // Result classes
    sealed class VerificationResult {
        object Verified : VerificationResult()
        object NotBound : VerificationResult()
        object Mismatch : VerificationResult()
    }

    data class BindingInfo(
        val isBound: Boolean,
        val deviceFingerprint: String?,
        val boundTimestamp: Long
    )
}