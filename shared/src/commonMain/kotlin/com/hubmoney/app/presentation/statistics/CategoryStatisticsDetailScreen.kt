package com.hubmoney.app.presentation.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.core.ui.CategoryBadgeIcon
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.EyebrowSectionLabel
import com.hubmoney.app.core.ui.IconCatalog
import com.hubmoney.app.core.ui.MoneyDisplayText
import com.hubmoney.app.core.ui.StatusPill
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.TrendLineAreaChart
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.usecase.CategoryDetailResult
import com.hubmoney.app.presentation.transactions.TransactionRow
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryStatisticsDetailScreen(
    detail: CategoryDetailResult,
    accounts: List<Account>,
    categories: List<Category>,
    subcategories: List<Subcategory>,
    onBack: () -> Unit,
    onEditTransaction: (String) -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val accentColor = IconCatalog.parseColor(detail.colorHex)
    val accountsById = remember(accounts) { accounts.associateBy { it.id } }
    val categoriesById = remember(categories) { categories.associateBy { it.id } }
    val subcategoriesById = remember(subcategories) { subcategories.associateBy { it.id } }

    var selectedSubcategoryId by remember { mutableStateOf<String?>(null) }
    var filterByUncategorizedSub by remember { mutableStateOf(false) }
    var selectedTrendIdx by remember(detail.sixMonthTrend) {
        mutableStateOf(detail.sixMonthTrend.lastIndex.coerceAtLeast(0))
    }

    val (prevYear, prevMonth) = DateTimeFormatter.previousMonth(detail.year, detail.month)
    val prevMonthLabel = DateTimeFormatter.formatMonthYear(prevYear, prevMonth).substringBefore(" ").take(3)
    val accountName = detail.accountId?.let { accountsById[it]?.name }

    val displayedTransactions = remember(detail.transactions, selectedSubcategoryId, filterByUncategorizedSub) {
        when {
            filterByUncategorizedSub -> detail.transactions.filter { it.subcategoryId == null }
            selectedSubcategoryId != null -> detail.transactions.filter { it.subcategoryId == selectedSubcategoryId }
            else -> detail.transactions
        }
    }

    val activeTrendPoint = detail.sixMonthTrend.getOrNull(selectedTrendIdx)
    val avgSixMonthMinor = if (detail.sixMonthTrend.isNotEmpty()) {
        detail.sixMonthTrend.sumOf { it.amountMinor } / detail.sixMonthTrend.size
    } else {
        0L
    }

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
                        text = detail.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Editorial Summary Header Card
            item(key = "header_summary") {
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CategoryBadgeIcon(
                                iconKey = detail.iconKey,
                                colorHex = detail.colorHex,
                                sizeDp = 44
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = DateTimeFormatter.formatMonthYear(detail.year, detail.month),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${detail.type.label} • ${detail.transactionCount} transaksi",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (accountName != null) {
                                StatusPill(
                                    text = accountName,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MoneyDisplayText(
                                amountMinor = detail.totalMinor,
                                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            DeltaBadge(
                                delta = detail.delta,
                                type = detail.type,
                                prevLabel = prevMonthLabel
                            )
                        }
                    }
                }
            }

            // 1. Subcategory Breakdown (if present)
            if (detail.subcategories.isNotEmpty()) {
                item(key = "sub_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EyebrowSectionLabel("Rincian Subkategori")
                        if (selectedSubcategoryId != null || filterByUncategorizedSub) {
                            Text(
                                text = "Tampilkan Semua",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable {
                                    selectedSubcategoryId = null
                                    filterByUncategorizedSub = false
                                }
                            )
                        }
                    }
                }

                item(key = "sub_list") {
                    SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                        detail.subcategories.forEachIndexed { idx, sub ->
                            val isSelected = if (sub.subcategoryId == null) {
                                filterByUncategorizedSub
                            } else {
                                selectedSubcategoryId == sub.subcategoryId
                            }
                            val pct = (sub.percentage * 100f).roundToInt()

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .clickable {
                                        if (sub.subcategoryId == null) {
                                            filterByUncategorizedSub = !filterByUncategorizedSub
                                            selectedSubcategoryId = null
                                        } else {
                                            selectedSubcategoryId =
                                                if (selectedSubcategoryId == sub.subcategoryId) null else sub.subcategoryId
                                            filterByUncategorizedSub = false
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = sub.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${sub.transactionCount} transaksi",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column(horizontalAlignment = Alignment.End) {
                                        MoneyDisplayText(
                                            amountMinor = sub.totalMinor,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "$pct%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                            color = accentColor
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(sub.percentage.coerceIn(0f, 1f))
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(accentColor)
                                    )
                                }
                            }
                            if (idx < detail.subcategories.lastIndex) {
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

            // 2. 6-Month Line Chart Trend
            item(key = "trend_chart") {
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                EyebrowSectionLabel("Tren 6 Bulan Terakhir")
                                if (activeTrendPoint != null) {
                                    MoneyDisplayText(
                                        amountMinor = activeTrendPoint.amountMinor,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = activeTrendPoint.fullLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Rata-rata",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = IdrFormatter.format(avgSixMonthMinor),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        TrendLineAreaChart(
                            labels = detail.sixMonthTrend.map { it.label },
                            values = detail.sixMonthTrend.map { it.amountMinor },
                            lineColor = accentColor,
                            selectedIndex = selectedTrendIdx,
                            onSelectIndex = { selectedTrendIdx = it },
                            chartHeight = 168.dp,
                            forceZeroBaseline = true,
                            labelStep = 1
                        )
                    }
                }
            }

            // 3. Transaction list for the category in this month
            item(key = "tx_header") {
                EyebrowSectionLabel(
                    text = "Transaksi Bulan Ini (${displayedTransactions.size})",
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            if (displayedTransactions.isEmpty()) {
                item(key = "tx_empty") {
                    SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyStateView(
                            title = "Tidak ada transaksi",
                            subtitle = "Tidak ada catatan pada filter ini.",
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            compact = true
                        )
                    }
                }
            } else {
                item(key = "tx_list") {
                    SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                        displayedTransactions.forEachIndexed { idx, tx ->
                            TransactionRow(
                                transaction = tx,
                                accountsById = accountsById,
                                categoriesById = categoriesById,
                                subcategoriesById = subcategoriesById,
                                showDate = true,
                                onClick = { onEditTransaction(tx.id) }
                            )
                            if (idx < displayedTransactions.lastIndex) {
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
