package com.junkfood.seal.util

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.R
import com.tencent.mmkv.MMKV
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "AuthenticationManager"
private const val KEYSTORE_ALIAS = "SealPlusAuthKey"
private const val TRANSFORMATION = "AES/GCM/NoPadding"

// PBKDF2 parameters
private const val PBKDF2_ITERATIONS = 200_000
private const val PBKDF2_KEY_LENGTH = 256
private const val PBKDF2_SALT_BYTES = 16

// Hash prefix -> algorithm. PBKDF2WithHmacSHA256 only exists on Android 8.0 and newer. A PIN set on
// an older version keeps its own prefix, so it still works after a system update.
private const val HASH_PREFIX_PBKDF2 = "pbkdf2"
private const val HASH_PREFIX_PBKDF2_SHA1 = "pbkdf2sha1"
private val PBKDF2_ALGORITHMS =
    mapOf(
        HASH_PREFIX_PBKDF2 to "PBKDF2WithHmacSHA256",
        HASH_PREFIX_PBKDF2_SHA1 to "PBKDF2WithHmacSHA1",
    )

private const val MAX_PIN_ATTEMPTS = 5
private const val LOCKOUT_MILLIS = 30_000L

/**
 * Milliseconds left of a lockout. Within one boot only the time since boot counts, because the
 * user cannot change it. After a restart ([nowElapsed] is smaller than [startElapsed]) the wall
 * clock decides, and moving that back never makes the wait longer than [LOCKOUT_MILLIS].
 */
internal fun lockoutMillisLeft(
    startElapsed: Long,
    endWall: Long,
    nowElapsed: Long,
    nowWall: Long,
): Long {
    val left =
        if (nowElapsed >= startElapsed) startElapsed + LOCKOUT_MILLIS - nowElapsed
        else endWall - nowWall
    return left.coerceIn(0L, LOCKOUT_MILLIS)
}

/**
 * True when the last unlock is too old. Both clocks must agree that it is recent, so moving the
 * wall clock back does not keep the app unlocked.
 */
internal fun isAuthExpired(sinceAuthWall: Long, sinceAuthElapsed: Long, timeoutMillis: Long) =
    sinceAuthWall !in 0..timeoutMillis || sinceAuthElapsed !in 0..timeoutMillis

object AuthenticationManager {
    
    private const val PREF_SECURITY_ENABLED = "security_enabled"
    private const val PREF_PIN_HASH = "pin_hash"
    private const val PREF_USE_BIOMETRIC = "use_biometric"
    private const val PREF_REQUIRE_AUTH_ON_LAUNCH = "require_auth_on_launch"
    private const val PREF_AUTH_TIMEOUT = "auth_timeout"
    private const val PREF_LAST_AUTH_TIME = "last_auth_time"
    private const val PREF_LAST_AUTH_ELAPSED = "last_auth_elapsed"
    private const val PREF_FAILED_ATTEMPTS = "failed_pin_attempts"
    private const val PREF_LOCKOUT_END_TIME = "lockout_end_time"
    private const val PREF_LOCKOUT_START_ELAPSED = "lockout_start_elapsed"
    
    private val prefs = MMKV.defaultMMKV()

    /** True after an unlock or a check that needed none, until the app is paused. */
    @Volatile private var isUnlocked = false
    
    /**
     * Check if security is enabled
     */
    fun isSecurityEnabled(): Boolean {
        return prefs?.decodeBool(PREF_SECURITY_ENABLED, false) ?: false
    }
    
    /**
     * Enable or disable security
     */
    fun setSecurityEnabled(enabled: Boolean) {
        if (enabled && !isSecurityEnabled()) {
            // The app locks the next time it is left, so the user sees that App Lock works.
            isUnlocked = false
            // Biometric unlock is opt-in.
            if (prefs?.containsKey(PREF_USE_BIOMETRIC) != true) setUseBiometric(false)
        }
        prefs?.encode(PREF_SECURITY_ENABLED, enabled)
    }
    
    /**
     * Check if biometric authentication should be used.
     *
     * No stored value while App Lock is on means that it was enabled before biometric unlock became
     * opt-in. It was on by default then, so it stays on for those users.
     */
    fun useBiometric(): Boolean {
        return prefs?.decodeBool(PREF_USE_BIOMETRIC, isSecurityEnabled()) ?: false
    }
    
