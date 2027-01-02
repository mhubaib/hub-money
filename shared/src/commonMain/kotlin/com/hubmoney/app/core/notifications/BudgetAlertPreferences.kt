package com.hubmoney.app.core.notifications

expect fun loadBudgetAlertsEnabled(): Boolean

expect fun saveBudgetAlertsEnabled(enabled: Boolean)

expect fun loadSentBudgetAlertKeys(): Set<String>

expect fun markBudgetAlertSent(key: String)

expect fun clearSentBudgetAlertKeys()
