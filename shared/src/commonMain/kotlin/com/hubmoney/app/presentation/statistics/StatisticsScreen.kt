package com.hubmoney.app.presentation.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.core.ui.CategoryBadgeIcon
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.EyebrowSectionLabel
import com.hubmoney.app.core.ui.HeroDonutRing
import com.hubmoney.app.core.ui.IconCatalog
import com.hubmoney.app.core.ui.LoadingScreen
import com.hubmoney.app.core.ui.MoneyDisplayText
import com.hubmoney.app.core.ui.PillSegmentedSelector
import com.hubmoney.app.core.ui.StatusPill
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.usecase.CategoryBreakdown
import com.hubmoney.app.domain.usecase.PeriodDelta
import com.hubmoney.app.presentation.transactions.MonthSwitcherPill
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatisticsScreen(
    uiState: StatisticsUiState,
    onBack: () -> Unit,
    onSelectType: (CategoryType) -> Unit,
    onSelectAccount: (String?) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenCategoryDetail: (categoryId: String, type: CategoryType, year: Int, month: Int, accountId: String?) -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    var showAccountSheet by remember { mutableStateOf(false) }

    val selectedAccount = remember(uiState.accounts, uiState.selectedAccountId) {
        uiState.selectedAccountId?.let { id -> uiState.accounts.find { it.id == id } }
    }
    val result = uiState.monthlyResult
    val (prevYear, prevMonth) = DateTimeFormatter.previousMonth(uiState.selectedYear, uiState.selectedMonth)
    val prevMonthLabel = DateTimeFormatter.formatMonthYear(prevYear, prevMonth).substringBefore(" ").take(3)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = hubMoneyTopBarColors(),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                title = {
                    Text(
                        text = "Statistik",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(HubMoneyTokens.PillRadius),
                        color = if (selectedAccount != null) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            HubMoneyTokens.HairlineWidth,
                            if (selectedAccount != null) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            } else {
                                semantic.borderSubtle
                            }
                        ),
                        modifier = Modifier
                            .padding(end = 14.dp)
                            .clip(RoundedCornerShape(HubMoneyTokens.PillRadius))
                            .clickable { showAccountSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = if (selectedAccount != null) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = selectedAccount?.name ?: "Semua Akun",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selectedAccount != null) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            )
        }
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
            MonthSwitcherPill(
                label = DateTimeFormatter.formatMonthYear(uiState.selectedYear, uiState.selectedMonth),
                onPrevious = onPreviousMonth,
                onNext = onNextMonth,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            Spacer(Modifier.height(8.dp))

            PillSegmentedSelector(
                options = listOf(CategoryType.EXPENSE, CategoryType.INCOME),
                selected = uiState.selectedType,
                labelProvider = { it.label },
                onSelect = onSelectType,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (result.categories.isEmpty()) {
                    item(key = "empty_stats") {
                        SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                            EmptyStateView(
                                title = "Belum ada ${uiState.selectedType.label.lowercase()}",
                                subtitle = if (selectedAccount != null) {
                                    "Tidak ada catatan pada akun ${selectedAccount.name} di bulan ini."
                                } else {
                                    "Tidak ada catatan pada bulan ini untuk ditampilkan."
                                },
                                icon = Icons.Rounded.BarChart,
                                compact = true
                            )
                        }
                    }
                } else {
                    // Editorial Hero Donut Card
                    item(key = "hero_donut") {
                        SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                HeroDonutRing(
                                    items = result.donutItems,
                                    size = 216.dp,
                                    strokeWidth = 20.dp
                                ) {
                                    Text(
                                        text = if (uiState.selectedType == CategoryType.EXPENSE) {
                                            "TOTAL KELUAR"
                                        } else {
                                            "TOTAL MASUK"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    MoneyDisplayText(
                                        amountMinor = result.totalMinor,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        prefixColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    DeltaBadge(
                                        delta = result.delta,
                                        type = uiState.selectedType,
                                        prevLabel = prevMonthLabel
                                    )
                                }

                                // Compact dot legend for donut slices (Top 5 + Lainnya)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    result.donutItems.forEach { item ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(IconCatalog.parseColor(item.colorHex))
                                            )
                                            Text(
                                                text = item.categoryName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${(item.percentage * 100f).roundToInt()}%",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Full Category Breakdown Ledger
                    item(key = "cat_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EyebrowSectionLabel("Rincian Kategori")
                            Text(
                                text = "${result.categories.size} kategori • ${result.transactionCount} transaksi",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    item(key = "cat_list") {
                        SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                            result.categories.forEachIndexed { idx, cat ->
                                CategoryBreakdownRow(
                                    item = cat,
                                    onClick = {
                                        onOpenCategoryDetail(
                                            cat.categoryId,
                                            uiState.selectedType,
                                            uiState.selectedYear,
                                            uiState.selectedMonth,
                                            uiState.selectedAccountId
                                        )
                                    }
                                )
                                if (idx < result.categories.lastIndex) {
                                    HorizontalDivider(
                                        thickness = HubMoneyTokens.HairlineWidth,
                                        color = semantic.borderSubtle,
                                        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAccountSheet) {
        StatisticsAccountFilterSheet(
            accounts = uiState.accounts,
            selectedAccountId = uiState.selectedAccountId,
            onSelect = { accId ->
                onSelectAccount(accId)
                showAccountSheet = false
            },
            onDismiss = { showAccountSheet = false }
        )
    }
}

@Composable
internal fun DeltaBadge(
    delta: PeriodDelta,
    type: CategoryType,
    prevLabel: String
) {
    val semantic = HubMoneyTheme.semantic
    val pct = delta.deltaPercent ?: return
    val rounded = pct.roundToInt()
    val arrow = when {
        rounded > 0 -> "▲"
        rounded < 0 -> "▼"
        else -> "•"
    }
    val isGood = when {
        rounded == 0 -> null
        type == CategoryType.INCOME -> rounded > 0
        else -> rounded < 0
    }
    val (bg, fg) = when (isGood) {
        true -> semantic.incomeContainer to semantic.income
        false -> semantic.expenseContainer to semantic.expense
        null -> MaterialTheme.colorScheme.surfaceContainer to MaterialTheme.colorScheme.onSurfaceVariant
    }
    StatusPill(
        text = "$arrow ${abs(rounded)}% vs $prevLabel",
        containerColor = bg,
        contentColor = fg
    )
}

@Composable
private fun CategoryBreakdownRow(
    item: CategoryBreakdown,
    onClick: () -> Unit
) {
    val catColor = IconCatalog.parseColor(item.colorHex)
    val percent = (item.percentage * 100f).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryBadgeIcon(
                iconKey = item.iconKey,
                colorHex = item.colorHex,
                sizeDp = 38
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.transactionCount} transaksi",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                MoneyDisplayText(
                    amountMinor = item.totalMinor,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold).tabular(),
                    color = catColor
                )
            }
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }

        // Hairline proportional bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 50.dp, end = 20.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(item.percentage.coerceIn(0f, 1f))
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(catColor)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatisticsAccountFilterSheet(
    accounts: List<Account>,
    selectedAccountId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = HubMoneyTheme.semantic
    val sorted = remember(accounts) {
        accounts.sortedWith(compareByDescending<Account> { it.isActive }.thenBy { it.name.lowercase() })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = HubMoneyTokens.SheetRadius, topEnd = HubMoneyTokens.SheetRadius),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = semantic.borderSubtle) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            Text(
                text = "Filter Akun Statistik",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item(key = "all_accounts") {
                    val isSelected = selectedAccountId == null
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(null) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(HubMoneyTokens.BadgeRadius))
                                    .background(MaterialTheme.colorScheme.surfaceContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Semua Akun",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                items(sorted, key = { it.id }) { acc ->
                    val isSelected = acc.id == selectedAccountId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(acc.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryBadgeIcon(iconKey = acc.iconKey, colorHex = acc.colorHex, sizeDp = 38)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = acc.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = acc.type.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}
