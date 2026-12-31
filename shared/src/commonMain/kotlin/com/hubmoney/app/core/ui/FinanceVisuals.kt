package com.hubmoney.app.core.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.domain.model.CategorySpending
import kotlin.math.abs

@Composable
fun SurfaceSectionCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(HubMoneyTokens.CardRadius),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = HubMoneyTheme.semantic.borderSubtle,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(HubMoneyTokens.HairlineWidth, borderColor)
    ) {
        Column(content = content)
    }
}

@Composable
fun MoneyDisplayText(
    amountMinor: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displaySmall,
    color: Color = MaterialTheme.colorScheme.onSurface,
    prefixColor: Color = color.copy(alpha = 0.65f),
    showSign: Boolean = false,
    isHidden: Boolean = false
) {
    val prefixSize = if (style.fontSize.value >= 24f) {
        (style.fontSize.value * 0.58f).sp
    } else {
        (style.fontSize.value * 0.78f).coerceAtLeast(11f).sp
    }

    if (isHidden) {
        val masked = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = prefixColor,
                    fontSize = prefixSize,
                    fontWeight = FontWeight.Medium
                )
            ) {
                append("Rp ")
            }
            withStyle(
                SpanStyle(
                    color = color,
                    fontWeight = style.fontWeight,
                    letterSpacing = 2.sp
                )
            ) {
                append("••••••")
            }
        }
        Text(
            text = masked,
            style = style.tabular(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        return
    }

    val signPrefix = when {
        amountMinor < 0 -> "-"
        showSign && amountMinor > 0 -> "+"
        else -> ""
    }
    val digitsOnly = IdrFormatter.format(abs(amountMinor)).removePrefix("Rp ").trim()
    val annotated = buildAnnotatedString {
        if (signPrefix.isNotEmpty()) {
            withStyle(SpanStyle(color = prefixColor, fontWeight = FontWeight.SemiBold)) {
                append(signPrefix)
            }
        }
        withStyle(
            SpanStyle(
                color = prefixColor,
                fontSize = prefixSize,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp
            )
        ) {
            append("Rp ")
        }
        withStyle(SpanStyle(color = color)) {
            append(digitsOnly)
        }
    }

    Text(
        text = annotated,
        style = style.tabular(),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun CashflowRatioBar(
    incomeMinor: Long,
    expenseMinor: Long,
    incomeColor: Color,
    expenseColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp
) {
    val safeIncome = incomeMinor.coerceAtLeast(0L).toFloat()
    val safeExpense = expenseMinor.coerceAtLeast(0L).toFloat()
    val total = safeIncome + safeExpense

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        if (total <= 0f) {
            drawRoundRect(color = trackColor, cornerRadius = radius)
            return@Canvas
        }

        val gapPx = if (safeIncome > 0f && safeExpense > 0f) 4.dp.toPx() else 0f
        val availableWidth = (size.width - gapPx).coerceAtLeast(0f)
        val incomeWidth = availableWidth * (safeIncome / total)
        val expenseWidth = availableWidth - incomeWidth

        if (incomeWidth > 0f) {
            drawRoundRect(
                color = incomeColor,
                topLeft = Offset.Zero,
                size = Size(incomeWidth, size.height),
                cornerRadius = radius
            )
        }
        if (expenseWidth > 0f) {
            drawRoundRect(
                color = expenseColor,
                topLeft = Offset(incomeWidth + gapPx, 0f),
                size = Size(expenseWidth, size.height),
                cornerRadius = radius
            )
        }
    }
}

@Composable
fun SpendingDonutChart(
    items: List<CategorySpending>,
    modifier: Modifier = Modifier,
    size: Dp = 108.dp,
    strokeWidth: Dp = 14.dp,
    centerTitle: String = "${items.size}",
    centerSubtitle: String = "kategori"
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val totalPercentage = items.sumOf { it.percentage.toDouble() }.toFloat().coerceAtLeast(0.01f)
    val gapDegrees = if (items.size > 1) 3.5f else 0f
    val totalSweep = 360f - (gapDegrees * items.size)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            if (items.isEmpty()) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
                return@Canvas
            }

            // Background remainder ring (if top categories don't add up to 100%)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt)
            )

            var startAngle = -90f
            items.forEach { item ->
                val share = (item.percentage / totalPercentage).coerceIn(0f, 1f)
                val sweep = (totalSweep * share).coerceAtLeast(2f)
                drawArc(
                    color = IconCatalog.parseColor(item.colorHex),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
                startAngle += sweep + gapDegrees
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.titleLarge.tabular(),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AppUserAvatar(
    displayName: String?,
    email: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    onClick: (() -> Unit)? = null
) {
    val initials = resolveInitials(displayName, email)
    val baseModifier = modifier
        .size(size)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.primaryContainer)
        .border(
            width = HubMoneyTokens.HairlineWidth,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
            shape = CircleShape
        )
    Box(
        modifier = if (onClick != null) baseModifier.clickable(onClick = onClick) else baseModifier,
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp
            ),
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

private fun resolveInitials(displayName: String?, email: String?): String {
    val source = displayName?.takeIf { it.isNotBlank() }
        ?: email?.substringBefore('@')?.takeIf { it.isNotBlank() }
        ?: return "HM"
    val parts = source.trim().split(Regex("[\\s._-]+")).filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
        source.length >= 2 -> source.take(2).uppercase()
        else -> source.take(1).uppercase()
    }
}

@Composable
fun rememberShimmerBrush(): Brush {
    val semantic = HubMoneyTheme.semantic
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translate by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )
    return Brush.linearGradient(
        colors = listOf(
            semantic.shimmerBase,
            semantic.shimmerHighlight,
            semantic.shimmerBase
        ),
        start = Offset(translate - 260f, 0f),
        end = Offset(translate, 120f)
    )
}

