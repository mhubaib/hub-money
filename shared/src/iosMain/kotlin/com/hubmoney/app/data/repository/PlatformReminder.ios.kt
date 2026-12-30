package com.hubmoney.app.data.repository

import platform.Foundation.NSDateComponents
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNUserNotificationCenter

private const val IOS_REMINDER_IDENTIFIER = "hub_money_daily_reminder"

actual fun schedulePlatformDailyReminder(hour: Int, minute: Int) {
    val center = UNUserNotificationCenter.currentNotificationCenter()
    center.removePendingNotificationRequestsWithIdentifiers(listOf(IOS_REMINDER_IDENTIFIER))

    val content = UNMutableNotificationContent().apply {
        setTitle("Jangan lupa catat keuangan hari ini")
        setBody("Luangkan 1 menit untuk mencatat pemasukan & pengeluaran di Hub Money.")
    }
    val dateComponents = NSDateComponents().apply {
        this.hour = hour.toLong()
        this.minute = minute.toLong()
    }
    val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(
        dateComponents = dateComponents,
        repeats = true
    )
    val request = UNNotificationRequest.requestWithIdentifier(
        identifier = IOS_REMINDER_IDENTIFIER,
        content = content,
        trigger = trigger
    )
    center.addNotificationRequest(request, withCompletionHandler = null)
}

actual fun cancelPlatformDailyReminder() {
    UNUserNotificationCenter.currentNotificationCenter()
        .removePendingNotificationRequestsWithIdentifiers(listOf(IOS_REMINDER_IDENTIFIER))
}
