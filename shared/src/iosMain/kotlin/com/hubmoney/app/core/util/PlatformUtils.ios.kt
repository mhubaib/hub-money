package com.hubmoney.app.core.util

import platform.Foundation.NSDate
import platform.Foundation.NSUUID
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIDevice

actual fun currentEpochMs(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()

actual fun generateId(): String = NSUUID().UUIDString.lowercase()

actual fun platformName(): String = "ios_${UIDevice.currentDevice.systemVersion}"
