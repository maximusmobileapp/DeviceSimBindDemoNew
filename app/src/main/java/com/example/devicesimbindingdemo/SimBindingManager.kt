package com.example.devicesimbindingdemo

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.app.ActivityCompat
import java.security.MessageDigest
//import android.telephony.SubscriptionManager

class SimBindingManager(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "SimBindingPrefs"
        private const val KEY_SIM_HASH = "sim_hash"
        private const val KEY_MSISDN = "msisdn"
        private const val KEY_IS_BOUND = "is_sim_bound"
        private const val KEY_BOUND_TIMESTAMP = "sim_bound_timestamp"
        private const val KEY_BOUND_OPERATOR = "bound_operator"
        private const val KEY_BOUND_OPERATOR_CODE = "bound_operator_code"
    }

    private val telephonyManager: TelephonyManager by lazy {
        context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    }

    /**
     * Check if READ_PHONE_STATE permission is granted
     */
    fun hasPhonePermission(): Boolean {
        return ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Get IMSI (International Mobile Subscriber Identity)
     * Returns null if permission denied or SIM not available
     */
    fun getImsi(): String? {
        if (!hasPhonePermission()) {
            return null
        }

        return try {
            telephonyManager.subscriberId
        } catch (e: SecurityException) {
            Log.e("SIMBinding", "SecurityException getting IMSI: ${e.message}")
            null
        }
    }

    /**
     * Get MSISDN (phone number)
     */
    fun getMsisdn(): String? {
        if (!hasPhonePermission()) {
            return null
        }

        return try {
            telephonyManager.line1Number
        } catch (e: SecurityException) {
            Log.e("SIMBinding", "SecurityException getting MSISDN: ${e.message}")
            null
        }
    }

    /**
     * Get SIM serial number (ICCID)
     */
    fun getSimSerialNumber(): String? {
        if (!hasPhonePermission()) {
            return null
        }

        return try {
            telephonyManager.simSerialNumber
        } catch (e: SecurityException) {
            Log.e("SIMBinding", "SecurityException getting SIM Serial: ${e.message}")
            null
        }
    }

    /**
     * Get SIM operator name
     */
    fun getSimOperatorName(): String? {
        if (!hasPhonePermission()) {
            return null
        }

        return try {
            telephonyManager.simOperatorName
        } catch (e: SecurityException) {
            Log.e("SIMBinding", "SecurityException getting Operator Name: ${e.message}")
            null
        }
    }
    fun getSubscriptionId(): Int? {
        if (!hasPhonePermission()) return null

        return try {
            val subscriptionManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
            val subscriptions = subscriptionManager.activeSubscriptionInfoList
            subscriptions?.firstOrNull()?.subscriptionId
        } catch (e: Exception) {
            Log.e("SIMBinding", "Error getting subscription ID: ${e.message}")
            null
        }
    }

    /**
     * Get SIM operator code (MCC+MNC)
     */
    fun getSimOperatorCode(): String? {
        if (!hasPhonePermission()) {
            return null
        }

        return try {
            telephonyManager.simOperator
        } catch (e: SecurityException) {
            Log.e("SIMBinding", "SecurityException getting Operator Code: ${e.message}")
            null
        }
    }

    /**
     * Get SIM country ISO
     */
    fun getSimCountryIso(): String? {
        if (!hasPhonePermission()) {
            return null
        }

        return try {
            telephonyManager.simCountryIso
        } catch (e: SecurityException) {
            Log.e("SIMBinding", "SecurityException getting Country ISO: ${e.message}")
            null
        }
    }

    /**
     * Get network operator name
     */
    fun getNetworkOperatorName(): String? {
        if (!hasPhonePermission()) {
            return null
        }

        return try {
            telephonyManager.networkOperatorName
        } catch (e: SecurityException) {
            Log.e("SIMBinding", "SecurityException getting Network Operator: ${e.message}")
            null
        }
    }

    /**
     * Get SIM state as readable string
     */
    fun getSimStateString(): String {
        return when (telephonyManager.simState) {
            TelephonyManager.SIM_STATE_ABSENT -> "ABSENT (No SIM Card)"
            TelephonyManager.SIM_STATE_UNKNOWN -> "UNKNOWN"
            TelephonyManager.SIM_STATE_PIN_REQUIRED -> "PIN REQUIRED"
            TelephonyManager.SIM_STATE_PUK_REQUIRED -> "PUK REQUIRED"
            TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "NETWORK LOCKED"
            TelephonyManager.SIM_STATE_READY -> "READY (SIM Card Present)"
            else -> "UNKNOWN STATE: ${telephonyManager.simState}"
        }
    }

    /**
     * Get phone type as readable string
     */
    fun getPhoneTypeString(): String {
        return when (telephonyManager.phoneType) {
            TelephonyManager.PHONE_TYPE_NONE -> "NONE (No Radio)"
            TelephonyManager.PHONE_TYPE_GSM -> "GSM"
            TelephonyManager.PHONE_TYPE_CDMA -> "CDMA"
            TelephonyManager.PHONE_TYPE_SIP -> "SIP"
            else -> "UNKNOWN"
        }
    }

    /**
     * Get network type as readable string
     */
    fun getNetworkTypeString(): String {
        return when (telephonyManager.networkType) {
            TelephonyManager.NETWORK_TYPE_GPRS -> "GPRS"
            TelephonyManager.NETWORK_TYPE_EDGE -> "EDGE"
            TelephonyManager.NETWORK_TYPE_UMTS -> "UMTS"
            TelephonyManager.NETWORK_TYPE_HSDPA -> "HSDPA"
            TelephonyManager.NETWORK_TYPE_HSUPA -> "HSUPA"
            TelephonyManager.NETWORK_TYPE_HSPA -> "HSPA"
            TelephonyManager.NETWORK_TYPE_LTE -> "LTE"
            TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
            else -> "Unknown (${telephonyManager.networkType})"
        }
    }

    /**
     * Generate SIM hash from IMSI and other SIM data
     */
//    fun generateSimHash(): String {
//        val imsi = getImsi()
//        val simSerial = getSimSerialNumber()
//        val operator = getSimOperatorName()
//        val operatorCode = getSimOperatorCode()
//
//        val simData = StringBuilder()
//        simData.append("IMSI=${imsi ?: "unknown"}|")
//        simData.append("SERIAL=${simSerial ?: "unknown"}|")
//        simData.append("OPERATOR=${operator ?: "unknown"}|")
//        simData.append("OPERATOR_CODE=${operatorCode ?: "unknown"}|")
//        simData.append("COUNTRY=${getSimCountryIso() ?: "unknown"}|")
//
//        return hashSHA256(simData.toString())
//    }
//

    /**
     * Generate SIM hash from accessible data (Android 10+ compatible)
     */
    /**
     * Generate SIM hash from accessible data only
     */
    fun generateSimHash(): String {
        val operatorName = getSimOperatorName() ?: "unknown"
        val operatorCode = getSimOperatorCode() ?: "unknown"
        val countryIso = getSimCountryIso() ?: "unknown"

        val simData = "$operatorName|$operatorCode|$countryIso"
        Log.d("SIMBinding", "Generating hash from: $simData")
        return hashSHA256(simData)
    }



    /**
     * Save SIM binding - stores operator info instead of IMSI
     */
    fun saveSimBinding(simHash: String, msisdn: String?) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString(KEY_SIM_HASH, simHash)
            putString(KEY_MSISDN, msisdn)
            putString(KEY_BOUND_OPERATOR, getSimOperatorName())
            putString(KEY_BOUND_OPERATOR_CODE, getSimOperatorCode())
            putBoolean(KEY_IS_BOUND, true)
            putLong(KEY_BOUND_TIMESTAMP, System.currentTimeMillis())
            apply()
        }
        Log.d("SIMBinding", "SIM binding saved with operator: ${getSimOperatorName()}")
    }

    /**
     * Verify SIM - compares operator info
     */
    fun verifyCurrentSim(): SimVerificationResult {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val isBound = prefs.getBoolean(KEY_IS_BOUND, false)
        val savedOperator = prefs.getString(KEY_BOUND_OPERATOR, null)

        if (!isBound || savedOperator == null) {
            Log.d("SIMBinding", "Verification: Not bound")
            return SimVerificationResult.NotBound
        }

        if (!hasPhonePermission()) {
            return SimVerificationResult.PermissionDenied
        }

        val currentOperator = getSimOperatorName()
        Log.d("SIMBinding", "Verifying - Saved operator: $savedOperator, Current: $currentOperator")

        return if (currentOperator != null && currentOperator == savedOperator) {
            Log.d("SIMBinding", "✅ SIM Verified!")
            SimVerificationResult.Verified
        } else {
            Log.d("SIMBinding", "❌ SIM Mismatch")
            SimVerificationResult.Mismatch
        }
    }
    /**
     * Get saved operator name from binding
     */
    fun getSavedOperator(): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_BOUND_OPERATOR, null)
    }
    /**
     * Get binding info
     */
    fun getBindingInfo(): SimBindingInfo {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val simHash = prefs.getString(KEY_SIM_HASH, null)
        val msisdn = prefs.getString(KEY_MSISDN, null)
        val isBound = prefs.getBoolean(KEY_IS_BOUND, false)
        val timestamp = prefs.getLong(KEY_BOUND_TIMESTAMP, 0)

        return SimBindingInfo(
            isBound = isBound,
            simHash = simHash,
            msisdn = msisdn,
            boundTimestamp = timestamp
        )
    }

    /**
     * Clear SIM binding
     */
    fun clearBinding() {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        Log.d("SIMBinding", "SIM binding cleared")
    }

    /**
     * Log all SIM information to Logcat
     */
    fun logAllSimInfo() {
        Log.d("SIMBinding", "========== SIM INFORMATION ==========")

        if (!hasPhonePermission()) {
            Log.d("SIMBinding", "⚠️ PHONE PERMISSION NOT GRANTED")
            Log.d("SIMBinding", "Please grant READ_PHONE_STATE permission")
            Log.d("SIMBinding", "=====================================")
            return
        }

        try {
            // Basic SIM Info
            Log.d("SIMBinding", "SIM State: ${getSimStateString()}")
            Log.d("SIMBinding", "SIM Operator Name: ${getSimOperatorName() ?: "null"}")
            Log.d("SIMBinding", "SIM Operator Code: ${getSimOperatorCode() ?: "null"}")
            Log.d("SIMBinding", "SIM Country ISO: ${getSimCountryIso() ?: "null"}")
            Log.d("SIMBinding", "SIM Serial Number (ICCID): ${getSimSerialNumber() ?: "null"}")
            Log.d("SIMBinding", "SIM Subscriber ID (IMSI): ${getImsi() ?: "null"}")
            Log.d("SIMBinding", "Phone Number (MSISDN): ${getMsisdn() ?: "null"}")
            Log.d("SIMBinding", "Network Operator Name: ${getNetworkOperatorName() ?: "null"}")
            Log.d("SIMBinding", "Phone Type: ${getPhoneTypeString()}")
            Log.d("SIMBinding", "Network Type: ${getNetworkTypeString()}")
            Log.d("SIMBinding", "Data Activity: ${telephonyManager.dataActivity}")
            Log.d("SIMBinding", "Data State: ${telephonyManager.dataState}")

            // Dual SIM Info (Android 5.1+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                val subscriptionManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager
                if (ActivityCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
                    val subscriptions = subscriptionManager.activeSubscriptionInfoList
                    if (subscriptions != null && subscriptions.isNotEmpty()) {
                        Log.d("SIMBinding", "--- ACTIVE SUBSCRIPTIONS (${subscriptions.size}) ---")
                        for ((index, sub) in subscriptions.withIndex()) {
                            Log.d("SIMBinding", "SIM ${index + 1}:")
                            Log.d("SIMBinding", "  Carrier: ${sub.carrierName}")
                            Log.d("SIMBinding", "  Country: ${sub.countryIso}")
                            Log.d("SIMBinding", "  Display Name: ${sub.displayName}")
                            Log.d("SIMBinding", "  ICCID: ${sub.iccId}")
                        }
                    }
                }
            }

            // Generated SIM Hash
            val simHash = generateSimHash()
            Log.d("SIMBinding", "Generated SIM Hash: $simHash")

            // Saved binding info
            val bindingInfo = getBindingInfo()
            if (bindingInfo.isBound) {
                Log.d("SIMBinding", "--- SAVED BINDING ---")
                Log.d("SIMBinding", "Saved SIM Hash: ${bindingInfo.simHash}")
                Log.d("SIMBinding", "Saved Phone: ${bindingInfo.msisdn ?: "null"}")
                Log.d("SIMBinding", "Bound at: ${java.util.Date(bindingInfo.boundTimestamp)}")
            } else {
                Log.d("SIMBinding", "No SIM binding saved yet")
            }

        } catch (e: SecurityException) {
            Log.d("SIMBinding", "❌ Security Exception: ${e.message}")
        } catch (e: Exception) {
            Log.d("SIMBinding", "❌ Exception: ${e.message}")
            e.printStackTrace()
        }

        Log.d("SIMBinding", "=====================================")
    }

    private fun hashSHA256(input: String): String {
        return try {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            bytes.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            Log.e("SIMBinding", "Error generating hash: ${e.message}")
            ""
        }
    }

    // Result classes
    sealed class SimVerificationResult {
        object Verified : SimVerificationResult()
        object NotBound : SimVerificationResult()
        object Mismatch : SimVerificationResult()
        object PermissionDenied : SimVerificationResult()
    }

    data class SimBindingInfo(
        val isBound: Boolean,
        val simHash: String?,
        val msisdn: String?,
        val boundTimestamp: Long
    )
}