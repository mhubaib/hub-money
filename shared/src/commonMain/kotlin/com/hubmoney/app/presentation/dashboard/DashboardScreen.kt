package com.hubmoney.app.presentation.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyColors
import com.hubmoney.app.core.ui.CategoryBadgeIcon
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.IconCatalog
import com.hubmoney.app.core.ui.LoadingScreen
import com.hubmoney.app.core.ui.SectionHeader
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.presentation.transactions.TransactionRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onAddTransaction: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenAccounts: () -> Unit,
    onEditTransaction: (String) -> Unit
) {
    val accountsById = remember(uiState.allAccounts) { uiState.allAccounts.associateBy { it.id } }
    val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
    val subcategoriesById = remember(uiState.subcategories) { uiState.subcategories.associateBy { it.id } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Halo, ${uiState.user?.displayName?.ifBlank { "Teman" } ?: "Teman"}",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = DateTimeFormatter.formatMonthYear(
                                uiState.monthlySummary.year,
                                uiState.monthlySummary.month
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddTransaction) {
                Icon(Icons.Rounded.Add, contentDescription = "Catat transaksi")
            }
        }
    ) { padding ->
        if (uiState.isLoading) {
            LoadingScreen()
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Total Saldo Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Total Saldo Aktif",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = IdrFormatter.format(uiState.totalActiveBalanceMinor),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HeroMetricPill(
                                label = "Pemasukan",
                                amountMinor = uiState.monthlySummary.totalIncomeMinor,
                                icon = Icons.Rounded.ArrowDownward,
                                modifier = Modifier.weight(1f)
                            )
                            HeroMetricPill(
                                label = "Pengeluaran",
                                amountMinor = uiState.monthlySummary.totalExpenseMinor,
                                icon = Icons.Rounded.ArrowUpward,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = buildString {
                                append("Arus kas bersih: ")
                                append(IdrFormatter.format(uiState.monthlySummary.netCashflowMinor, showSign = true))
                                if (uiState.monthlySummary.totalTransferFeeMinor > 0L) {
                                    append("  •  Biaya admin: ")
                                    append(IdrFormatter.format(uiState.monthlySummary.totalTransferFeeMinor))
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            // Akun aktif horizontal list
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Akun Saya",
                        actionText = "Kelola",
                        onActionClick = onOpenAccounts,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    if (uiState.activeAccounts.isEmpty()) {
                        Text(
                            text = "Belum ada akun aktif.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(uiState.activeAccounts, key = { it.id }) { account ->
                                MiniAccountCard(account = account, onClick = onOpenAccounts)
                            }
                        }
                    }
                }
            }

            // Pengeluaran kategori teratas
            if (uiState.monthlySummary.topExpenseCategories.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Pengeluaran Teratas Bulan Ini",
                                style = MaterialTheme.typography.titleMedium
                            )
                            uiState.monthlySummary.topExpenseCategories.forEach { cat ->
                                val barColor = IconCatalog.parseColor(cat.colorHex)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(cat.categoryName, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = "${IdrFormatter.format(cat.totalMinor)} (${(cat.percentage * 100).toInt()}%)",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { cat.percentage.coerceIn(0f, 1f) },
                                        color = barColor,
                                        trackColor = barColor.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Transaksi terbaru
            item {
                Column {
                    SectionHeader(
                        title = "Transaksi Terbaru",
                        actionText = "Lihat Semua",
                        onActionClick = onOpenTransactions,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        if (uiState.recentTransactions.isEmpty()) {
                            EmptyStateView(
                                title = "Belum ada catatan",
                                subtitle = "Catat transaksi pertama Anda dengan menekan tombol +.",
                                icon = Icons.Rounded.ReceiptLong
                            )
                        } else {
                            uiState.recentTransactions.forEachIndexed { idx, tx ->
                                TransactionRow(
                                    transaction = tx,
                                    accountsById = accountsById,
                                    categoriesById = categoriesById,
                                    subcategoriesById = subcategoriesById,
                                    onClick = { onEditTransaction(tx.id) }
                                )
                                if (idx < uiState.recentTransactions.lastIndex) {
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
        }
    }
}

@Composable
private fun HeroMetricPill(
    label: String,
    amountMinor: Long,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val contentColor = MaterialTheme.colorScheme.onPrimary
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = contentColor.copy(alpha = 0.12f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.height(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor.copy(alpha = 0.85f)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = IdrFormatter.format(amountMinor),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MiniAccountCard(account: Account, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .width(160.dp)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            CategoryBadgeIcon(
                iconKey = account.iconKey,
                colorHex = account.colorHex,
                sizeDp = 36
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = account.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = IdrFormatter.format(account.currentBalanceMinor),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
    }
}
