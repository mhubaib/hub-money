package com.hubmoney.app.presentation.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hubmoney.app.core.security.BiometricAuthResult
import com.hubmoney.app.core.security.authenticateWithBiometric
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.ui.ConfirmDialog

private val VaultBgTop = Color(0xFF0F172A)
private val VaultBgBottom = Color(0xFF070B14)
private val VaultButtonContent = Color(0xFF042F2E)

@Composable
fun BiometricLockScreen(
    onUnlocked: () -> Unit,
    onSignOut: () -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val haptic = LocalHapticFeedback.current
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val hasError = !errorMessage.isNullOrBlank()
    val accentColor by animateColorAsState(
        targetValue = if (hasError) semantic.expenseOnHero else semantic.heroAccent,
        animationSpec = tween(durationMillis = 300),
        label = "vault_accent_color"
    )

    val pulseTransition = rememberInfiniteTransition(label = "vault_pulse")
    val pulseProgress by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vault_pulse_progress"
    )

    fun triggerAuth(withHaptic: Boolean = false) {
        if (withHaptic) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        errorMessage = null
        authenticateWithBiometric(
            title = "Buka Hub Money",
            subtitle = "Verifikasi identitas untuk mengakses catatan keuangan Anda"
        ) { result ->
            when (result) {
                is BiometricAuthResult.Success -> onUnlocked()
                is BiometricAuthResult.Cancelled -> Unit
                is BiometricAuthResult.Error -> errorMessage = result.message
            }
        }
    }

    LaunchedEffect(Unit) {
        triggerAuth(withHaptic = false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(VaultBgTop, VaultBgBottom)
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        // Decorative upper-right concentric arcs echoing Hub Money's brand mark
        Canvas(modifier = Modifier.fillMaxSize()) {
            val anchor = Offset(size.width * 0.96f, size.height * 0.06f)
            val radii = listOf(size.width * 0.28f, size.width * 0.48f, size.width * 0.68f)
            radii.forEachIndexed { idx, radius ->
                drawCircle(
                    color = if (idx == 0) {
                        accentColor.copy(alpha = 0.09f)
                    } else {
                        Color.White.copy(alpha = 0.035f - (idx * 0.01f))
                    },
                    radius = radius,
                    center = anchor,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            // Top Editorial Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HubMoneyBrandMark(size = 40.dp)
                Column {
                    Text(
                        text = "HUB MONEY",
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = accentColor
                    )
                    Text(
                        text = "Brankas terkunci",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.heroMuted
                    )
                }
            }

            // Center interactive pulsing vault sensor
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Box(
                        modifier = Modifier.size(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val baseRadius = size.minDimension * 0.24f
                            val ringCount = 3
                            for (i in 1..ringCount) {
                                val expansion = pulseProgress * (7.dp.toPx() * i * 0.55f)
                                val radius = baseRadius + (i * 20.dp.toPx()) + expansion
                                val alpha = (0.24f - (i * 0.055f)) * (0.75f + 0.25f * (1f - pulseProgress))
                                drawCircle(
                                    color = accentColor.copy(alpha = alpha.coerceAtLeast(0.04f)),
                                    radius = radius,
                                    center = center,
                                    style = Stroke(width = if (i == 1) 1.5.dp.toPx() else 1.dp.toPx())
                                )
                            }
                            drawCircle(
                                color = accentColor.copy(alpha = 0.08f + (pulseProgress * 0.04f)),
                                radius = baseRadius + 16.dp.toPx(),
                                center = center
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(CircleShape)
                                .clickable { triggerAuth(withHaptic = true) },
                            shape = CircleShape,
                            color = semantic.heroSurface,
                            border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.55f)),
                            tonalElevation = 0.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Fingerprint,
                                    contentDescription = "Verifikasi sidik jari untuk membuka aplikasi",
                                    tint = accentColor,
                                    modifier = Modifier.size(42.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = if (hasError) {
                            "Verifikasi belum berhasil. Silakan coba lagi."
                        } else {
                            "Ketuk sensor atau tombol di bawah untuk membuka"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (hasError) semantic.expenseOnHero else semantic.heroMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }

            // Bottom Thumb Zone
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                errorMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.expenseOnHero.copy(alpha = 0.14f),
                        border = BorderStroke(
                            HubMoneyTokens.HairlineWidth,
                            semantic.expenseOnHero.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = semantic.expenseOnHero,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = semantic.heroOnSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }

                Button(
                    onClick = { triggerAuth(withHaptic = true) },
                    shape = RoundedCornerShape(HubMoneyTokens.PillRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.heroAccent,
                        contentColor = VaultButtonContent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Verifikasi & Buka",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showSignOutDialog = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = semantic.heroMuted,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Keluar dari Akun",
                        style = MaterialTheme.typography.labelLarge,
                        color = semantic.heroMuted
                    )
                }
            }
        }
    }

    if (showSignOutDialog) {
        ConfirmDialog(
            title = "Keluar dari Akun?",
            message = "Anda perlu masuk kembali menggunakan email atau akun Google untuk mengakses data Hub Money di perangkat ini.",
            confirmLabel = "Keluar",
            dismissLabel = "Batal",
            isDestructive = true,
            onConfirm = {
                showSignOutDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutDialog = false }
        )
    }
}
