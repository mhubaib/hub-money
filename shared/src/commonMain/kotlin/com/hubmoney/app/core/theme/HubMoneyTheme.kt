package com.hubmoney.app.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object HubMoneyColors {
    val Emerald = Color(0xFF0F766E)
    val EmeraldLight = Color(0xFF14B8A6)
    val EmeraldBright = Color(0xFF2DD4BF)
    val EmeraldContainer = Color(0xFFCCFBF1)
    val OnEmeraldContainer = Color(0xFF0F514D)

    val Obsidian = Color(0xFF0F172A)
    val ObsidianElevated = Color(0xFF162032)
    val ObsidianBorder = Color(0xFF243248)

    val IncomeGreen = Color(0xFF059669)
    val IncomeGreenLight = Color(0xFF34D399)
    val IncomeGreenContainer = Color(0xFFD1FAE5)
    val ExpenseRed = Color(0xFFDC2626)
    val ExpenseRedLight = Color(0xFFFB7185)
    val ExpenseRedContainer = Color(0xFFFEE2E2)
    val TransferBlue = Color(0xFF2563EB)
    val TransferBlueLight = Color(0xFF60A5FA)
    val TransferBlueContainer = Color(0xFFDBEAFE)
    val FeeAmber = Color(0xFFD97706)
    val FeeAmberLight = Color(0xFFFBBF24)
    val FeeAmberContainer = Color(0xFFFEF3C7)

    val SlateBgLight = Color(0xFFF4F6F8)
    val SlateSurfaceLight = Color(0xFFFFFFFF)
    val SlateSurfaceVariantLight = Color(0xFFEFF2F6)
    val SlateTextLight = Color(0xFF0F172A)
    val SlateMutedLight = Color(0xFF64748B)
    val SlateOutlineLight = Color(0xFFCBD5E1)
    val SlateOutlineVariantLight = Color(0xFFE4E9F0)

    val SlateBgDark = Color(0xFF090D16)
    val SlateSurfaceDark = Color(0xFF111827)
    val SlateSurfaceVariantDark = Color(0xFF1C2536)
    val SlateTextDark = Color(0xFFF1F5F9)
    val SlateMutedDark = Color(0xFF94A3B8)
    val SlateOutlineDark = Color(0xFF334155)
    val SlateOutlineVariantDark = Color(0xFF1F2A3D)
}

object HubMoneyTokens {
    val CardRadius = 16.dp
    val HeroRadius = 24.dp
    val SheetRadius = 24.dp
    val BadgeRadius = 12.dp
    val PillRadius = 999.dp
    val HairlineWidth = 1.dp
}

@Immutable
data class HubMoneySemanticColors(
    val income: Color,
    val incomeContainer: Color,
    val incomeOnHero: Color,
    val expense: Color,
    val expenseContainer: Color,
    val expenseOnHero: Color,
    val transfer: Color,
    val transferContainer: Color,
    val fee: Color,
    val feeContainer: Color,
    val heroSurface: Color,
    val heroOnSurface: Color,
    val heroMuted: Color,
    val heroAccent: Color,
    val heroDivider: Color,
    val heroBorder: Color,
    val borderSubtle: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color
)

private val LightSemanticColors = HubMoneySemanticColors(
    income = HubMoneyColors.IncomeGreen,
    incomeContainer = HubMoneyColors.IncomeGreenContainer,
    incomeOnHero = HubMoneyColors.IncomeGreenLight,
    expense = HubMoneyColors.ExpenseRed,
    expenseContainer = HubMoneyColors.ExpenseRedContainer,
    expenseOnHero = HubMoneyColors.ExpenseRedLight,
    transfer = HubMoneyColors.TransferBlue,
    transferContainer = HubMoneyColors.TransferBlueContainer,
    fee = HubMoneyColors.FeeAmber,
    feeContainer = HubMoneyColors.FeeAmberContainer,
    heroSurface = HubMoneyColors.Obsidian,
    heroOnSurface = Color(0xFFF8FAFC),
    heroMuted = Color(0xFF94A3B8),
    heroAccent = HubMoneyColors.EmeraldLight,
    heroDivider = Color(0xFF233044),
    heroBorder = Color(0xFF1E293B),
    borderSubtle = HubMoneyColors.SlateOutlineVariantLight,
    shimmerBase = Color(0xFFE5EAF0),
    shimmerHighlight = Color(0xFFF2F5F9)
)

