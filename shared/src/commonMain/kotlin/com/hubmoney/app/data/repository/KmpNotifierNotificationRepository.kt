package com.hubmoney.app.data.repository

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.core.util.platformName
import com.hubmoney.app.core.util.runAppCatching
import com.hubmoney.app.data.dto.DeviceTokenDto
import com.hubmoney.app.domain.model.NotificationPreferences
import com.hubmoney.app.domain.repository.NotificationRepository
import com.mmk.kmpnotifier.KMPNotifier
import com.mmk.kmpnotifier.local.localNotifier
import com.mmk.kmpnotifier.push.firebase.firebasePushNotifier
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.firestore

class KmpNotifierNotificationRepository : NotificationRepository {
    private val firestore by lazy { Firebase.firestore }
    private val deviceId: String = "device_${platformName()}"

    private fun deviceDoc(uid: String) =
        firestore.collection("users").document(uid).collection("devices").document(deviceId)

    override suspend fun syncFcmToken(uid: String): AppResult<String?> =
        runAppCatching("Gagal menyinkronkan token notifikasi.") {
            val token: String? = runCatching { KMPNotifier.firebasePushNotifier.getToken() }.getOrNull()
            if (!token.isNullOrBlank()) {
                val existing = getDailyReminderPreferences(uid)
                val dto = DeviceTokenDto(
                    fcmToken = token,
                    platform = platformName(),
                    dailyReminderEnabled = existing.dailyReminderEnabled,
                    reminderHour = existing.reminderHour,
                    reminderMinute = existing.reminderMinute,
                    updatedAtEpochMs = currentEpochMs()
                )
                deviceDoc(uid).set(dto, encodeDefaults = true)
            }
            token
        }

    override suspend fun clearFcmToken(uid: String): AppResult<Unit> =
        runAppCatching("Gagal membersihkan token perangkat.") {
            runCatching { deviceDoc(uid).delete() }
            cancelLocalReminder()
        }

    override suspend fun setDailyReminder(
        uid: String,
        preferences: NotificationPreferences
    ): AppResult<Unit> = runAppCatching("Gagal menyimpan pengaturan pengingat.") {
        val currentToken = runCatching { KMPNotifier.firebasePushNotifier.getToken() }.getOrNull().orEmpty()
        val dto = DeviceTokenDto(
            fcmToken = currentToken,
            platform = platformName(),
            dailyReminderEnabled = preferences.dailyReminderEnabled,
            reminderHour = preferences.reminderHour,
            reminderMinute = preferences.reminderMinute,
            updatedAtEpochMs = currentEpochMs()
        )
        deviceDoc(uid).set(dto, encodeDefaults = true)

        if (preferences.dailyReminderEnabled) {
            runCatching {
                KMPNotifier.localNotifier.notify(
                    id = DAILY_REMINDER_ID,
                    title = "Pengingat Hub Money Aktif",
                    body = "Kami akan mengingatkan Anda mencatat transaksi setiap pukul " +
                        "${preferences.reminderHour.toString().padStart(2, '0')}:" +
                        "${preferences.reminderMinute.toString().padStart(2, '0')}."
                )
            }
            schedulePlatformDailyReminder(preferences.reminderHour, preferences.reminderMinute)
        } else {
            cancelLocalReminder()
        }
    }

    override suspend fun getDailyReminderPreferences(uid: String): NotificationPreferences {
        return try {
            val snap = deviceDoc(uid).get()
            if (!snap.exists) return NotificationPreferences()
            val dto = snap.data<DeviceTokenDto>()
            NotificationPreferences(
                dailyReminderEnabled = dto.dailyReminderEnabled,
                reminderHour = dto.reminderHour,
                reminderMinute = dto.reminderMinute
            )
        } catch (_: Exception) {
            NotificationPreferences()
        }
    }

    override fun cancelLocalReminder() {
        runCatching { KMPNotifier.localNotifier.remove(DAILY_REMINDER_ID) }
        cancelPlatformDailyReminder()
    }

    companion object {
        const val DAILY_REMINDER_ID = 7001
    }
}

expect fun schedulePlatformDailyReminder(hour: Int, minute: Int)
expect fun cancelPlatformDailyReminder()
