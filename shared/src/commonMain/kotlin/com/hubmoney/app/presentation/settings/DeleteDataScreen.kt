package com.hubmoney.app.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.security.BiometricLockGuard
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.ui.EyebrowSectionLabel
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.TintedIconBadge
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.mmk.kmpauth.google.GoogleButtonUiContainer
import kotlinx.coroutines.flow.SharedFlow

private enum class DeleteDialogType {
    TRANSACTIONS_ONLY,
    ALL_DATA,
    DELETE_ACCOUNT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteDataScreen(
    uiState: SettingsUiState,
    messages: SharedFlow<String>,
    onBack: () -> Unit,
    onOpenExportImport: () -> Unit,
    onClearAllTransactions: () -> Unit,
    onClearAllData: () -> Unit,
    onDeleteAccount: (password: String?, googleIdToken: String?, googleAccessToken: String?) -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val snackbarHostState = remember { SnackbarHostState() }
    var activeDialog by remember { mutableStateOf<DeleteDialogType?>(null) }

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
                        text = "Hapus Data & Akun",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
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

            // Rekomendasi Backup
            SurfaceSectionCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TintedIconBadge(
                            icon = Icons.Rounded.Download,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Simpan cadangan dulu",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Penghapusan bersifat permanen. Sebaiknya export backup JSON sebelum melanjutkan.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        enabled = !uiState.isBusy,
                        onClick = onOpenExportImport,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Buka Export & Import Data")
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EyebrowSectionLabel(
                    text = "Pilih Jenis Penghapusan",
                    modifier = Modifier.padding(start = 4.dp)
                )

                // Opsi 1: Hapus Semua Transaksi saja
                SurfaceSectionCard(
                    borderColor = semantic.fee.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TintedIconBadge(
                                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                tint = semantic.fee
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Hapus Transaksi Saja",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Menghapus seluruh riwayat transaksi dan mereset saldo setiap akun ke saldo awal. Akun, kategori, dan subkategori tetap aman.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            enabled = !uiState.isBusy,
                            onClick = { activeDialog = DeleteDialogType.TRANSACTIONS_ONLY },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semantic.fee,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            ),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text("Hapus Semua Transaksi")
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Opsi 2: Hapus Semua Data (Akun, Kategori, Subkategori, Transaksi)
                SurfaceSectionCard(
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TintedIconBadge(
                                icon = Icons.Rounded.DeleteForever,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Hapus Semua Data",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "Menghapus permanen seluruh akun, kategori, subkategori, dan transaksi hingga akun kembali kosong.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            enabled = !uiState.isBusy,
                            onClick = { activeDialog = DeleteDialogType.ALL_DATA },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text("Hapus Semua Data")
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Opsi 3: Hapus Akun Permanen
                SurfaceSectionCard(
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.65f),
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TintedIconBadge(
                                icon = Icons.Rounded.PersonRemove,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Hapus Akun Permanen",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "Menghapus profil, seluruh data keuangan, token perangkat, dan akun login Hub Money secara permanen.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            enabled = !uiState.isBusy,
                            onClick = { activeDialog = DeleteDialogType.DELETE_ACCOUNT },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text("Hapus Akun Saya")
                        }
                    }
                }
            }
        }
    }

    when (activeDialog) {
        DeleteDialogType.TRANSACTIONS_ONLY -> {
            GuardedDeleteDialog(
                title = "Hapus Semua Transaksi?",
                description = "Seluruh riwayat transaksi akan dihapus permanen dan saldo setiap akun akan direset ke saldo awal. Akun, kategori, dan subkategori tetap tersimpan.",
                requiredKeyword = "HAPUS",
                confirmLabel = "Hapus Transaksi",
                isBusy = uiState.isBusy,
                onConfirm = {
                    activeDialog = null
                    onClearAllTransactions()
                },
                onDismiss = { activeDialog = null }
            )
        }
        DeleteDialogType.ALL_DATA -> {
            GuardedDeleteDialog(
                title = "Hapus Semua Data?",
                description = "Seluruh akun, kategori, subkategori, dan transaksi akan dihapus permanen. Tindakan ini tidak dapat dibatalkan.",
                requiredKeyword = "HAPUS SEMUA",
                confirmLabel = "Hapus Semua Data",
                isBusy = uiState.isBusy,
                onConfirm = {
                    activeDialog = null
                    onClearAllData()
                },
                onDismiss = { activeDialog = null }
            )
        }
        DeleteDialogType.DELETE_ACCOUNT -> {
            DeleteAccountConfirmDialog(
                usesPasswordProvider = uiState.usesPasswordProvider,
                isBusy = uiState.isBusy,
                onConfirmPassword = { password ->
                    activeDialog = null
                    onDeleteAccount(password, null, null)
                },
                onConfirmGoogle = { idToken, accessToken ->
                    activeDialog = null
                    onDeleteAccount(null, idToken, accessToken)
                },
                onDismiss = { activeDialog = null }
            )
        }
        null -> Unit
    }
}

@Composable
private fun DeleteAccountConfirmDialog(
    usesPasswordProvider: Boolean,
    isBusy: Boolean,
    onConfirmPassword: (String) -> Unit,
    onConfirmGoogle: (idToken: String?, accessToken: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var keyword by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    val keywordOk = keyword.trim() == "HAPUS AKUN"
    val canConfirmPassword = keywordOk && password.isNotBlank() && !isBusy

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hapus Akun Permanen?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Seluruh data keuangan, profil, token perangkat, dan akun login Anda akan dihapus permanen dan tidak dapat dipulihkan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Ketik HAPUS AKUN untuk mengonfirmasi:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    placeholder = { Text("HAPUS AKUN") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    isError = keyword.isNotEmpty() && !keywordOk,
                    modifier = Modifier.fillMaxWidth()
                )
                if (usesPasswordProvider) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password Akun") },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Tampilkan password"
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = "Untuk keamanan, Anda akan diminta verifikasi ulang akun Google sebelum penghapusan dijalankan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (usesPasswordProvider) {
                Button(
                    enabled = canConfirmPassword,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = { onConfirmPassword(password) }
                ) {
                    Text("Hapus Akun")
                }
            } else {
                GoogleButtonUiContainer(
                    onGoogleSignInResult = { googleUser ->
                        if (googleUser != null) {
                            onConfirmGoogle(googleUser.idToken, googleUser.accessToken)
                        }
                    }
                ) {
                    Button(
                        enabled = keywordOk && !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        onClick = {
                            BiometricLockGuard.suppressNextRelock()
                            this.onClick()
                        }
                    ) {
                        Text("Verifikasi & Hapus")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun GuardedDeleteDialog(
    title: String,
    description: String,
    requiredKeyword: String,
    confirmLabel: String,
    isBusy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    val isConfirmed = input.trim() == requiredKeyword

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Ketik $requiredKeyword untuk mengonfirmasi:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(requiredKeyword) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    isError = input.isNotEmpty() && !isConfirmed,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = isConfirmed && !isBusy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                onClick = onConfirm
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