@Composable
fun DashboardSkeleton(modifier: Modifier = Modifier) {
    val brush = rememberShimmerBrush()
    val heroColor = HubMoneyTheme.semantic.heroSurface

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header skeleton
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .width(96.dp)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(brush)
                )
                Box(
                    Modifier
                        .width(168.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(brush)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(brush))
                Box(Modifier.size(40.dp).clip(CircleShape).background(brush))
            }
        }

        // Hero obsidian card skeleton
        Surface(
            modifier = Modifier.fillMaxWidth().height(200.dp),
            shape = RoundedCornerShape(HubMoneyTokens.HeroRadius),
            color = heroColor,
            border = BorderStroke(HubMoneyTokens.HairlineWidth, HubMoneyTheme.semantic.heroBorder)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    Modifier
                        .width(120.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Box(
                    Modifier
                        .width(210.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            Modifier
                                .width(110.dp)
                                .height(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                        )
                        Box(
                            Modifier
                                .width(110.dp)
                                .height(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                        )
                    }
                }
            }
        }

        // Quick actions skeleton
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            repeat(4) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(brush))
                    Box(Modifier.width(44.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(brush))
                }
            }
        }

        // Accounts row skeleton
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.width(90.dp).height(16.dp).clip(RoundedCornerShape(6.dp)).background(brush))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(2) {
                    Box(
                        Modifier
                            .width(152.dp)
                            .height(92.dp)
                            .clip(RoundedCornerShape(HubMoneyTokens.CardRadius))
                            .background(brush)
                    )
                }
            }
        }

        // Recent transactions skeleton
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.width(136.dp).height(16.dp).clip(RoundedCornerShape(6.dp)).background(brush))
            SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                repeat(3) { index ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(brush))
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(Modifier.width(130.dp).height(14.dp).clip(RoundedCornerShape(6.dp)).background(brush))
                            Box(Modifier.width(84.dp).height(11.dp).clip(RoundedCornerShape(5.dp)).background(brush))
                        }
                        Box(Modifier.width(72.dp).height(14.dp).clip(RoundedCornerShape(6.dp)).background(brush))
                    }
                    if (index < 2) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(1.dp)
                                .background(HubMoneyTheme.semantic.borderSubtle)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HeroAmountInput(
    rawDigits: String,
    onRawDigitsChange: (String) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    label: String = "Nominal (IDR)"
) {
    var isFocused by remember { mutableStateOf(false) }
    val formatted = IdrFormatter.formatInput(rawDigits)
    val textFieldValue = TextFieldValue(
        text = formatted,
        selection = TextRange(formatted.length)
    )
    val borderColor = if (isFocused) {
        accentColor.copy(alpha = 0.65f)
    } else {
        HubMoneyTheme.semantic.borderSubtle
    }

    SurfaceSectionCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        borderColor = borderColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rp",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor.copy(alpha = 0.72f)
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (formatted.isEmpty()) {
                        Text(
                            text = "0",
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp, lineHeight = 40.sp).tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        )
                    }
                    BasicTextField(
                        value = textFieldValue,
                        onValueChange = { newValue ->
                            val digits = newValue.text.filter { it.isDigit() }.take(15)
                            onRawDigitsChange(digits)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 34.sp,
                            lineHeight = 40.sp,
                            color = accentColor
                        ).tabular(),
                        cursorBrush = SolidColor(accentColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isFocused = it.isFocused }
                    )
                }
            }
        }
    }
}