    /**
     * Set whether to use biometric authentication
     */
    fun setUseBiometric(use: Boolean) {
        prefs?.encode(PREF_USE_BIOMETRIC, use)
    }
    
    /**
     * Check if authentication is required on app launch
     */
    fun requireAuthOnLaunch(): Boolean {
        return prefs?.decodeBool(PREF_REQUIRE_AUTH_ON_LAUNCH, true) ?: true
    }
    
    /**
     * Set whether authentication is required on app launch
     */
    fun setRequireAuthOnLaunch(require: Boolean) {
        prefs?.encode(PREF_REQUIRE_AUTH_ON_LAUNCH, require)
    }
    
    /**
     * Get authentication timeout in minutes
     */
    fun getAuthTimeout(): Int {
        return prefs?.decodeInt(PREF_AUTH_TIMEOUT, 5) ?: 5
    }
    
    /**
     * Set authentication timeout in minutes
     */
    fun setAuthTimeout(minutes: Int) {
        prefs?.encode(PREF_AUTH_TIMEOUT, minutes)
    }
    
    /**
     * Check if a PIN is set
     */
    fun isPinSet(): Boolean {
        return prefs?.decodeString(PREF_PIN_HASH, null) != null
    }
    
    /**
     * Set a new PIN
     */
    suspend fun setPin(pin: String): Boolean = withContext(Dispatchers.Default) {
        try {
            val hash = hashPin(pin)
            prefs?.encode(PREF_PIN_HASH, hash)
            clearFailedAttempts()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error setting PIN", e)
            false
        }
    }
    
    /**
     * Verify a PIN. Always false during a lockout. The [MAX_PIN_ATTEMPTS]th wrong PIN in a row
     * starts one. Attempts and lockout are stored, so restarting the app does not reset them.
     */
    suspend fun verifyPin(pin: String): Boolean = withContext(Dispatchers.Default) {
        if (getLockoutSecondsLeft() > 0) return@withContext false
        // Counted before the slow check, so closing the app during the check is no free attempt.
        registerAttempt()
        matchesStoredPin(pin).also { if (it) clearFailedAttempts() }
    }

    /** Wrong PINs that are still allowed before the next lockout. */
    fun getRemainingAttempts(): Int =
        (MAX_PIN_ATTEMPTS - (prefs?.decodeInt(PREF_FAILED_ATTEMPTS, 0) ?: 0)).coerceAtLeast(0)

    /** Seconds until a PIN can be entered again, 0 when there is no lockout. */
    fun getLockoutSecondsLeft(): Int {
        val kv = prefs ?: return 0
        if (!kv.containsKey(PREF_LOCKOUT_END_TIME)) return 0
        val startElapsed = kv.decodeLong(PREF_LOCKOUT_START_ELAPSED, 0L)
        val nowElapsed = SystemClock.elapsedRealtime()
        val left =
            lockoutMillisLeft(
                startElapsed = startElapsed,
                endWall = kv.decodeLong(PREF_LOCKOUT_END_TIME, 0L),
                nowElapsed = nowElapsed,
                nowWall = System.currentTimeMillis(),
            )
        if (left == 0L) {
            clearFailedAttempts()
        } else if (nowElapsed < startElapsed) {
            // The device was restarted: continue on the clock of this boot.
            kv.encode(PREF_LOCKOUT_START_ELAPSED, nowElapsed + left - LOCKOUT_MILLIS)
        }
        return ((left + 999) / 1000).toInt()
    }

    private fun registerAttempt() {
        val attempts = (prefs?.decodeInt(PREF_FAILED_ATTEMPTS, 0) ?: 0) + 1
        prefs?.encode(PREF_FAILED_ATTEMPTS, attempts)
        if (attempts >= MAX_PIN_ATTEMPTS) {
            prefs?.encode(PREF_LOCKOUT_START_ELAPSED, SystemClock.elapsedRealtime())
            prefs?.encode(PREF_LOCKOUT_END_TIME, System.currentTimeMillis() + LOCKOUT_MILLIS)
        }
    }

    private fun clearFailedAttempts() {
        prefs?.removeValueForKey(PREF_FAILED_ATTEMPTS)
        prefs?.removeValueForKey(PREF_LOCKOUT_END_TIME)
        prefs?.removeValueForKey(PREF_LOCKOUT_START_ELAPSED)
    }

