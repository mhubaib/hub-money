package com.hubmoney.app.core.theme

enum class ThemeMode(val label: String) {
    SYSTEM("Sistem"),
    LIGHT("Terang"),
    DARK("Gelap")
}

expect fun loadSavedThemeMode(): ThemeMode

expect fun saveThemeMode(mode: ThemeMode)
