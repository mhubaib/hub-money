package com.hubmoney.app.core.notifications

import android.content.Context
import com.hubmoney.app.data.repository.AndroidReminderHelper

private const val BUDGET_ALERT_PREFS_NAME = "hub_money_budget_alert_prefs"
private const val KEY_BUDGET_ALERTS_ENABLED = "budget_alerts_enabled"
private const val KEY_SENT_ALERT_KEYS = "sent_budget_alert_keys"

actual fun loadBudgetAlertsEnabled(): Boolean {
    val context = AndroidReminderHelper.appContext ?: return true
    return context
        .getSharedPreferences(BUDGET_ALERT_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_BUDGET_ALERTS_ENABLED, true)
}

actual fun saveBudgetAlertsEnabled(enabled: Boolean) {
    val context = AndroidReminderHelper.appContext ?: return
    context
        .getSharedPreferences(BUDGET_ALERT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_BUDGET_ALERTS_ENABLED, enabled)
        .apply()
}

actual fun loadSentBudgetAlertKeys(): Set<String> {
    val context = AndroidReminderHelper.appContext ?: return emptySet()
    val stored = context
        .getSharedPreferences(BUDGET_ALERT_PREFS_NAME, Context.MODE_PRIVATE)
        .getStringSet(KEY_SENT_ALERT_KEYS, emptySet())
    return stored?.toSet().orEmpty()
}

actual fun markBudgetAlertSent(key: String) {
    val context = AndroidReminderHelper.appContext ?: return
    val prefs = context.getSharedPreferences(BUDGET_ALERT_PREFS_NAME, Context.MODE_PRIVATE)
    val updated = prefs.getStringSet(KEY_SENT_ALERT_KEYS, emptySet())?.toMutableSet() ?: mutableSetOf()
    updated.add(key)
    prefs.edit().putStringSet(KEY_SENT_ALERT_KEYS, updated).apply()
}

actual fun clearSentBudgetAlertKeys() {
    val context = AndroidReminderHelper.appContext ?: return
    context
        .getSharedPreferences(BUDGET_ALERT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .remove(KEY_SENT_ALERT_KEYS)
        .apply()
}