private val DarkSemanticColors = HubMoneySemanticColors(
    income = HubMoneyColors.IncomeGreenLight,
    incomeContainer = Color(0xFF064E3B),
    incomeOnHero = HubMoneyColors.IncomeGreenLight,
    expense = HubMoneyColors.ExpenseRedLight,
    expenseContainer = Color(0xFF4C0519),
    expenseOnHero = HubMoneyColors.ExpenseRedLight,
    transfer = HubMoneyColors.TransferBlueLight,
    transferContainer = Color(0xFF1E3A8A),
    fee = HubMoneyColors.FeeAmberLight,
    feeContainer = Color(0xFF451A03),
    heroSurface = HubMoneyColors.ObsidianElevated,
    heroOnSurface = Color(0xFFF8FAFC),
    heroMuted = Color(0xFF94A3B8),
    heroAccent = HubMoneyColors.EmeraldBright,
    heroDivider = Color(0xFF2A3950),
    heroBorder = Color(0xFF29384E),
    borderSubtle = HubMoneyColors.SlateOutlineVariantDark,
    shimmerBase = Color(0xFF182234),
    shimmerHighlight = Color(0xFF243248)
)

private val LocalHubMoneySemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = HubMoneyColors.Emerald,
    onPrimary = Color.White,
    primaryContainer = HubMoneyColors.EmeraldContainer,
    onPrimaryContainer = HubMoneyColors.OnEmeraldContainer,
    secondary = HubMoneyColors.Emerald,
    onSecondary = Color.White,
    secondaryContainer = HubMoneyColors.EmeraldContainer,
    onSecondaryContainer = HubMoneyColors.OnEmeraldContainer,
    tertiary = HubMoneyColors.FeeAmber,
    onTertiary = Color.White,
    tertiaryContainer = HubMoneyColors.FeeAmberContainer,
    onTertiaryContainer = Color(0xFF78350F),
    background = HubMoneyColors.SlateBgLight,
    onBackground = HubMoneyColors.SlateTextLight,
    surface = HubMoneyColors.SlateSurfaceLight,
    onSurface = HubMoneyColors.SlateTextLight,
    surfaceVariant = HubMoneyColors.SlateSurfaceVariantLight,
    onSurfaceVariant = HubMoneyColors.SlateMutedLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F4F8),
    surfaceContainerHigh = Color(0xFFE9EEF4),
    surfaceContainerHighest = Color(0xFFE2E8F0),
    outline = HubMoneyColors.SlateOutlineLight,
    outlineVariant = HubMoneyColors.SlateOutlineVariantLight,
    error = HubMoneyColors.ExpenseRed,
    onError = Color.White,
    errorContainer = HubMoneyColors.ExpenseRedContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColorScheme = darkColorScheme(
    primary = HubMoneyColors.EmeraldBright,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = HubMoneyColors.EmeraldBright,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Color(0xFF99F6E4),
    tertiary = HubMoneyColors.FeeAmberLight,
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF451A03),
    onTertiaryContainer = Color(0xFFFDE68A),
    background = HubMoneyColors.SlateBgDark,
    onBackground = HubMoneyColors.SlateTextDark,
    surface = HubMoneyColors.SlateSurfaceDark,
    onSurface = HubMoneyColors.SlateTextDark,
    surfaceVariant = HubMoneyColors.SlateSurfaceVariantDark,
    onSurfaceVariant = HubMoneyColors.SlateMutedDark,
    surfaceContainerLowest = Color(0xFF0B0F1A),
    surfaceContainerLow = Color(0xFF111827),
    surfaceContainer = Color(0xFF161F30),
    surfaceContainerHigh = Color(0xFF1E293B),
    surfaceContainerHighest = Color(0xFF283548),
    outline = HubMoneyColors.SlateOutlineDark,
    outlineVariant = HubMoneyColors.SlateOutlineVariantDark,
    error = HubMoneyColors.ExpenseRedLight,
    onError = Color(0xFF4C0519),
    errorContainer = Color(0xFF4C0519),
    onErrorContainer = Color(0xFFFECDD3)
)

private val HubMoneyTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 32.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 38.sp,
        letterSpacing = (-0.75).sp
    ),
    headlineLarge = TextStyle(
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 27.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp
    )
)

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

object HubMoneyTheme {
    val semantic: HubMoneySemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHubMoneySemanticColors.current
}

@Composable
fun HubMoneyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalHubMoneySemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HubMoneyTypography,
            content = content
        )
    }
}
