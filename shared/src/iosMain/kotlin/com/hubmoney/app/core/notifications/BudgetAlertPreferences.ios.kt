package com.hubmoney.app.core.notifications

import platform.Foundation.NSUserDefaults

private const val KEY_BUDGET_ALERTS_ENABLED = "hub_money_budget_alerts_enabled"
private const val KEY_BUDGET_ALERTS_CONFIGURED = "hub_money_budget_alerts_configured"
private const val KEY_SENT_ALERT_KEYS = "hub_money_sent_budget_alert_keys"

actual fun loadBudgetAlertsEnabled(): Boolean {
    val defaults = NSUserDefaults.standardUserDefaults
    if (!defaults.boolForKey(KEY_BUDGET_ALERTS_CONFIGURED)) return true
    return defaults.boolForKey(KEY_BUDGET_ALERTS_ENABLED)
}

actual fun saveBudgetAlertsEnabled(enabled: Boolean) {
    val defaults = NSUserDefaults.standardUserDefaults
    defaults.setBool(true, forKey = KEY_BUDGET_ALERTS_CONFIGURED)
    defaults.setBool(enabled, forKey = KEY_BUDGET_ALERTS_ENABLED)
}

actual fun loadSentBudgetAlertKeys(): Set<String> {
    val raw = NSUserDefaults.standardUserDefaults.stringForKey(KEY_SENT_ALERT_KEYS).orEmpty()
    if (raw.isBlank()) return emptySet()
    return raw.split("|").filter { it.isNotBlank() }.toSet()
}

actual fun markBudgetAlertSent(key: String) {
    val updated = loadSentBudgetAlertKeys().toMutableSet().apply { add(key) }
    NSUserDefaults.standardUserDefaults.setObject(updated.joinToString("|"), forKey = KEY_SENT_ALERT_KEYS)
}

actual fun clearSentBudgetAlertKeys() {
    NSUserDefaults.standardUserDefaults.removeObjectForKey(KEY_SENT_ALERT_KEYS)
}
