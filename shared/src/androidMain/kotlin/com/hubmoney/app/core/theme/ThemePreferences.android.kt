package com.hubmoney.app.core.theme

import android.content.Context
import com.hubmoney.app.data.repository.AndroidReminderHelper

private const val THEME_PREFS_NAME = "hub_money_theme_prefs"
private const val KEY_THEME_MODE = "theme_mode"

actual fun loadSavedThemeMode(): ThemeMode {
    val context = AndroidReminderHelper.appContext ?: return ThemeMode.SYSTEM
    val saved = context
        .getSharedPreferences(THEME_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
    return ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.SYSTEM
}

actual fun saveThemeMode(mode: ThemeMode) {
    val context = AndroidReminderHelper.appContext ?: return
    context
        .getSharedPreferences(THEME_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_THEME_MODE, mode.name)
        .apply()
}
