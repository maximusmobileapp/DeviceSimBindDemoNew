package com.example.devicesimbindingdemo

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
        private const val TAG = "DeviceBinding"
    }

    fun generateDeviceFingerprint(): String {
        val fingerprint = StringBuilder()

        // Hardware information
        fingerprint.append("BRAND=${Build.BRAND}|")
        fingerprint.append("MODEL=${Build.MODEL}|")
        fingerprint.append("DEVICE=${Build.DEVICE}|")
        fingerprint.append("PRODUCT=${Build.PRODUCT}|")
        fingerprint.append("MANUFACTURER=${Build.MANUFACTURER}|")
        fingerprint.append("HARDWARE=${Build.HARDWARE}|")
        fingerprint.append("BOARD=${Build.BOARD}|")

        // Android ID (unique per app installation)
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        )
        fingerprint.append("ANDROID_ID=$androidId|")

        // OS Information
        fingerprint.append("SDK=${Build.VERSION.SDK_INT}|")
        fingerprint.append("RELEASE=${Build.VERSION.RELEASE}|")

        return hashSHA256(fingerprint.toString())
    }

    fun saveDeviceBinding(deviceFingerprint: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString(KEY_DEVICE_FINGERPRINT, deviceFingerprint)
            putBoolean(KEY_IS_BOUND, true)
            putLong(KEY_BOUND_TIMESTAMP, System.currentTimeMillis())
            apply()
        }
        Log.d(TAG, "Device binding saved")
    }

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

    fun getBindingInfo(): BindingInfo {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return BindingInfo(
            isBound = prefs.getBoolean(KEY_IS_BOUND, false),
            deviceFingerprint = prefs.getString(KEY_DEVICE_FINGERPRINT, null),
            boundTimestamp = prefs.getLong(KEY_BOUND_TIMESTAMP, 0)
        )
    }

    fun clearBinding() {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        Log.d(TAG, "Device binding cleared")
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