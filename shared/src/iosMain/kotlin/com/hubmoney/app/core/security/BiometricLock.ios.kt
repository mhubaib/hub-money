package com.hubmoney.app.core.security

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSUserDefaults
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAErrorBiometryNotEnrolled
import platform.LocalAuthentication.LAErrorPasscodeNotSet
import platform.LocalAuthentication.LAErrorSystemCancel
import platform.LocalAuthentication.LAErrorUserCancel
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

private const val KEY_BIOMETRIC_LOCK_ENABLED = "hub_money_biometric_lock_enabled"
private const val KEY_SCREEN_PROTECTION_ENABLED = "hub_money_screen_protection_enabled"

actual fun loadBiometricLockEnabled(): Boolean =
    NSUserDefaults.standardUserDefaults.boolForKey(KEY_BIOMETRIC_LOCK_ENABLED)

actual fun saveBiometricLockEnabled(enabled: Boolean) {
    NSUserDefaults.standardUserDefaults.setBool(enabled, forKey = KEY_BIOMETRIC_LOCK_ENABLED)
}

actual fun loadScreenProtectionEnabled(): Boolean {
    val defaults = NSUserDefaults.standardUserDefaults
    return if (defaults.objectForKey(KEY_SCREEN_PROTECTION_ENABLED) != null) {
        defaults.boolForKey(KEY_SCREEN_PROTECTION_ENABLED)
    } else {
        defaults.boolForKey(KEY_BIOMETRIC_LOCK_ENABLED)
    }
}

actual fun saveScreenProtectionEnabled(enabled: Boolean) {
    NSUserDefaults.standardUserDefaults.setBool(enabled, forKey = KEY_SCREEN_PROTECTION_ENABLED)
}

@OptIn(ExperimentalForeignApi::class)
actual fun checkBiometricAvailability(): BiometricAvailability {
    val context = LAContext()
    val canEvaluate = context.canEvaluatePolicy(LAPolicyDeviceOwnerAuthentication, error = null)
    return if (canEvaluate) {
        BiometricAvailability.AVAILABLE
    } else {
        BiometricAvailability.UNAVAILABLE
    }
}

@OptIn(ExperimentalForeignApi::class)
actual fun authenticateWithBiometric(
    title: String,
    subtitle: String,
    onResult: (BiometricAuthResult) -> Unit
) {
    if (BiometricLockGuard.isPromptInProgress) return
    val context = LAContext()
    if (!context.canEvaluatePolicy(LAPolicyDeviceOwnerAuthentication, error = null)) {
        onResult(BiometricAuthResult.Error("Perangkat tidak mendukung autentikasi biometrik atau kode sandi."))
        return
    }

    BiometricLockGuard.isPromptInProgress = true
    context.evaluatePolicy(
        policy = LAPolicyDeviceOwnerAuthentication,
        localizedReason = subtitle
    ) { success, error ->
        dispatch_async(dispatch_get_main_queue()) {
            BiometricLockGuard.isPromptInProgress = false
            when {
                success -> onResult(BiometricAuthResult.Success)
                error != null && (
                    error.code == LAErrorUserCancel ||
                        error.code == LAErrorSystemCancel
                    ) -> onResult(BiometricAuthResult.Cancelled)
                error != null && (
                    error.code == LAErrorBiometryNotEnrolled ||
                        error.code == LAErrorPasscodeNotSet
                    ) -> onResult(
                    BiometricAuthResult.Error("Daftarkan Face ID / Touch ID atau kode sandi perangkat terlebih dahulu.")
                )
                else -> onResult(
                    BiometricAuthResult.Error(error?.localizedDescription ?: "Verifikasi gagal.")
                )
            }
        }
    }
}
