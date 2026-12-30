package com.hubmoney.app.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object HubMoneyColors {
    val Emerald = Color(0xFF0F766E)
    val EmeraldLight = Color(0xFF14B8A6)
    val EmeraldContainer = Color(0xFFCCFBF1)
    val OnEmeraldContainer = Color(0xFF115E59)

    val IncomeGreen = Color(0xFF16A34A)
    val IncomeGreenContainer = Color(0xFFDCFCE7)
    val ExpenseRed = Color(0xFFDC2626)
    val ExpenseRedContainer = Color(0xFFFEE2E2)
    val TransferBlue = Color(0xFF2563EB)
    val TransferBlueContainer = Color(0xFFDBEAFE)
    val FeeAmber = Color(0xFFD97706)
    val FeeAmberContainer = Color(0xFFFEF3C7)

    val SlateBgLight = Color(0xFFF8FAFC)
    val SlateSurfaceLight = Color(0xFFFFFFFF)
    val SlateSurfaceVariantLight = Color(0xFFF1F5F9)
    val SlateTextLight = Color(0xFF0F172A)
    val SlateMutedLight = Color(0xFF64748B)
    val SlateOutlineLight = Color(0xFFE2E8F0)

    val SlateBgDark = Color(0xFF0B1120)
    val SlateSurfaceDark = Color(0xFF111827)
    val SlateSurfaceVariantDark = Color(0xFF1E293B)
    val SlateTextDark = Color(0xFFF1F5F9)
    val SlateMutedDark = Color(0xFF94A3B8)
    val SlateOutlineDark = Color(0xFF334155)
}

private val LightColorScheme = lightColorScheme(
    primary = HubMoneyColors.Emerald,
    onPrimary = Color.White,
    primaryContainer = HubMoneyColors.EmeraldContainer,
    onPrimaryContainer = HubMoneyColors.OnEmeraldContainer,
    secondary = HubMoneyColors.TransferBlue,
    onSecondary = Color.White,
    secondaryContainer = HubMoneyColors.TransferBlueContainer,
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = HubMoneyColors.FeeAmber,
    onTertiary = Color.White,
    background = HubMoneyColors.SlateBgLight,
    onBackground = HubMoneyColors.SlateTextLight,
    surface = HubMoneyColors.SlateSurfaceLight,
    onSurface = HubMoneyColors.SlateTextLight,
    surfaceVariant = HubMoneyColors.SlateSurfaceVariantLight,
    onSurfaceVariant = HubMoneyColors.SlateMutedLight,
    outline = HubMoneyColors.SlateOutlineLight,
    error = HubMoneyColors.ExpenseRed,
    onError = Color.White,
    errorContainer = HubMoneyColors.ExpenseRedContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = HubMoneyColors.EmeraldLight,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = HubMoneyColors.EmeraldContainer,
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF1E3A8A),
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    background = HubMoneyColors.SlateBgDark,
    onBackground = HubMoneyColors.SlateTextDark,
    surface = HubMoneyColors.SlateSurfaceDark,
    onSurface = HubMoneyColors.SlateTextDark,
    surfaceVariant = HubMoneyColors.SlateSurfaceVariantDark,
    onSurfaceVariant = HubMoneyColors.SlateMutedDark,
    outline = HubMoneyColors.SlateOutlineDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

private val HubMoneyTypography = Typography(
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 19.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
    labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp)
)

@Composable
fun HubMoneyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = HubMoneyTypography,
        content = content
    )
}
