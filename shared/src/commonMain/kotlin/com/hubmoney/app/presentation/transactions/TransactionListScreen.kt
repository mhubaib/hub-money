package com.hubmoney.app.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyColors
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.LoadingScreen
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.domain.model.TransactionFilter
import com.hubmoney.app.domain.model.TransactionType
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionListScreen(
    uiState: TransactionsUiState,
    messages: SharedFlow<String>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSearchChange: (String) -> Unit,
    onUpdateFilter: (TransactionFilter) -> Unit,
    onClearFilter: () -> Unit,
    onAddTransaction: () -> Unit,
    onEditTransaction: (String) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showFilterDialog by remember { mutableStateOf(false) }

    LaunchedEffect(messages) {
        messages.collect { snackbarHostState.showSnackbar(it) }
    }

    val accountsById = remember(uiState.accounts) { uiState.accounts.associateBy { it.id } }
    val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
    val subcategoriesById = remember(uiState.subcategories) { uiState.subcategories.associateBy { it.id } }

    val groupedByDate = remember(uiState.filteredTransactions) {
        uiState.filteredTransactions.groupBy { tx ->
            DateTimeFormatter.toLocalDateTime(tx.occurredAtEpochMs).date
        }
    }

    val hasActiveFilter = uiState.filter.type != null ||
        uiState.filter.accountId != null ||
        uiState.filter.categoryId != null

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Transaksi") },
                actions = {
                    IconButton(onClick = { showFilterDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = "Filter transaksi",
                            tint = if (hasActiveFilter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddTransaction) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah transaksi")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (uiState.isLoading) {
            LoadingScreen()
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Pemilih bulan
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onPreviousMonth) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Bulan sebelumnya")
                }
                Text(
                    text = DateTimeFormatter.formatMonthYear(uiState.selectedYear, uiState.selectedMonth),
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Bulan berikutnya")
                }
            }

            // Kartu ringkasan bulanan
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SummaryMiniColumn("Masuk", uiState.summary.totalIncomeMinor, HubMoneyColors.IncomeGreen)
                    SummaryMiniColumn("Keluar", uiState.summary.totalExpenseMinor, HubMoneyColors.ExpenseRed)
                    SummaryMiniColumn("Admin", uiState.summary.totalTransferFeeMinor, HubMoneyColors.FeeAmber)
                }
            }

            // Kolom pencarian
            OutlinedTextField(
                value = uiState.filter.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Cari catatan, akun, kategori...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.filter.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            if (hasActiveFilter) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter aktif",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(onClick = onClearFilter) {
                        Text("Reset Filter")
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(bottom = 96.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (groupedByDate.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = "Belum ada transaksi",
                            subtitle = "Tidak ada transaksi pada bulan atau filter ini. Tap + untuk mulai mencatat.",
                            icon = Icons.Rounded.ReceiptLong,
                            actionLabel = "Catat Transaksi",
                            onAction = onAddTransaction
                        )
                    }
                } else {
                    groupedByDate.forEach { (date, txs) ->
                        item(key = "header_$date") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = DateTimeFormatter.formatDateLong(date),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                        items(txs, key = { it.id }) { tx ->
                            TransactionRow(
                                transaction = tx,
                                accountsById = accountsById,
                                categoriesById = categoriesById,
                                subcategoriesById = subcategoriesById,
                                onClick = { onEditTransaction(tx.id) }
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFilterDialog) {
        TransactionFilterDialog(
            uiState = uiState,
            onDismiss = { showFilterDialog = false },
            onApply = { filter ->
                onUpdateFilter(filter)
                showFilterDialog = false
            }
        )
    }
}

@Composable
private fun SummaryMiniColumn(label: String, amountMinor: Long, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = IdrFormatter.format(amountMinor),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransactionFilterDialog(
    uiState: TransactionsUiState,
    onDismiss: () -> Unit,
    onApply: (TransactionFilter) -> Unit
) {
    var selectedType by remember { mutableStateOf(uiState.filter.type) }
    var selectedAccountId by remember { mutableStateOf(uiState.filter.accountId) }
    var selectedCategoryId by remember { mutableStateOf(uiState.filter.categoryId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filter Transaksi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Tipe Transaksi", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedType == null,
                        onClick = { selectedType = null },
                        label = { Text("Semua") }
                    )
                    TransactionType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = if (selectedType == t) null else t },
                            label = { Text(t.label) }
                        )
                    }
                }

                Text("Akun", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedAccountId == null,
                        onClick = { selectedAccountId = null },
                        label = { Text("Semua") }
                    )
                    uiState.accounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = if (selectedAccountId == acc.id) null else acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }

                Text("Kategori", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null },
                        label = { Text("Semua") }
                    )
                    uiState.categories.take(12).forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onApply(
                    uiState.filter.copy(
                        type = selectedType,
                        accountId = selectedAccountId,
                        categoryId = selectedCategoryId
                    )
                )
            }) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