    /**
     * Compare a PIN with the stored one.
     *
     * Handles two stored formats:
     *  - Legacy: plain Base64 SHA-256 (no prefix) — verified and then migrated to PBKDF2 on success.
     *  - Current: "<prefix>:<salt_b64>:<hash_b64>" — the prefix names the algorithm, see
     *    [PBKDF2_ALGORITHMS]. Verified with constant-time comparison.
     */
    private fun matchesStoredPin(pin: String): Boolean {
        val stored = prefs?.decodeString(PREF_PIN_HASH, null) ?: return false
        return try {
            val parts = stored.split(":")
            val algorithm = PBKDF2_ALGORITHMS[parts[0]]
            if (algorithm != null) {
                // Current PBKDF2 format
                if (parts.size != 3) return false
                val salt = Base64.decode(parts[1], Base64.NO_WRAP)
                val expectedHash = Base64.decode(parts[2], Base64.NO_WRAP)
                val inputHash = pbkdf2(pin, salt, algorithm)
                MessageDigest.isEqual(inputHash, expectedHash)
            } else {
                // Legacy unsalted SHA-256 — verify and silently migrate to PBKDF2
                val digest = MessageDigest.getInstance("SHA-256")
                val inputHash = digest.digest(pin.toByteArray(StandardCharsets.UTF_8))
                val inputHashB64 = Base64.encodeToString(inputHash, Base64.NO_WRAP)
                val matches = stored == inputHashB64
                if (matches) {
                    // Upgrade stored hash to PBKDF2 now that we know the plaintext PIN
                    prefs?.encode(PREF_PIN_HASH, hashPin(pin))
                    Log.d(TAG, "PIN hash migrated from SHA-256 to PBKDF2")
                }
                matches
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error verifying PIN", e)
            false
        }
    }
    
    /**
     * Clear the stored PIN
     */
    fun clearPin() {
        prefs?.removeValueForKey(PREF_PIN_HASH)
    }
    
    /**
     * Reset all AppLock settings
     * Clears PIN, disables security, and resets all preferences
     */
    fun resetAppLock() {
        prefs?.removeValueForKey(PREF_PIN_HASH)
        prefs?.removeValueForKey(PREF_SECURITY_ENABLED)
        prefs?.removeValueForKey(PREF_USE_BIOMETRIC)
        prefs?.removeValueForKey(PREF_REQUIRE_AUTH_ON_LAUNCH)
        prefs?.removeValueForKey(PREF_AUTH_TIMEOUT)
        prefs?.removeValueForKey(PREF_LAST_AUTH_TIME)
        prefs?.removeValueForKey(PREF_LAST_AUTH_ELAPSED)
        clearFailedAttempts()
    }
    
    /**
     * Hash a PIN using PBKDF2 with a freshly generated random salt.
     * Returns a string in the format "<prefix>:<salt_b64>:<hash_b64>".
     */
    private fun hashPin(pin: String): String {
        val prefix =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) HASH_PREFIX_PBKDF2
            else HASH_PREFIX_PBKDF2_SHA1
        val salt = ByteArray(PBKDF2_SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(pin, salt, PBKDF2_ALGORITHMS.getValue(prefix))
        return "$prefix:${Base64.encodeToString(salt, Base64.NO_WRAP)}:${Base64.encodeToString(hash, Base64.NO_WRAP)}"
    }

    /**
     * Derive a key from [pin] and [salt] using the PBKDF2 variant [algorithm].
     */
    private fun pbkdf2(pin: String, salt: ByteArray, algorithm: String): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_LENGTH)
        return SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded
    }
    
    private fun canAuthenticateBiometrics(biometricManager: BiometricManager): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            biometricManager.canAuthenticate(BIOMETRIC_STRONG or BIOMETRIC_WEAK)
        } else {
            @Suppress("DEPRECATION")
            biometricManager.canAuthenticate()
        }
    }

    /**
     * Check if biometric authentication is available
     */
    fun isBiometricAvailable(context: Context): Boolean {
        val biometricManager = BiometricManager.from(context)
        return canAuthenticateBiometrics(biometricManager) == BiometricManager.BIOMETRIC_SUCCESS
    }
    
    /**
     * Check if device credentials (PIN/Pattern/Password) are available
     */
    fun isDeviceCredentialAvailable(context: Context): Boolean {
        val biometricManager = BiometricManager.from(context)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            biometricManager.canAuthenticate(DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS
        } else {
            true
        }
    }
    
    /**
     * Get biometric authentication status message
     */
    fun getBiometricStatusMessage(context: Context): String {
        val biometricManager = BiometricManager.from(context)
        return when (canAuthenticateBiometrics(biometricManager)) {
            BiometricManager.BIOMETRIC_SUCCESS -> 
                context.getString(R.string.biometric_available)
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> 
                context.getString(R.string.biometric_no_hardware)
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> 
                context.getString(R.string.biometric_hw_unavailable)
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> 
                context.getString(R.string.biometric_none_enrolled)
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
                context.getString(R.string.biometric_security_update_required)
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED ->
                context.getString(R.string.biometric_unsupported)
            BiometricManager.BIOMETRIC_STATUS_UNKNOWN ->
                context.getString(R.string.biometric_status_unknown)
            else -> context.getString(R.string.biometric_unavailable)
        }
    }
    
    /**
     * Show biometric authentication prompt
     */
    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String? = null,
        description: String? = null,
        allowDeviceCredential: Boolean = false,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onFailed: () -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .apply {
                subtitle?.let { setSubtitle(it) }
                description?.let { setDescription(it) }
            }
            .apply {
                if (allowDeviceCredential) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
                    } else {
                        @Suppress("DEPRECATION")
                        setDeviceCredentialAllowed(true)
                    }
                } else {
                    setNegativeButtonText(activity.getString(android.R.string.cancel))
                }
            }
            .build()
        
        val biometricPrompt = BiometricPrompt(activity, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    when (errorCode) {
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_CANCELED -> {
                            // User cancelled, don't show error
                        }
                        else -> onError(errString.toString())
                    }
                }
                
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }
                
                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onFailed()
                }
            })
        
        biometricPrompt.authenticate(promptInfo)
    }
    
    /**
     * Validate PIN format (4 digits only)
     */
    fun isValidPinFormat(pin: String): Boolean {
        return pin.length == 4 && pin.all { it.isDigit() }
    }
    
    /**
     * Update last authentication time. Call this only after the user has just authenticated.
     */
    fun updateLastAuthTime() {
        isUnlocked = true
        clearFailedAttempts()
        storeAuthTime()
    }

    /**
     * Call this when the app is paused. While the app is unlocked, the timeout starts now, so it
     * counts from the last use and not from the last unlock.
     *
     * A pause ends the unlocked state until [isAuthenticationNeeded] or an unlock confirms it
     * again, so a locked app can never extend its own time.
     */
    fun onAppPaused() {
        if (isUnlocked && isSecurityEnabled()) storeAuthTime()
        isUnlocked = false
    }

    private fun storeAuthTime() {
        prefs?.encode(PREF_LAST_AUTH_TIME, System.currentTimeMillis())
        prefs?.encode(PREF_LAST_AUTH_ELAPSED, SystemClock.elapsedRealtime())
    }
    
    /**
     * Get last authentication time
     */
    fun getLastAuthTime(): Long {
        return prefs?.decodeLong(PREF_LAST_AUTH_TIME, 0L) ?: 0L
    }
    
    /**
     * Check if authentication is needed based on timeout. The result also decides whether the next
     * [onAppPaused] may restart the timeout.
     */
    fun isAuthenticationNeeded(): Boolean = checkAuthenticationNeeded().also { isUnlocked = !it }

    private fun checkAuthenticationNeeded(): Boolean {
        if (!isSecurityEnabled()) return false
        if (!requireAuthOnLaunch()) return false
        
        val lastAuthTime = getLastAuthTime()
        if (lastAuthTime == 0L) return true // First time or after reset
        
        val timeout = getAuthTimeout()
        if (timeout == 0) return true // Immediately option - always require auth
        
        return isAuthExpired(
            sinceAuthWall = System.currentTimeMillis() - lastAuthTime,
            sinceAuthElapsed =
                SystemClock.elapsedRealtime() - (prefs?.decodeLong(PREF_LAST_AUTH_ELAPSED, 0L) ?: 0L),
            timeoutMillis = timeout * 60 * 1000L, // Convert to milliseconds
        )
    }
    
    /**
     * Reset authentication time
     */
    fun resetAuthTime() {
        prefs?.encode(PREF_LAST_AUTH_TIME, 0L)
    }
}
