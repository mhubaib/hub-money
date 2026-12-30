package com.hubmoney.app.core.util

import android.os.Build
import java.util.UUID

actual fun currentEpochMs(): Long = System.currentTimeMillis()

actual fun generateId(): String = UUID.randomUUID().toString()

actual fun platformName(): String = "android_${Build.VERSION.SDK_INT}"
