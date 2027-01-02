package com.hubmoney.app.core.security

enum class BiometricAvailability {
    AVAILABLE,
    NOT_ENROLLED,
    UNAVAILABLE
}

sealed interface BiometricAuthResult {
    data object Success : BiometricAuthResult
    data object Cancelled : BiometricAuthResult
    data class Error(val message: String) : BiometricAuthResult
}

/**
 * Coordinates auto-lock suppression when the host Activity temporarily stops
 * due to a biometric prompt or an external picker (e.g. FileKit file chooser).
 */
object BiometricLockGuard {
    var isPromptInProgress: Boolean = false
        internal set

    private var suppressNextStop: Boolean = false

    fun suppressNextRelock() {
        suppressNextStop = true
    }

    fun consumeSuppressOnStop(): Boolean {
        if (suppressNextStop) {
            suppressNextStop = false
            return true
        }
        return false
    }

    fun reset() {
        isPromptInProgress = false
        suppressNextStop = false
    }
}

const val DEFAULT_SUPPRESS_GRACE_MS: Long = 60_000L

fun shouldMarkPendingRelockOnStop(
    biometricEnabled: Boolean,
    isLoggedIn: Boolean,
    isUnlocked: Boolean,
    isPromptInProgress: Boolean,
    wasSuppressed: Boolean
): Boolean = biometricEnabled && isLoggedIn && isUnlocked && !isPromptInProgress && !wasSuppressed

fun shouldRelockAfterSuppressedStop(
    biometricEnabled: Boolean,
    isLoggedIn: Boolean,
    suppressedAtEpochMs: Long?,
    nowEpochMs: Long,
    maxGraceMs: Long = DEFAULT_SUPPRESS_GRACE_MS
): Boolean = biometricEnabled &&
    isLoggedIn &&
    suppressedAtEpochMs != null &&
    (nowEpochMs - suppressedAtEpochMs) > maxGraceMs

expect fun loadBiometricLockEnabled(): Boolean

expect fun saveBiometricLockEnabled(enabled: Boolean)

expect fun loadScreenProtectionEnabled(): Boolean

expect fun saveScreenProtectionEnabled(enabled: Boolean)

expect fun checkBiometricAvailability(): BiometricAvailability

expect fun authenticateWithBiometric(
    title: String,
    subtitle: String,
    onResult: (BiometricAuthResult) -> Unit
)
