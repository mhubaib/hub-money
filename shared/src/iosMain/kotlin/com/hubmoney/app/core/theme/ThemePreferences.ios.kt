package com.hubmoney.app.core.theme

import platform.Foundation.NSUserDefaults

private const val KEY_THEME_MODE = "hub_money_theme_mode"

actual fun loadSavedThemeMode(): ThemeMode {
    val saved = NSUserDefaults.standardUserDefaults.stringForKey(KEY_THEME_MODE)
    return ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.SYSTEM
}

actual fun saveThemeMode(mode: ThemeMode) {
    NSUserDefaults.standardUserDefaults.setObject(mode.name, forKey = KEY_THEME_MODE)
}
