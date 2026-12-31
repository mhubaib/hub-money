package com.hubmoney.app.presentation.settings

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.security.BiometricLockGuard
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.core.ui.EyebrowSectionLabel
import com.hubmoney.app.core.ui.StatusPill
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.TintedIconBadge
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.hubmoney.app.domain.model.ImportMode
import com.hubmoney.app.domain.model.ImportPreview
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.dialogs.compose.rememberFileSaverLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readString
import io.github.vinceglb.filekit.writeString
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportImportScreen(
    uiState: SettingsUiState,
    messages: SharedFlow<String>,
    onBack: () -> Unit,
    onPrepareJsonExport: (onReady: (baseName: String, content: String) -> Unit) -> Unit,
    onPrepareCsvExport: (onReady: (baseName: String, content: String) -> Unit) -> Unit,
    onJsonFilePicked: (rawJson: String) -> Unit,
    onCsvFilePicked: (rawCsv: String) -> Unit,
    onDismissPreview: () -> Unit,
    onConfirmImport: (ImportMode) -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var pendingSaveContent by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(messages) {
        messages.collect { snackbarHostState.showSnackbar(it) }
    }

    val fileSaverLauncher = rememberFileSaverLauncher(
        dialogSettings = FileKitDialogSettings.createDefault()
    ) { savedFile ->
        val contentToWrite = pendingSaveContent
        pendingSaveContent = null
        scope.launch {
            if (savedFile != null && contentToWrite != null) {
                try {
                    savedFile.writeString(contentToWrite)
                    snackbarHostState.showSnackbar("File berhasil disimpan: ${savedFile.name}")
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar("Gagal menulis file: ${e.message ?: "error"}")
                }
            } else {
                snackbarHostState.showSnackbar("Penyimpanan dibatalkan.")
            }
        }
    }

    val jsonPickerLauncher = rememberFilePickerLauncher(
        type = FileKitType.File(extensions = listOf("json")),
        dialogSettings = FileKitDialogSettings.createDefault()
    ) { file ->
        if (file != null) {
            scope.launch {
                try {
                    val content = file.readString()
                    onJsonFilePicked(content)
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar("Gagal membaca file: ${e.message ?: "error"}")
                }
            }
        }
    }

    val csvPickerLauncher = rememberFilePickerLauncher(
        type = FileKitType.File(extensions = listOf("csv")),
        dialogSettings = FileKitDialogSettings.createDefault()
    ) { file ->
        if (file != null) {
            scope.launch {
                try {
                    val content = file.readString()
                    onCsvFilePicked(content)
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar("Gagal membaca file CSV: ${e.message ?: "error"}")
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = hubMoneyTopBarColors(),
                title = {
                    Text(
                        text = "Export & Import Data",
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

            // Export Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EyebrowSectionLabel(
                    text = "Export Data",
                    modifier = Modifier.padding(start = 4.dp)
                )
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                Text("Backup Penuh (.json)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Simpan seluruh akun, kategori, dan transaksi untuk restore.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            enabled = !uiState.isBusy,
                            onClick = {
                                onPrepareJsonExport { baseName, content ->
                                    pendingSaveContent = content
                                    BiometricLockGuard.suppressNextRelock()
                                    fileSaverLauncher.launch(
                                        suggestedName = baseName,
                                        defaultExtension = "json"
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text("Export Backup JSON")
                        }
                    }

                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = semantic.borderSubtle
                    )

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TintedIconBadge(
                                icon = Icons.Rounded.TableChart,
                                tint = semantic.transfer
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Laporan Transaksi (.csv)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Cocok dibuka di Excel atau Google Sheets untuk analisis.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            enabled = !uiState.isBusy,
                            onClick = {
                                onPrepareCsvExport { baseName, content ->
                                    pendingSaveContent = content
                                    BiometricLockGuard.suppressNextRelock()
                                    fileSaverLauncher.launch(
                                        suggestedName = baseName,
                                        defaultExtension = "csv"
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(HubMoneyTokens.HairlineWidth, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text("Export Laporan CSV")
                        }
                    }
                }
            }

            // Restore Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EyebrowSectionLabel(
                    text = "Restore Data",
                    modifier = Modifier.padding(start = 4.dp)
                )
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TintedIconBadge(
                                icon = Icons.Rounded.FileUpload,
                                tint = semantic.fee
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Import Backup JSON", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Pilih file .json Hub Money. Ringkasan akan tampil sebelum diterapkan dan saldo dihitung ulang otomatis.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            enabled = !uiState.isBusy,
                            onClick = {
                                BiometricLockGuard.suppressNextRelock()
                                jsonPickerLauncher.launch()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text("Pilih File Backup (.json)")
                        }
                    }

                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = semantic.borderSubtle
                    )

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TintedIconBadge(
                                icon = Icons.Rounded.TableChart,
                                tint = semantic.transfer
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Import Laporan CSV", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Gunakan file .csv hasil export Hub Money. Akun/kategori baru dibuat otomatis dan duplikat terdeteksi.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            enabled = !uiState.isBusy,
                            onClick = {
                                BiometricLockGuard.suppressNextRelock()
                                csvPickerLauncher.launch()
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(HubMoneyTokens.HairlineWidth, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text("Pilih File CSV (.csv)")
                        }
                    }
                }
            }

            // Last Import Result (2x2 metrics grid)
            uiState.lastImportResult?.let { result ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EyebrowSectionLabel(
                        text = "Hasil Import Terakhir",
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    SurfaceSectionCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Ringkasan Import",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StatusPill(
                                    text = result.mode.label,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ImportStatCell("Akun", result.importedAccounts, Modifier.weight(1f))
                                ImportStatCell("Kategori", result.importedCategories, Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ImportStatCell("Subkategori", result.importedSubcategories, Modifier.weight(1f))
                                ImportStatCell("Transaksi", result.importedTransactions, Modifier.weight(1f))
                            }
                            if (result.skippedItems > 0) {
                                StatusPill(
                                    text = "${result.skippedItems} item duplikat dilewati",
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    uiState.pendingImportPreview?.let { preview ->
        ImportPreviewDialog(
            preview = preview,
            onDismiss = onDismissPreview,
            onConfirm = onConfirmImport
        )
    }
}

@Composable
private fun ImportStatCell(label: String, count: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HubMoneyTokens.HairlineWidth, HubMoneyTheme.semantic.borderSubtle)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge.tabular(),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ImportPreviewDialog(
    preview: ImportPreview,
    onDismiss: () -> Unit,
    onConfirm: (ImportMode) -> Unit
) {
    var selectedMode by remember { mutableStateOf(ImportMode.MERGE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Konfirmasi Import Backup") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Isi file import (Skema v${preview.payload.schemaVersion})",
                    style = MaterialTheme.typography.labelLarge
                )
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    if (selectedMode == ImportMode.MERGE) {
                        PreviewCountRow("Akun", preview.newAccountsCount, preview.skippedAccountsCount)
                        HorizontalDivider(thickness = HubMoneyTokens.HairlineWidth, color = HubMoneyTheme.semantic.borderSubtle)
                        PreviewCountRow("Kategori", preview.newCategoriesCount, preview.skippedCategoriesCount)
                        HorizontalDivider(thickness = HubMoneyTokens.HairlineWidth, color = HubMoneyTheme.semantic.borderSubtle)
                        PreviewCountRow("Subkategori", preview.newSubcategoriesCount, preview.skippedSubcategoriesCount)
                        HorizontalDivider(thickness = HubMoneyTokens.HairlineWidth, color = HubMoneyTheme.semantic.borderSubtle)
                        PreviewCountRow("Transaksi", preview.newTransactionsCount, preview.skippedTransactionsCount)
                    } else {
                        val rp = preview.replacePayload
                        PreviewReplaceCountRow("Akun", rp.accounts.size)
                        HorizontalDivider(thickness = HubMoneyTokens.HairlineWidth, color = HubMoneyTheme.semantic.borderSubtle)
                        PreviewReplaceCountRow("Kategori", rp.categories.size)
                        HorizontalDivider(thickness = HubMoneyTokens.HairlineWidth, color = HubMoneyTheme.semantic.borderSubtle)
                        PreviewReplaceCountRow("Subkategori", rp.subcategories.size)
                        HorizontalDivider(thickness = HubMoneyTokens.HairlineWidth, color = HubMoneyTheme.semantic.borderSubtle)
                        PreviewReplaceCountRow("Transaksi", rp.transactions.size)
                    }
                }

                if (selectedMode == ImportMode.REPLACE) {
                    Text(
                        text = "Peringatan: seluruh akun, kategori, subkategori, dan transaksi lama akan dihapus lalu diganti murni dengan daftar di atas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (preview.warnings.isNotEmpty()) {
                    val shownWarnings = preview.warnings.take(5)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        shownWarnings.forEach { w ->
                            Text(
                                text = "Catatan: $w",
                                style = MaterialTheme.typography.bodyMedium,
                                color = HubMoneyTheme.semantic.fee
                            )
                        }
                        if (preview.warnings.size > shownWarnings.size) {
                            Text(
                                text = "+${preview.warnings.size - shownWarnings.size} catatan lainnya",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                Text("Pilih Mode Import", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImportMode.entries.forEach { mode ->
                        val selected = selectedMode == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                if (selected) 1.5.dp else HubMoneyTokens.HairlineWidth,
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else HubMoneyTheme.semantic.borderSubtle
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedMode = mode }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { selectedMode = mode }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode.label, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        mode.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMode) },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Jalankan Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun PreviewCountRow(label: String, newCount: Int, skippedCount: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            text = if (skippedCount > 0) "$newCount baru • $skippedCount ada" else "$newCount baru",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PreviewReplaceCountRow(label: String, totalCount: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(
            text = "$totalCount mengganti data lama",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
            color = MaterialTheme.colorScheme.error
        )
    }
}
