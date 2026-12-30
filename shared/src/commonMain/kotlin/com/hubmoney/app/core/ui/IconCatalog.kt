package com.hubmoney.app.core.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class IconOption(val key: String, val label: String, val icon: ImageVector)

object IconCatalog {
    val accountIcons = listOf(
        IconOption("payments", "Tunai", Icons.Rounded.Payments),
        IconOption("account_balance", "Bank", Icons.Rounded.AccountBalance),
        IconOption("smartphone", "E-Wallet", Icons.Rounded.Smartphone),
        IconOption("savings", "Tabungan", Icons.Rounded.Savings),
        IconOption("trending_up", "Investasi", Icons.Rounded.TrendingUp),
        IconOption("wallet", "Dompet", Icons.Rounded.AccountBalanceWallet)
    )

    val categoryIcons = listOf(
        IconOption("work", "Kerja", Icons.Rounded.Work),
        IconOption("card_giftcard", "Bonus", Icons.Rounded.CardGiftcard),
        IconOption("storefront", "Usaha", Icons.Rounded.Storefront),
        IconOption("trending_up", "Investasi", Icons.Rounded.TrendingUp),
        IconOption("add_circle", "Lainnya", Icons.Rounded.AddCircle),
        IconOption("restaurant", "Makan", Icons.Rounded.Restaurant),
        IconOption("directions_car", "Transport", Icons.Rounded.DirectionsCar),
        IconOption("receipt_long", "Tagihan", Icons.Rounded.ReceiptLong),
        IconOption("shopping_bag", "Belanja", Icons.Rounded.ShoppingBag),
        IconOption("local_hospital", "Kesehatan", Icons.Rounded.LocalHospital),
        IconOption("movie", "Hiburan", Icons.Rounded.Movie),
        IconOption("school", "Pendidikan", Icons.Rounded.School),
        IconOption("category", "Kategori", Icons.Rounded.Category),
        IconOption("more_horiz", "Umum", Icons.Rounded.MoreHoriz)
    )

    val colorPalette = listOf(
        "#0F766E", "#2E7D32", "#1565C0", "#0277BD",
        "#5E35B1", "#6A1B9A", "#AD1457", "#C62828",
        "#E65100", "#F9A825", "#00897B", "#546E7A"
    )

    fun resolveIcon(key: String?): ImageVector {
        if (key == null) return Icons.Rounded.Category
        return (accountIcons + categoryIcons).firstOrNull { it.key == key }?.icon
            ?: Icons.Rounded.Category
    }

    fun parseColor(hex: String?, fallback: Color = Color(0xFF0F766E)): Color {
        if (hex.isNullOrBlank()) return fallback
        val clean = hex.removePrefix("#")
        return try {
            val value = clean.toLong(16)
            when (clean.length) {
                6 -> Color(value or 0xFF000000L)
                8 -> Color(value)
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }
}
