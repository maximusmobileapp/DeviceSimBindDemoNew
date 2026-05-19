package com.example.devicesimbindingdemo

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.app.ActivityCompat
import java.security.MessageDigest

class SimBindingManager(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "SimBindingPrefs"
        private const val KEY_SIM_HASH = "sim_hash"
        private const val KEY_MSISDN = "msisdn"
        private const val KEY_IS_BOUND = "is_sim_bound"
        private const val KEY_BOUND_TIMESTAMP = "bound_timestamp"
        private const val KEY_BOUND_OPERATOR = "bound_operator"
        private const val TAG = "SIMBinding"
    }

    private val telephonyManager: TelephonyManager by lazy {
        context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    }

    fun hasPhonePermission(): Boolean {
        val hasPerm = ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        Log.d(TAG, "🔍 CHECKING PHONE PERMISSION")
        Log.d(TAG, "   Permission Granted: ${if (hasPerm) "✅ YES" else "❌ NO"}")
        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        return hasPerm
    }

    /**
     * Get list of all available SIM cards
     */
    fun getAvailableSims(): List<SimInfo> {
        Log.d(TAG, "")
        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        Log.d(TAG, "📱 CHECKING AVAILABLE SIM CARDS")
        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")

        val simList = mutableListOf<SimInfo>()

        if (!hasPhonePermission()) {
            Log.d(TAG, "❌ Cannot check SIMs: Permission not granted")
            return simList
        }

        try {
            // For Android 5.1+ (API 22+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                val subscriptionManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as SubscriptionManager

                if (ActivityCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
                    val subscriptions = subscriptionManager.activeSubscriptionInfoList

                    if (subscriptions != null && subscriptions.isNotEmpty()) {
                        Log.d(TAG, "✅ Found ${subscriptions.size} SIM card(s):")
                        Log.d(TAG, "")

                        for ((index, sub) in subscriptions.withIndex()) {
                            val simInfo = SimInfo(
                                id = sub.subscriptionId,
                                operatorName = sub.carrierName?.toString() ?: "Unknown",
                                phoneNumber = sub.number?.toString() ?: getMsisdn() ?: "Unknown",
                                isDefault = (index == 0),
                                iccId = sub.iccId
                            )
                            simList.add(simInfo)

                            Log.d(TAG, "   📱 SIM ${index + 1}:")
                            Log.d(TAG, "      ├── ID: ${simInfo.id}")
                            Log.d(TAG, "      ├── Operator: ${simInfo.operatorName}")
                            Log.d(TAG, "      ├── Number: ${simInfo.phoneNumber}")
                            Log.d(TAG, "      ├── Default: ${if (simInfo.isDefault) "✅ YES" else "❌ NO"}")
                            Log.d(TAG, "      └── ICCID: ${simInfo.iccId?.take(10)}...")
                            Log.d(TAG, "")
                        }
                    } else {
                        Log.d(TAG, "❌ No active SIM subscriptions found")
                    }
                }
            } else {
                // Fallback for older Android versions
                val operatorName = getSimOperatorName()
                if (!operatorName.isNullOrEmpty()) {
                    Log.d(TAG, "✅ Found 1 SIM card (fallback detection):")
                    Log.d(TAG, "   ├── Operator: $operatorName")
                    Log.d(TAG, "   └── Number: ${getMsisdn() ?: "Unknown"}")

                    simList.add(SimInfo(
                        id = 0,
                        operatorName = operatorName,
                        phoneNumber = getMsisdn() ?: "Unknown",
                        isDefault = true,
                        iccId = null
                    ))
                } else {
                    Log.d(TAG, "❌ No SIM card detected")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error getting SIM info: ${e.message}")
        }

        Log.d(TAG, "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━")
        return simList
    }

    fun getSimOperatorName(): String? {
        if (!hasPhonePermission()) return null
        return try {
            telephonyManager.simOperatorName
        } catch (e: SecurityException) {
            Log.e(TAG, "Error getting Operator Name: ${e.message}")
            null
        }
    }

    fun getSimOperatorCode(): String? {
        if (!hasPhonePermission()) return null
        return try {
            telephonyManager.simOperator
        } catch (e: SecurityException) {
            Log.e(TAG, "Error getting Operator Code: ${e.message}")
            null
        }
    }

    fun getSimCountryIso(): String? {
        if (!hasPhonePermission()) return null
        return try {
            telephonyManager.simCountryIso
        } catch (e: SecurityException) {
            Log.e(TAG, "Error getting Country ISO: ${e.message}")
            null
        }
    }

    fun getMsisdn(): String? {
        if (!hasPhonePermission()) return null
        return try {
            telephonyManager.line1Number
        } catch (e: SecurityException) {
            Log.e(TAG, "Error getting MSISDN: ${e.message}")
            null
        }
    }

    fun generateSimHash(): String {
        val operatorName = getSimOperatorName() ?: "unknown"
        val operatorCode = getSimOperatorCode() ?: "unknown"
        val countryIso = getSimCountryIso() ?: "unknown"
        val simData = "$operatorName|$operatorCode|$countryIso"
        Log.d(TAG, "🔐 Generating SIM Hash from: $simData")
        val hash = hashSHA256(simData)
        Log.d(TAG, "   SIM Hash: ${hash.take(32)}...")
        return hash
    }

    fun saveSimBinding(simHash: String, msisdn: String?) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString(KEY_SIM_HASH, simHash)
            putString(KEY_MSISDN, msisdn)
            putString(KEY_BOUND_OPERATOR, getSimOperatorName())
            putBoolean(KEY_IS_BOUND, true)
            putLong(KEY_BOUND_TIMESTAMP, System.currentTimeMillis())
            apply()
        }
        Log.d(TAG, "✅ SIM binding saved with operator: ${getSimOperatorName()}")
    }

    fun verifyCurrentSim(): SimVerificationResult {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val isBound = prefs.getBoolean(KEY_IS_BOUND, false)
        val savedOperator = prefs.getString(KEY_BOUND_OPERATOR, null)

        if (!isBound || savedOperator == null) {
            return SimVerificationResult.NotBound
        }

        if (!hasPhonePermission()) {
            return SimVerificationResult.PermissionDenied
        }

        val currentOperator = getSimOperatorName()
        return if (currentOperator != null && currentOperator == savedOperator) {
            SimVerificationResult.Verified
        } else {
            SimVerificationResult.Mismatch
        }
    }

    fun getSavedOperator(): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_BOUND_OPERATOR, null)
    }

    fun getBindingInfo(): SimBindingInfo {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return SimBindingInfo(
            isBound = prefs.getBoolean(KEY_IS_BOUND, false),
            simHash = prefs.getString(KEY_SIM_HASH, null),
            msisdn = prefs.getString(KEY_MSISDN, null),
            boundTimestamp = prefs.getLong(KEY_BOUND_TIMESTAMP, 0)
        )
    }

    fun clearBinding() {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        Log.d(TAG, "🗑️ SIM binding cleared")
    }

    fun getSimStateString(): String {
        return when (telephonyManager.simState) {
            TelephonyManager.SIM_STATE_ABSENT -> "ABSENT (No SIM Card)"
            TelephonyManager.SIM_STATE_READY -> "READY (SIM Card Present)"
            TelephonyManager.SIM_STATE_PIN_REQUIRED -> "PIN REQUIRED"
            TelephonyManager.SIM_STATE_PUK_REQUIRED -> "PUK REQUIRED"
            else -> "UNKNOWN"
        }
    }

    private fun hashSHA256(input: String): String {
        return try {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
            bytes.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            Log.e(TAG, "Error generating hash: ${e.message}")
            ""
        }
    }

    data class SimInfo(
        val id: Int,
        val operatorName: String,
        val phoneNumber: String,
        val isDefault: Boolean,
        val iccId: String?
    )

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