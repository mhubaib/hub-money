package com.hubmoney.app.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyColors
import com.hubmoney.app.core.ui.ConfirmDialog
import com.hubmoney.app.core.ui.IdrAmountTextField
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionType
import com.hubmoney.app.domain.usecase.CategoryFilterHelper
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlin.time.Instant
import kotlinx.datetime.toLocalDateTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionFormScreen(
    existing: Transaction?,
    uiState: TransactionsUiState,
    messages: SharedFlow<String>,
    onBack: () -> Unit,
    onSave: (
        previous: Transaction?,
        type: TransactionType,
        amountMinor: Long,
        feeMinor: Long,
        accountId: String,
        toAccountId: String?,
        categoryId: String?,
        subcategoryId: String?,
        note: String,
        occurredAtEpochMs: Long
    ) -> Unit,
    onDelete: (Transaction) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(messages) {
        messages.collect { snackbarHostState.showSnackbar(it) }
    }

    var type by remember(existing) { mutableStateOf(existing?.type ?: TransactionType.EXPENSE) }
    var amountDigits by remember(existing) { mutableStateOf(existing?.amountMinor?.toString().orEmpty()) }
    var feeDigits by remember(existing) {
        mutableStateOf(existing?.feeMinor?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var accountId by remember(existing, uiState.accounts) {
        mutableStateOf(
            existing?.accountId
                ?: uiState.accounts.firstOrNull { it.isActive }?.id
                ?: uiState.accounts.firstOrNull()?.id.orEmpty()
        )
    }
    var toAccountId by remember(existing, uiState.accounts) {
        mutableStateOf(existing?.toAccountId)
    }
    var categoryId by remember(existing) { mutableStateOf(existing?.categoryId) }
    var subcategoryId by remember(existing) { mutableStateOf(existing?.subcategoryId) }
    var note by remember(existing) { mutableStateOf(existing?.note.orEmpty()) }
    var occurredAtEpochMs by remember(existing) {
        mutableStateOf(existing?.occurredAtEpochMs ?: currentEpochMs())
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val availableAccounts = remember(uiState.accounts, existing) {
        uiState.accounts
            .filter { it.isActive || it.id == existing?.accountId || it.id == existing?.toAccountId }
            .sortedWith(compareBy({ !it.isActive }, { it.sortOrder }, { it.name.lowercase() }))
    }

    val categoryType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    val availableCategories = remember(uiState.categories, type, existing) {
        if (type == TransactionType.TRANSFER) emptyList()
        else CategoryFilterHelper.pickerCategories(
            categories = uiState.categories,
            type = categoryType,
            currentlySelectedCategoryId = if (existing?.type == type) existing.categoryId else null
        )
    }

    val availableSubcategories = remember(uiState.categories, uiState.subcategories, categoryId, existing) {
        val catId = categoryId
        if (type == TransactionType.TRANSFER || catId == null) emptyList()
        else CategoryFilterHelper.pickerSubcategories(
            categories = uiState.categories,
            subcategories = uiState.subcategories,
            categoryId = catId,
            currentlySelectedSubcategoryId = if (existing?.categoryId == catId) existing.subcategoryId else null
        )
    }

    val parsedAmount = IdrFormatter.parse(amountDigits) ?: 0L
    val parsedFee = if (type == TransactionType.TRANSFER) IdrFormatter.parse(feeDigits) ?: 0L else 0L

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Catat Transaksi" else "Edit Transaksi") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    if (existing != null) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus transaksi",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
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
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)
                options.forEachIndexed { idx, opt ->
                    SegmentedButton(
                        selected = type == opt,
                        onClick = {
                            if (type != opt) {
                                type = opt
                                categoryId = null
                                subcategoryId = null
                                if (opt != TransactionType.TRANSFER) {
                                    toAccountId = null
                                    feeDigits = ""
                                }
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(idx, options.size)
                    ) {
                        Text(opt.label)
                    }
                }
            }

            IdrAmountTextField(
                rawDigits = amountDigits,
                onRawDigitsChange = { amountDigits = it },
                label = "Nominal (IDR)"
            )

            // Akun asal
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (type == TransactionType.TRANSFER) "Dari Akun" else "Akun",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    availableAccounts.forEach { acc ->
                        val label = if (acc.isActive) acc.name else "${acc.name} (Nonaktif)"
                        FilterChip(
                            selected = accountId == acc.id,
                            onClick = {
                                accountId = acc.id
                                if (toAccountId == acc.id) toAccountId = null
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (type == TransactionType.TRANSFER) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ke Akun", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        availableAccounts.filter { it.id != accountId }.forEach { acc ->
                            val label = if (acc.isActive) acc.name else "${acc.name} (Nonaktif)"
                            FilterChip(
                                selected = toAccountId == acc.id,
                                onClick = { toAccountId = acc.id },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                IdrAmountTextField(
                    rawDigits = feeDigits,
                    onRawDigitsChange = { feeDigits = it },
                    label = "Biaya Admin (Opsional, IDR)",
                    supportingText = "Akan ikut memotong saldo akun pengirim."
                )

                if (parsedAmount > 0L) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HubMoneyColors.FeeAmber.copy(alpha = 0.16f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Total terpotong dari akun asal: ${IdrFormatter.format(parsedAmount + parsedFee)}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Diterima akun tujuan: ${IdrFormatter.format(parsedAmount)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            } else {
                // Kategori
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Kategori", style = MaterialTheme.typography.labelLarge)
                    if (availableCategories.isEmpty()) {
                        Text(
                            text = "Belum ada kategori aktif untuk ${type.label}. Aktifkan atau tambahkan di menu Kategori.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            availableCategories.forEach { cat ->
                                val label = if (cat.isActive) cat.name else "${cat.name} (Nonaktif)"
                                FilterChip(
                                    selected = categoryId == cat.id,
                                    onClick = {
                                        categoryId = cat.id
                                        subcategoryId = null
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }

                // Subkategori
                if (categoryId != null && availableSubcategories.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Subkategori (Opsional)", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            availableSubcategories.forEach { sub ->
                                val label = if (sub.isActive) sub.name else "${sub.name} (Nonaktif)"
                                FilterChip(
                                    selected = subcategoryId == sub.id,
                                    onClick = {
                                        subcategoryId = if (subcategoryId == sub.id) null else sub.id
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            // Tanggal & Jam
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(DateTimeFormatter.formatDateShort(occurredAtEpochMs))
                }
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null)
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(DateTimeFormatter.formatTime(occurredAtEpochMs))
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Catatan (Opsional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(4.dp))

            Button(
                enabled = !uiState.isSaving,
                onClick = {
                    onSave(
                        existing,
                        type,
                        parsedAmount,
                        parsedFee,
                        accountId,
                        toAccountId,
                        categoryId,
                        subcategoryId,
                        note,
                        occurredAtEpochMs
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(if (uiState.isSaving) "Menyimpan..." else if (existing == null) "Simpan Transaksi" else "Simpan Perubahan")
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = occurredAtEpochMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selectedMillis = datePickerState.selectedDateMillis
                    if (selectedMillis != null) {
                        val oldDt = DateTimeFormatter.toLocalDateTime(occurredAtEpochMs)
                        val pickedDate = Instant.fromEpochMilliseconds(selectedMillis)
                            .toLocalDateTime(TimeZone.UTC).date
                        occurredAtEpochMs = DateTimeFormatter.toEpochMs(
                            LocalDateTime(
                                pickedDate.year,
                                pickedDate.month,
                                pickedDate.day,
                                oldDt.hour,
                                oldDt.minute
                            )
                        )
                    }
                    showDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val dt = DateTimeFormatter.toLocalDateTime(occurredAtEpochMs)
        val timePickerState = rememberTimePickerState(
            initialHour = dt.hour,
            initialMinute = dt.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Pilih Waktu") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(onClick = {
                    occurredAtEpochMs = DateTimeFormatter.toEpochMs(
                        LocalDateTime(dt.year, dt.month, dt.day, timePickerState.hour, timePickerState.minute)
                    )
                    showTimePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Batal") }
            }
        )
    }

    if (showDeleteConfirm && existing != null) {
        ConfirmDialog(
            title = "Hapus Transaksi?",
            message = "Saldo akun terkait akan otomatis disesuaikan kembali.",
            confirmLabel = "Hapus",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDelete(existing)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}
