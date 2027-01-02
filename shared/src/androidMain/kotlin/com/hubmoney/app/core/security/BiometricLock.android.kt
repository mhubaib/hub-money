package com.hubmoney.app.core.security

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.hubmoney.app.data.repository.AndroidReminderHelper
import java.lang.ref.WeakReference

private const val SECURITY_PREFS_NAME = "hub_money_security_prefs"
private const val KEY_BIOMETRIC_LOCK_ENABLED = "biometric_lock_enabled"
private const val KEY_SCREEN_PROTECTION_ENABLED = "screen_protection_enabled"

object AndroidBiometricHost {
    private var activityRef: WeakReference<FragmentActivity>? = null

    fun setActivity(activity: FragmentActivity) {
        activityRef = WeakReference(activity)
    }

    fun clearActivity(activity: FragmentActivity) {
        if (activityRef?.get() === activity) {
            activityRef = null
        }
    }

    internal fun currentActivity(): FragmentActivity? =
        activityRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }
}

private fun allowedAuthenticators(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
    } else {
        // Android 10 (API 29) and lower do not support BIOMETRIC_STRONG | DEVICE_CREDENTIAL.
        BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
    }

actual fun loadBiometricLockEnabled(): Boolean {
    val context = AndroidReminderHelper.appContext ?: return false
    return context
        .getSharedPreferences(SECURITY_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_BIOMETRIC_LOCK_ENABLED, false)
}

actual fun saveBiometricLockEnabled(enabled: Boolean) {
    val context = AndroidReminderHelper.appContext ?: return
    context
        .getSharedPreferences(SECURITY_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_BIOMETRIC_LOCK_ENABLED, enabled)
        .apply()
}

actual fun loadScreenProtectionEnabled(): Boolean {
    val context = AndroidReminderHelper.appContext ?: return false
    val prefs = context.getSharedPreferences(SECURITY_PREFS_NAME, Context.MODE_PRIVATE)
    return if (prefs.contains(KEY_SCREEN_PROTECTION_ENABLED)) {
        prefs.getBoolean(KEY_SCREEN_PROTECTION_ENABLED, false)
    } else {
        prefs.getBoolean(KEY_BIOMETRIC_LOCK_ENABLED, false)
    }
}

actual fun saveScreenProtectionEnabled(enabled: Boolean) {
    val context = AndroidReminderHelper.appContext ?: return
    context
        .getSharedPreferences(SECURITY_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_SCREEN_PROTECTION_ENABLED, enabled)
        .apply()
}

actual fun checkBiometricAvailability(): BiometricAvailability {
    val context = AndroidReminderHelper.appContext ?: return BiometricAvailability.UNAVAILABLE
    val manager = BiometricManager.from(context)
    return when (manager.canAuthenticate(allowedAuthenticators())) {
        BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NOT_ENROLLED
        else -> BiometricAvailability.UNAVAILABLE
    }
}

actual fun authenticateWithBiometric(
    title: String,
    subtitle: String,
    onResult: (BiometricAuthResult) -> Unit
) {
    val activity = AndroidBiometricHost.currentActivity()
    if (activity == null) {
        onResult(BiometricAuthResult.Error("Aktivitas perangkat belum siap."))
        return
    }
    if (BiometricLockGuard.isPromptInProgress) {
        return
    }

    val availability = checkBiometricAvailability()
    if (availability != BiometricAvailability.AVAILABLE) {
        val message = when (availability) {
            BiometricAvailability.NOT_ENROLLED ->
                "Daftarkan sidik jari atau kunci layar perangkat terlebih dahulu."
            else ->
                "Perangkat tidak mendukung autentikasi biometrik atau kunci layar."
        }
        onResult(BiometricAuthResult.Error(message))
        return
    }

    val executor = ContextCompat.getMainExecutor(activity)
    BiometricLockGuard.isPromptInProgress = true

    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            BiometricLockGuard.isPromptInProgress = false
            onResult(BiometricAuthResult.Success)
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            BiometricLockGuard.isPromptInProgress = false
            val isCancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                errorCode == BiometricPrompt.ERROR_CANCELED
            if (isCancelled) {
                onResult(BiometricAuthResult.Cancelled)
            } else {
                onResult(BiometricAuthResult.Error(errString.toString()))
            }
        }
    }

    val prompt = BiometricPrompt(activity, executor, callback)
    // Do not call setNegativeButtonText when DEVICE_CREDENTIAL is included.
    val promptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setAllowedAuthenticators(allowedAuthenticators())
        .build()

    runCatching {
        prompt.authenticate(promptInfo)
    }.onFailure { err ->
        BiometricLockGuard.isPromptInProgress = false
        onResult(BiometricAuthResult.Error(err.message ?: "Gagal membuka verifikasi biometrik."))
    }
}
