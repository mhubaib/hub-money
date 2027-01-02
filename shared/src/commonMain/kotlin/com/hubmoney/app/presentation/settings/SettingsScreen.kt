package com.hubmoney.app.presentation.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.security.BiometricAuthResult
import com.hubmoney.app.core.security.BiometricAvailability
import com.hubmoney.app.core.security.authenticateWithBiometric
import com.hubmoney.app.core.security.checkBiometricAvailability
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.theme.ThemeMode
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.core.ui.AppUserAvatar
import com.hubmoney.app.core.ui.ConfirmDialog
import com.hubmoney.app.core.ui.EyebrowSectionLabel
import com.hubmoney.app.core.ui.PillSegmentedSelector
import com.hubmoney.app.core.ui.StatusPill
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.TintedIconBadge
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.hubmoney.app.core.util.DateTimeFormatter
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    messages: SharedFlow<String>,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    biometricLockEnabled: Boolean = false,
    onBiometricLockChanged: (Boolean) -> Unit = {},
    screenProtectionEnabled: Boolean = false,
    onScreenProtectionChanged: (Boolean) -> Unit = {},
    onOpenCategories: () -> Unit,
    onOpenExportImport: () -> Unit,
    onOpenDeleteData: () -> Unit,
    onRecalculateBalances: () -> Unit,
    onSyncFcmToken: () -> Unit,
    onUpdateDailyReminder: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    budgetAlertsEnabled: Boolean = true,
    onBudgetAlertsChanged: (Boolean) -> Unit = {},
    onSignOut: () -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val biometricAvailability = remember(biometricLockEnabled) { checkBiometricAvailability() }

    LaunchedEffect(messages) {
        messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = hubMoneyTopBarColors(),
                title = {
                    Text(
                        text = "Pengaturan",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (uiState.isBusy) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }

            // Profile Card
            SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppUserAvatar(
                        displayName = uiState.user?.displayName,
                        email = uiState.user?.email,
                        size = 52.dp
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = uiState.user?.displayName?.ifBlank { "Pengguna Hub Money" } ?: "Pengguna",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = uiState.user?.email.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        StatusPill(
                            text = "IDR • Rupiah",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Tampilan / Theme
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EyebrowSectionLabel(
                    text = "Tampilan",
                    modifier = Modifier.padding(start = 4.dp)
                )
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            TintedIconBadge(
                                icon = Icons.Rounded.Palette,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tema Aplikasi",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Pilih terang, gelap, atau ikuti sistem",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        PillSegmentedSelector(
                            options = ThemeMode.entries,
                            selected = themeMode,
                            labelProvider = { it.label },
                            onSelect = onThemeModeChange
                        )
                    }
                }
            }

            // Keamanan
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EyebrowSectionLabel(
                    text = "Keamanan",
                    modifier = Modifier.padding(start = 4.dp)
                )
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TintedIconBadge(
                            icon = Icons.Rounded.Fingerprint,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kunci Biometrik",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when (biometricAvailability) {
                                    BiometricAvailability.AVAILABLE ->
                                        if (biometricLockEnabled) {
                                            "Wajib verifikasi saat aplikasi dibuka"
                                        } else {
                                            "Amankan aplikasi dengan biometrik atau PIN"
                                        }

                                    BiometricAvailability.NOT_ENROLLED ->
                                        "Daftarkan sidik jari atau kunci layar di HP"

                                    BiometricAvailability.UNAVAILABLE ->
                                        "Perangkat tidak mendukung kunci biometrik"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = biometricLockEnabled,
                            onCheckedChange = { wantEnabled ->
                                if (wantEnabled) {
                                    when (checkBiometricAvailability()) {
                                        BiometricAvailability.NOT_ENROLLED -> {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Daftarkan sidik jari atau kunci layar perangkat terlebih dahulu.")
                                            }
                                        }

                                        BiometricAvailability.UNAVAILABLE -> {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Perangkat tidak mendukung autentikasi biometrik atau kunci layar.")
                                            }
                                        }

                                        BiometricAvailability.AVAILABLE -> {
                                            authenticateWithBiometric(
                                                title = "Aktifkan Kunci Biometrik",
                                                subtitle = "Verifikasi identitas untuk mengaktifkan kunci aplikasi"
                                            ) { result ->
                                                when (result) {
                                                    is BiometricAuthResult.Success -> {
                                                        onBiometricLockChanged(true)
                                                        coroutineScope.launch {
                                                            snackbarHostState.showSnackbar("Kunci biometrik diaktifkan.")
                                                        }
                                                    }

                                                    is BiometricAuthResult.Cancelled -> Unit
                                                    is BiometricAuthResult.Error -> {
                                                        coroutineScope.launch {
                                                            snackbarHostState.showSnackbar(result.message)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    authenticateWithBiometric(
                                        title = "Nonaktifkan Kunci Biometrik",
                                        subtitle = "Verifikasi identitas untuk mematikan kunci aplikasi"
                                    ) { result ->
                                        when (result) {
                                            is BiometricAuthResult.Success -> {
                                                onBiometricLockChanged(false)
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar("Kunci biometrik dinonaktifkan.")
                                                }
                                            }

                                            is BiometricAuthResult.Cancelled -> Unit
                                            is BiometricAuthResult.Error -> {
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(result.message)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }
                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = semantic.borderSubtle,
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TintedIconBadge(
                            icon = Icons.Rounded.Security,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Proteksi Layar",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Blokir screenshot & sembunyikan di Recent Apps",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = screenProtectionEnabled,
                            onCheckedChange = onScreenProtectionChanged
                        )
                    }
                }
            }

            // Data & Backup
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EyebrowSectionLabel(
                    text = "Data & Backup",
                    modifier = Modifier.padding(start = 4.dp)
                )
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    SettingsMenuRow(
                        icon = Icons.Rounded.Category,
                        iconTint = MaterialTheme.colorScheme.primary,
                        title = "Kategori & Subkategori",
                        subtitle = "Atur kategori pemasukan & pengeluaran",
                        onClick = onOpenCategories
                    )
                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = semantic.borderSubtle,
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                    )
                    SettingsMenuRow(
                        icon = Icons.Rounded.ImportExport,
                        iconTint = semantic.transfer,
                        title = "Export & Import Data",
                        subtitle = "Backup/restore JSON dan export CSV",
                        onClick = onOpenExportImport
                    )
                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = semantic.borderSubtle,
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                    )
                    SettingsMenuRow(
                        icon = Icons.Rounded.Refresh,
                        iconTint = semantic.fee,
                        title = "Hitung Ulang Saldo Akun",
                        subtitle = "Sinkronkan ulang dari saldo awal & transaksi",
                        onClick = onRecalculateBalances
                    )
                }
            }

            // Notifikasi
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EyebrowSectionLabel(
                    text = "Notifikasi",
                    modifier = Modifier.padding(start = 4.dp)
                )
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TintedIconBadge(
                            icon = Icons.Rounded.NotificationsActive,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pengingat Catat Harian",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Setiap hari pukul ${
                                    DateTimeFormatter.formatTimePair(
                                        uiState.notificationPreferences.reminderHour,
                                        uiState.notificationPreferences.reminderMinute
                                    )
                                }",
                                style = MaterialTheme.typography.bodyMedium.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.notificationPreferences.dailyReminderEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateDailyReminder(
                                    enabled,
                                    uiState.notificationPreferences.reminderHour,
                                    uiState.notificationPreferences.reminderMinute
                                )
                            }
                        )
                    }
                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = semantic.borderSubtle,
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TintedIconBadge(
                            icon = Icons.Rounded.Savings,
                            tint = semantic.fee
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Peringatan Anggaran",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Notifikasi saat mendekati atau melewati batas",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = budgetAlertsEnabled,
                            onCheckedChange = onBudgetAlertsChanged
                        )
                    }
                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = semantic.borderSubtle,
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                    )
                    SettingsMenuRow(
                        icon = Icons.Rounded.Schedule,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = "Ubah Jam Pengingat",
                        subtitle = "Atur waktu pengingat harian Anda",
                        trailing = {
                            StatusPill(
                                text = DateTimeFormatter.formatTimePair(
                                    uiState.notificationPreferences.reminderHour,
                                    uiState.notificationPreferences.reminderMinute
                                ),
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = { showTimePicker = true }
                    )
                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = semantic.borderSubtle,
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                    )
                    SettingsMenuRow(
                        icon = Icons.Rounded.Sync,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = "Sinkronkan Token FCM",
                        subtitle = uiState.fcmTokenPreview?.let { "Token: ${it.take(18)}..." }
                            ?: "Perbarui registrasi push notification",
                        onClick = onSyncFcmToken
                    )
                }
            }

            // Zona Bahaya
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EyebrowSectionLabel(
                    text = "Zona Bahaya",
                    modifier = Modifier.padding(start = 4.dp)
                )
                SurfaceSectionCard(
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SettingsMenuRow(
                        icon = Icons.Rounded.DeleteSweep,
                        iconTint = MaterialTheme.colorScheme.error,
                        title = "Hapus Data & Akun",
                        subtitle = "Hapus transaksi, reset data, atau hapus akun permanen",
                        titleColor = MaterialTheme.colorScheme.error,
                        showChevron = true,
                        onClick = onOpenDeleteData
                    )
                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.18f),
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                    )
                    SettingsMenuRow(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        iconTint = MaterialTheme.colorScheme.error,
                        title = "Keluar dari Akun",
                        subtitle = "Akhiri sesi Hub Money di perangkat ini",
                        titleColor = MaterialTheme.colorScheme.error,
                        showChevron = false,
                        onClick = { showLogoutDialog = true }
                    )
                }
            }

            Text(
                text = "Hub Money • Versi 1.5.0",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 4.dp, bottom = 16.dp)
            )
        }
    }

    if (showTimePicker) {
        val state = rememberTimePickerState(
            initialHour = uiState.notificationPreferences.reminderHour,
            initialMinute = uiState.notificationPreferences.reminderMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Pilih Jam Pengingat") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    showTimePicker = false
                    onUpdateDailyReminder(true, state.hour, state.minute)
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Batal") }
            }
        )
    }

    if (showLogoutDialog) {
        ConfirmDialog(
            title = "Keluar dari Hub Money?",
            message = "Token notifikasi perangkat ini akan dibersihkan. Anda bisa masuk kembali kapan saja.",
            confirmLabel = "Keluar",
            isDestructive = true,
            onConfirm = {
                showLogoutDialog = false
                onSignOut()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }
}

@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    showChevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TintedIconBadge(icon = icon, tint = iconTint)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        } else if (showChevron) {
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
