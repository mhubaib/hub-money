package com.hubmoney.app.core.util

import kotlin.math.abs

/**
 * Formatter nominal Rupiah (IDR) berbasis integer Long tanpa floating-point.
 * Contoh: 150000L -> "Rp 150.000", -50000L -> "-Rp 50.000".
 */
object IdrFormatter {
    fun format(amountMinor: Long, showPrefix: Boolean = true, showSign: Boolean = false): String {
        val isNegative = amountMinor < 0L
        val digits = abs(amountMinor).toString()
        val grouped = buildString(digits.length + digits.length / 3) {
            for (i in digits.indices) {
                if (i > 0 && (digits.length - i) % 3 == 0) {
                    append('.')
                }
                append(digits[i])
            }
        }
        val sign = when {
            isNegative -> "-"
            showSign && amountMinor > 0L -> "+"
            else -> ""
        }
        return if (showPrefix) "${sign}Rp $grouped" else "$sign$grouped"
    }

    /**
     * Memformat angka mentah di TextField (mis. "150000" -> "150.000").
     */
    fun formatInput(rawDigits: String): String {
        val clean = rawDigits.filter { it.isDigit() }.trimStart('0')
        if (clean.isEmpty()) return ""
        return format(clean.toLongOrNull() ?: return "", showPrefix = false)
    }

    /**
     * Mengubah teks berformat IDR (mis. "150.000" atau "Rp 150.000") menjadi Long.
     */
    fun parse(input: String): Long? {
        val clean = input.filter { it.isDigit() }
        if (clean.isEmpty()) return null
        return clean.toLongOrNull()
    }
}
