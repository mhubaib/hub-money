package com.hubmoney.app.presentation.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.core.ui.AppUserAvatar
import com.hubmoney.app.core.ui.CashflowRatioBar
import com.hubmoney.app.core.ui.CategoryBadgeIcon
import com.hubmoney.app.core.ui.DashboardSkeleton
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.IconCatalog
import com.hubmoney.app.core.ui.MoneyDisplayText
import com.hubmoney.app.core.ui.SectionHeader
import com.hubmoney.app.core.ui.SpendingDonutChart
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.CategorySpending
import com.hubmoney.app.presentation.transactions.TransactionRow

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onAddTransaction: () -> Unit,
    onQuickTransfer: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditTransaction: (String) -> Unit,
    hideBalance: Boolean = false,
    onToggleHideBalance: () -> Unit = {},
    onOpenBudgets: (() -> Unit)? = null,
    onOpenStatistics: (() -> Unit)? = null,
    onOpenAssetGrowth: (() -> Unit)? = null,
    onOpenBookmarks: () -> Unit = {},
    onOpenCalendar: () -> Unit = {}
) {
    val semantic = HubMoneyTheme.semantic
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val accountsById = remember(uiState.allAccounts) { uiState.allAccounts.associateBy { it.id } }
    val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
    val subcategoriesById = remember(uiState.subcategories) { uiState.subcategories.associateBy { it.id } }

    fun showComingSoon(feature: String) {
        scope.launch {
            snackbarHostState.showSnackbar("Fitur $feature segera hadir di tahap berikutnya.")
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                    Icon(Icons.Rounded.Add, contentDescription = "Catat transaksi")
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            if (uiState.isLoading) {
                DashboardSkeleton()
                return@Box
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Integrated Editorial Header
                item {
                    DashboardHeader(
                        displayName = uiState.user?.displayName,
                        email = uiState.user?.email,
                        monthYearLabel = DateTimeFormatter.formatMonthYear(
                            uiState.monthlySummary.year,
                            uiState.monthlySummary.month
                        ),
                        hideBalance = hideBalance,
                        onToggleHideBalance = onToggleHideBalance,
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Deep Obsidian Balance Hero Card
                item {
                    ObsidianBalanceHeroCard(
                        totalBalanceMinor = uiState.totalActiveBalanceMinor,
                        incomeMinor = uiState.monthlySummary.totalIncomeMinor,
                        expenseMinor = uiState.monthlySummary.totalExpenseMinor,
                        netCashflowMinor = uiState.monthlySummary.netCashflowMinor,
                        transferFeeMinor = uiState.monthlySummary.totalTransferFeeMinor,
                        hideBalance = hideBalance,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Quick Actions Grid (2 x 4)
                item {
                    QuickActionsRow(
                        onCalendar = onOpenCalendar,
                        onTransfer = onQuickTransfer,
                        onHistory = onOpenTransactions,
                        onAccounts = onOpenAccounts,
                        onBudgets = { onOpenBudgets?.invoke() ?: showComingSoon("Budgeting") },
                        onStatistics = { onOpenStatistics?.invoke() ?: showComingSoon("Statistik") },
                        onAssetGrowth = { onOpenAssetGrowth?.invoke() ?: showComingSoon("Grafik Aset") },
                        onBookmarks = onOpenBookmarks,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Akun Saya horizontal strip
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = "Akun Saya",
                            actionText = "Kelola",
                            onActionClick = onOpenAccounts,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        if (uiState.activeAccounts.isEmpty()) {
                            SurfaceSectionCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                Text(
                                    text = "Belum ada akun aktif. Tambahkan dompet atau rekening di menu Akun.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(uiState.activeAccounts, key = { it.id }) { account ->
                                    MiniAccountCard(
                                        account = account,
                                        hideBalance = hideBalance,
                                        onClick = onOpenAccounts
                                    )
                                }
                            }
                        }
                    }
                }

                // Pengeluaran Teratas (Donut Chart + Ranking)
                val transferFeeMinor = uiState.monthlySummary.totalTransferFeeMinor
                val totalOutflowMinor = uiState.monthlySummary.totalExpenseMinor + transferFeeMinor
                if (uiState.monthlySummary.topExpenseCategories.isNotEmpty() || transferFeeMinor > 0L) {
                    item {
                        val combinedSpending = remember(uiState.monthlySummary, totalOutflowMinor) {
                            val base = if (transferFeeMinor > 0L) {
                                uiState.monthlySummary.topExpenseCategories + CategorySpending(
                                    categoryId = "transfer_fee",
                                    categoryName = "Biaya Admin Transfer",
                                    colorHex = "#D97706",
                                    iconKey = "payments",
                                    totalMinor = transferFeeMinor,
                                    percentage = 0f
                                )
                            } else {
                                uiState.monthlySummary.topExpenseCategories
                            }
                            base
                                .sortedByDescending { it.totalMinor }
                                .map { item ->
                                    item.copy(
                                        percentage = if (totalOutflowMinor > 0L) {
                                            item.totalMinor.toFloat() / totalOutflowMinor.toFloat()
                                        } else {
                                            0f
                                        }
                                    )
                                }
                        }
                        TopSpendingCard(
                            categories = combinedSpending,
                            totalExpenseMinor = totalOutflowMinor,
                            hideBalance = hideBalance,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                // Transaksi Terbaru
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = "Transaksi Terbaru",
                            actionText = "Lihat Semua",
                            onActionClick = onOpenTransactions,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        SurfaceSectionCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            if (uiState.recentTransactions.isEmpty()) {
                                EmptyStateView(
                                    title = "Belum ada catatan bulan ini",
                                    subtitle = "Mulai catat pemasukan atau pengeluaran Anda.",
                                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                    compact = true,
                                    actionLabel = "Catat Transaksi",
                                    onAction = onAddTransaction
                                )
                            } else {
                                uiState.recentTransactions.forEachIndexed { idx, tx ->
                                    TransactionRow(
                                        transaction = tx,
                                        accountsById = accountsById,
                                        categoriesById = categoriesById,
                                        subcategoriesById = subcategoriesById,
                                        hideAmount = hideBalance,
                                        onClick = { onEditTransaction(tx.id) }
                                    )
                                    if (idx < uiState.recentTransactions.lastIndex) {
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

@Composable
private fun DashboardHeader(
    displayName: String?,
    email: String?,
    monthYearLabel: String,
    hideBalance: Boolean,
    onToggleHideBalance: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val greetingName = displayName?.ifBlank { "Teman" } ?: "Teman"
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = monthYearLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Halo, $greetingName",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleHideBalance),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(HubMoneyTokens.HairlineWidth, HubMoneyTheme.semantic.borderSubtle)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (hideBalance) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (hideBalance) "Tampilkan saldo" else "Sembunyikan saldo",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            AppUserAvatar(
                displayName = displayName,
                email = email,
                size = 40.dp,
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun ObsidianBalanceHeroCard(
    totalBalanceMinor: Long,
    incomeMinor: Long,
    expenseMinor: Long,
    netCashflowMinor: Long,
    transferFeeMinor: Long,
    hideBalance: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = HubMoneyTheme.semantic
    val totalOutflowMinor = expenseMinor + transferFeeMinor
    val isNetPositive = netCashflowMinor >= 0L
    val netColor = if (isNetPositive) semantic.incomeOnHero else semantic.expenseOnHero

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HubMoneyTokens.HeroRadius),
        color = semantic.heroSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(HubMoneyTokens.HairlineWidth, semantic.heroBorder)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle concentric arc motif matching Hub Money's brand icon
            Canvas(modifier = Modifier.matchParentSize()) {
                val center = Offset(size.width * 0.96f, size.height * 0.08f)
                val radii = listOf(size.width * 0.24f, size.width * 0.38f, size.width * 0.52f)
                radii.forEachIndexed { index, r ->
                    drawCircle(
                        color = if (index == 0) {
                            semantic.heroAccent.copy(alpha = 0.14f)
                        } else {
                            Color.White.copy(alpha = 0.05f - (index * 0.012f))
                        },
                        radius = r,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Saldo Aktif",
                        style = MaterialTheme.typography.bodyMedium,
                        color = semantic.heroMuted
                    )
                    Surface(
                        shape = RoundedCornerShape(HubMoneyTokens.PillRadius),
                        color = netColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, netColor.copy(alpha = 0.24f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(netColor)
                            )
                            Text(
                                text = if (hideBalance) {
                                    "Arus •••"
                                } else {
                                    IdrFormatter.format(netCashflowMinor, showSign = true)
                                },
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = netColor
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                MoneyDisplayText(
                    amountMinor = totalBalanceMinor,
                    style = MaterialTheme.typography.displaySmall,
                    color = semantic.heroOnSurface,
                    prefixColor = semantic.heroMuted,
                    isHidden = hideBalance
                )

                Spacer(Modifier.height(18.dp))

                CashflowRatioBar(
                    incomeMinor = incomeMinor,
                    expenseMinor = totalOutflowMinor,
                    incomeColor = semantic.incomeOnHero,
                    expenseColor = semantic.expenseOnHero,
                    trackColor = semantic.heroDivider,
                    height = 6.dp
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroFlowMetric(
                        label = "Pemasukan",
                        amountMinor = incomeMinor,
                        icon = Icons.Rounded.ArrowDownward,
                        accentColor = semantic.incomeOnHero,
                        textColor = semantic.heroOnSurface,
                        mutedColor = semantic.heroMuted,
                        hideBalance = hideBalance,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 2.dp)
                            .width(HubMoneyTokens.HairlineWidth)
                            .fillMaxHeight()
                            .background(semantic.heroDivider)
                    )
                    HeroFlowMetric(
                        label = "Pengeluaran",
                        amountMinor = totalOutflowMinor,
                        icon = Icons.Rounded.ArrowUpward,
                        accentColor = semantic.expenseOnHero,
                        textColor = semantic.heroOnSurface,
                        mutedColor = semantic.heroMuted,
                        hideBalance = hideBalance,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (transferFeeMinor > 0L) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = semantic.heroDivider
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (hideBalance) {
                            "Termasuk biaya admin transfer: Rp •••"
                        } else {
                            "Termasuk biaya admin transfer: ${IdrFormatter.format(transferFeeMinor)}"
                        },
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = semantic.heroMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroFlowMetric(
    label: String,
    amountMinor: Long,
    icon: ImageVector,
    accentColor: Color,
    textColor: Color,
    mutedColor: Color,
    hideBalance: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(11.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = mutedColor
            )
        }
        MoneyDisplayText(
            amountMinor = amountMinor,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = textColor,
            prefixColor = mutedColor,
            isHidden = hideBalance
        )
    }
}

@Composable
private fun QuickActionsRow(
    onCalendar: () -> Unit,
    onTransfer: () -> Unit,
    onHistory: () -> Unit,
    onAccounts: () -> Unit,
    onBudgets: () -> Unit,
    onStatistics: () -> Unit,
    onAssetGrowth: () -> Unit,
    onBookmarks: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            QuickActionButton(
                label = "Transfer",
                icon = Icons.Rounded.SwapHoriz,
                onClick = onTransfer,
                modifier = Modifier.weight(1f)
            )
            QuickActionButton(
                label = "Calendar",
                icon = Icons.Rounded.CalendarMonth,
                onClick = onCalendar,
                modifier = Modifier.weight(1f)
            )
            QuickActionButton(
                label = "Riwayat",
                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                onClick = onHistory,
                modifier = Modifier.weight(1f)
            )
            QuickActionButton(
                label = "Akun",
                icon = Icons.Rounded.AccountBalanceWallet,
                onClick = onAccounts,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            QuickActionButton(
                label = "Budget",
                icon = Icons.Rounded.Savings,
                onClick = onBudgets,
                modifier = Modifier.weight(1f)
            )
            QuickActionButton(
                label = "Statistik",
                icon = Icons.Rounded.BarChart,
                onClick = onStatistics,
                modifier = Modifier.weight(1f)
            )
            QuickActionButton(
                label = "Aset",
                icon = Icons.AutoMirrored.Rounded.ShowChart,
                onClick = onAssetGrowth,
                modifier = Modifier.weight(1f)
            )
            QuickActionButton(
                label = "Bookmark",
                icon = Icons.Rounded.Bookmark,
                onClick = onBookmarks,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier.size(50.dp),
            shape = RoundedCornerShape(16.dp),
            color = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            border = if (isPrimary) {
                null
            } else {
                BorderStroke(HubMoneyTokens.HairlineWidth, HubMoneyTheme.semantic.borderSubtle)
            },
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isPrimary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun MiniAccountCard(
    account: Account,
    hideBalance: Boolean,
    onClick: () -> Unit
) {
    SurfaceSectionCard(
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(HubMoneyTokens.CardRadius))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadgeIcon(
                    iconKey = account.iconKey,
                    colorHex = account.colorHex,
                    sizeDp = 34
                )
                Text(
                    text = account.type.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = account.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            MoneyDisplayText(
                amountMinor = account.currentBalanceMinor,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                isHidden = hideBalance
            )
        }
    }
}

@Composable
private fun TopSpendingCard(
    categories: List<CategorySpending>,
    totalExpenseMinor: Long,
    hideBalance: Boolean,
    modifier: Modifier = Modifier
) {
    SurfaceSectionCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pengeluaran Bulan Ini",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                MoneyDisplayText(
                    amountMinor = totalExpenseMinor,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = HubMoneyTheme.semantic.expense,
                    isHidden = hideBalance
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SpendingDonutChart(
                    items = categories,
                    size = 104.dp,
                    strokeWidth = 13.dp,
                    centerTitle = "${categories.size}",
                    centerSubtitle = "teratas"
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    categories.forEach { cat ->
                        val dotColor = IconCatalog.parseColor(cat.colorHex)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = cat.categoryName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${(cat.percentage * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                if (!hideBalance) {
                                    Text(
                                        text = IdrFormatter.format(cat.totalMinor),
                                        style = MaterialTheme.typography.labelMedium.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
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
