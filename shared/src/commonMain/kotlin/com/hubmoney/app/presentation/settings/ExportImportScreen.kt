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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
    onDismissPreview: () -> Unit,
    onConfirmImport: (ImportMode) -> Unit
) {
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Export & Import Data") },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (uiState.isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Export Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Export Data", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Simpan salinan penuh berformat JSON untuk restore, atau export laporan transaksi CSV untuk dibuka di Excel / Google Sheets.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        enabled = !uiState.isBusy,
                        onClick = {
                            onPrepareJsonExport { baseName, content ->
                                pendingSaveContent = content
                                fileSaverLauncher.launch(
                                    suggestedName = baseName,
                                    defaultExtension = "json"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Backup Penuh (.json)")
                    }
                    OutlinedButton(
                        enabled = !uiState.isBusy,
                        onClick = {
                            onPrepareCsvExport { baseName, content ->
                                pendingSaveContent = content
                                fileSaverLauncher.launch(
                                    suggestedName = baseName,
                                    defaultExtension = "csv"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Laporan Transaksi (.csv)")
                    }
                }
            }

            // Import Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Import Backup JSON", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Pilih file .json hasil export Hub Money. Anda akan melihat ringkasan sebelum data diterapkan dan saldo akun dihitung ulang otomatis.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        enabled = !uiState.isBusy,
                        onClick = { jsonPickerLauncher.launch() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pilih File Backup (.json)")
                    }
                }
            }

            // Last Import Result
            uiState.lastImportResult?.let { result ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "Hasil Import Terakhir (${result.mode.label})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text("• Akun diimpor: ${result.importedAccounts}", color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("• Kategori diimpor: ${result.importedCategories}", color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("• Subkategori diimpor: ${result.importedSubcategories}", color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("• Transaksi diimpor: ${result.importedTransactions}", color = MaterialTheme.colorScheme.onPrimaryContainer)
                        if (result.skippedItems > 0) {
                            Text("• Item dilewati (duplikat): ${result.skippedItems}", color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Isi file backup (Skema v${preview.payload.schemaVersion}):",
                    style = MaterialTheme.typography.labelLarge
                )
                Text("• Akun: ${preview.payload.accounts.size} (${preview.newAccountsCount} baru, ${preview.skippedAccountsCount} ada)")
                Text("• Kategori: ${preview.payload.categories.size} (${preview.newCategoriesCount} baru, ${preview.skippedCategoriesCount} ada)")
                Text("• Subkategori: ${preview.payload.subcategories.size} (${preview.newSubcategoriesCount} baru, ${preview.skippedSubcategoriesCount} ada)")
                Text("• Transaksi: ${preview.payload.transactions.size} (${preview.newTransactionsCount} baru, ${preview.skippedTransactionsCount} ada)")

                if (preview.warnings.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    preview.warnings.forEach { w ->
                        Text(
                            text = "Catatan: $w",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Pilih Mode Import:", style = MaterialTheme.typography.labelLarge)
                ImportMode.entries.forEach { mode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RadioButton(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode }
                        )
                        Column {
                            Text(mode.label, fontWeight = FontWeight.SemiBold)
                            Text(
                                mode.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedMode) }) {
                Text("Jalankan Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
