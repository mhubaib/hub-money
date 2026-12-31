package com.hubmoney.app.presentation.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.LoadingScreen
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.domain.model.Transaction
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
    val semantic = HubMoneyTheme.semantic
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = hubMoneyTopBarColors(),
                title = {
                    Text(
                        text = "Transaksi",
                        style = MaterialTheme.typography.headlineMedium
                    )
                },
                actions = {
                    Box(modifier = Modifier.padding(end = 6.dp)) {
                        IconButton(onClick = { showFilterDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = "Filter transaksi",
                                tint = if (hasActiveFilter) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (hasActiveFilter) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 10.dp, end = 10.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (!uiState.isLoading) {
                FloatingActionButton(
                    onClick = onAddTransaction,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 2.dp,
                        pressedElevation = 4.dp
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah transaksi")
                }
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
            // Month Switcher Pill
            MonthSwitcherPill(
                label = DateTimeFormatter.formatMonthYear(uiState.selectedYear, uiState.selectedMonth),
                onPrevious = onPreviousMonth,
                onNext = onNextMonth,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            Spacer(Modifier.height(10.dp))

            // Unified Monthly Summary Strip
            SurfaceSectionCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SummaryMiniColumn(
                        label = "Masuk",
                        amountMinor = uiState.summary.totalIncomeMinor,
                        color = semantic.income,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(HubMoneyTokens.HairlineWidth)
                            .fillMaxHeight()
                            .background(semantic.borderSubtle)
                    )
                    SummaryMiniColumn(
                        label = "Keluar",
                        amountMinor = uiState.summary.totalExpenseMinor,
                        color = semantic.expense,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(HubMoneyTokens.HairlineWidth)
                            .fillMaxHeight()
                            .background(semantic.borderSubtle)
                    )
                    SummaryMiniColumn(
                        label = "Admin",
                        amountMinor = uiState.summary.totalTransferFeeMinor,
                        color = semantic.fee,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Borderless Search Pill
            SearchPillBar(
                query = uiState.filter.searchQuery,
                onQueryChange = onSearchChange,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            // Inline Active Filter Chips
            if (hasActiveFilter) {
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    uiState.filter.type?.let { type ->
                        item(key = "filter_type") {
                            RemovableFilterChip(
                                label = type.label,
                                onRemove = { onUpdateFilter(uiState.filter.copy(type = null)) }
                            )
                        }
                    }
                    uiState.filter.accountId?.let { accId ->
                        val name = accountsById[accId]?.name ?: "Akun"
                        item(key = "filter_account") {
                            RemovableFilterChip(
                                label = name,
                                onRemove = { onUpdateFilter(uiState.filter.copy(accountId = null)) }
                            )
                        }
                    }
                    uiState.filter.categoryId?.let { catId ->
                        val name = categoriesById[catId]?.name ?: "Kategori"
                        item(key = "filter_category") {
                            RemovableFilterChip(
                                label = name,
                                onRemove = { onUpdateFilter(uiState.filter.copy(categoryId = null)) }
                            )
                        }
                    }
                    item(key = "filter_reset") {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onClearFilter)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (groupedByDate.isEmpty()) {
                    item {
                        SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                            EmptyStateView(
                                title = "Belum ada transaksi",
                                subtitle = "Tidak ada catatan pada bulan atau filter ini.",
                                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                compact = true,
                                actionLabel = "Catat Transaksi",
                                onAction = onAddTransaction
                            )
                        }
                    }
                } else {
                    groupedByDate.forEach { (date, txs) ->
                        val dailyNet = calculateDailyNet(txs)
                        item(key = "group_$date") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = DateTimeFormatter.formatDateLong(date),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val netColor = when {
                                        dailyNet > 0L -> semantic.income
                                        dailyNet < 0L -> semantic.expense
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    Text(
                                        text = IdrFormatter.format(dailyNet, showSign = dailyNet > 0L),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                        color = netColor
                                    )
                                }

                                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                                    txs.forEachIndexed { idx, tx ->
                                        TransactionRow(
                                            transaction = tx,
                                            accountsById = accountsById,
                                            categoriesById = categoriesById,
                                            subcategoriesById = subcategoriesById,
                                            onClick = { onEditTransaction(tx.id) }
                                        )
                                        if (idx < txs.lastIndex) {
                                            HorizontalDivider(
                                                thickness = HubMoneyTokens.HairlineWidth,
                                                color = semantic.borderSubtle,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                    }
                                }
                            }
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

private fun calculateDailyNet(transactions: List<Transaction>): Long =
    transactions.sumOf { tx ->
        when (tx.type) {
            TransactionType.INCOME -> tx.amountMinor
            TransactionType.EXPENSE -> -tx.amountMinor
            TransactionType.TRANSFER -> -tx.feeMinor
        }
    }

@Composable
private fun MonthSwitcherPill(
    label: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        border = BorderStroke(HubMoneyTokens.HairlineWidth, HubMoneyTheme.semantic.borderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onPrevious, modifier = Modifier.size(38.dp)) {
                Icon(
                    Icons.Rounded.ChevronLeft,
                    contentDescription = "Bulan sebelumnya",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(onClick = onNext, modifier = Modifier.size(38.dp)) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = "Bulan berikutnya",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun SearchPillBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HubMoneyTokens.PillRadius),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Cari catatan, akun, kategori...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Hapus pencarian",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable { onQueryChange("") }
                )
            }
        }
    }
}

@Composable
private fun RemovableFilterChip(
    label: String,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(HubMoneyTokens.PillRadius),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(HubMoneyTokens.HairlineWidth, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier
            .clip(RoundedCornerShape(HubMoneyTokens.PillRadius))
            .clickable(onClick = onRemove)
    ) {
        Row(
            modifier = Modifier.padding(start = 11.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Hapus filter $label",
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun SummaryMiniColumn(
    label: String,
    amountMinor: Long,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = IdrFormatter.format(amountMinor),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold).tabular(),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
            Button(
                onClick = {
                    onApply(
                        uiState.filter.copy(
                            type = selectedType,
                            accountId = selectedAccountId,
                            categoryId = selectedCategoryId
                        )
                    )
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
