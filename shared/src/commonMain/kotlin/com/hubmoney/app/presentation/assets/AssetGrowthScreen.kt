package com.hubmoney.app.presentation.assets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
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
import com.hubmoney.app.core.ui.LoadingScreen
import com.hubmoney.app.core.ui.MoneyDisplayText
import com.hubmoney.app.core.ui.PillSegmentedSelector
import com.hubmoney.app.core.ui.StatusPill
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.TrendLineAreaChart
import com.hubmoney.app.core.ui.formatCompactIdr
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.domain.usecase.AccountGrowthSummary
import com.hubmoney.app.domain.usecase.AssetRange
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetGrowthScreen(
    uiState: AssetGrowthUiState,
    hideBalance: Boolean,
    onToggleHideBalance: () -> Unit,
    onBack: () -> Unit,
    onSelectRange: (AssetRange) -> Unit,
    onSelectAccount: (String?) -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val result = uiState.result
    val selectedAccount = remember(uiState.accounts, uiState.selectedAccountId) {
        uiState.selectedAccountId?.let { id -> uiState.accounts.find { it.id == id } }
    }

    var scrubbedIndex by remember(result.points) {
        mutableStateOf(result.points.lastIndex.coerceAtLeast(0))
    }
    val activePoint = result.points.getOrNull(scrubbedIndex)
    val isLastPoint = scrubbedIndex == result.points.lastIndex

    val lineColor = when {
        selectedAccount != null -> IconCatalog.parseColor(selectedAccount.colorHex)
        result.changeMinor >= 0L -> semantic.income
        else -> semantic.expense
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
                        text = "Perkembangan Aset",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    Surface(
                        modifier = Modifier
                            .padding(end = 14.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleHideBalance),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(HubMoneyTokens.HairlineWidth, semantic.borderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (hideBalance) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (hideBalance) "Tampilkan saldo" else "Sembunyikan saldo",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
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

        val activeAccounts = result.accountSummaries
        if (activeAccounts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
            ) {
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyStateView(
                        title = "Belum ada akun aktif",
                        subtitle = "Tambahkan akun aktif terlebih dahulu untuk melihat grafik perkembangan aset.",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        compact = true
                    )
                }
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Interactive Asset Chart Card
            item(key = "hero_chart") {
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Header: account name, current/scrubbed balance, delta badge
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (selectedAccount != null) {
                                        CategoryBadgeIcon(
                                            iconKey = selectedAccount.iconKey,
                                            colorHex = selectedAccount.colorHex,
                                            sizeDp = 28
                                        )
                                    }
                                    Text(
                                        text = selectedAccount?.name ?: "Total Aset Aktif",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = activePoint?.fullLabel.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isLastPoint) MaterialTheme.colorScheme.onSurfaceVariant else lineColor
                                )
                            }

                            val displayedBalance = activePoint?.balanceMinor ?: result.endBalanceMinor
                            MoneyDisplayText(
                                amountMinor = displayedBalance,
                                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (displayedBalance < 0L) semantic.expense else MaterialTheme.colorScheme.onSurface,
                                isHidden = hideBalance
                            )

                            val displayedDelta = displayedBalance - result.startBalanceMinor
                            val displayedPct = if (result.startBalanceMinor == 0L) {
                                null
                            } else {
                                val base = abs(result.startBalanceMinor).toFloat()
                                (displayedDelta.toFloat() / base) * 100f
                            }
                            AssetDeltaPill(
                                changeMinor = displayedDelta,
                                changePercent = displayedPct,
                                rangeLabel = uiState.selectedRange.label,
                                hideBalance = hideBalance
                            )
                        }

                        if (result.points.size >= 2) {
                            TrendLineAreaChart(
                                labels = result.points.map { it.label },
                                values = result.points.map { it.balanceMinor },
                                lineColor = lineColor,
                                selectedIndex = scrubbedIndex,
                                onSelectIndex = { scrubbedIndex = it },
                                chartHeight = 200.dp,
                                forceZeroBaseline = false,
                                labelStep = uiState.selectedRange.labelStep,
                                hideValues = hideBalance
                            )
                        }

                        PillSegmentedSelector(
                            options = AssetRange.entries,
                            selected = uiState.selectedRange,
                            labelProvider = { it.label },
                            onSelect = onSelectRange
                        )
                    }
                }
            }

            // Period Stats Strip (Awal | Terendah | Tertinggi)
            item(key = "period_stats") {
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssetMiniMetric(
                            label = "Awal",
                            amountMinor = result.startBalanceMinor,
                            hideBalance = hideBalance,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(HubMoneyTokens.HairlineWidth)
                                .fillMaxHeight()
                                .background(semantic.borderSubtle)
                        )
                        AssetMiniMetric(
                            label = "Terendah",
                            amountMinor = result.minBalanceMinor,
                            hideBalance = hideBalance,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(HubMoneyTokens.HairlineWidth)
                                .fillMaxHeight()
                                .background(semantic.borderSubtle)
                        )
                        AssetMiniMetric(
                            label = "Tertinggi",
                            amountMinor = result.maxBalanceMinor,
                            hideBalance = hideBalance,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Per-account growth ledger
            item(key = "acc_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EyebrowSectionLabel("Perkembangan per Akun")
                    if (selectedAccount != null) {
                        Text(
                            text = "Lihat Total Aset",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onSelectAccount(null) }
                        )
                    }
                }
            }

            item(key = "acc_list") {
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    activeAccounts.forEachIndexed { idx, summary ->
                        val isSelected = summary.account.id == uiState.selectedAccountId
                        AccountGrowthRow(
                            summary = summary,
                            isSelected = isSelected,
                            hideBalance = hideBalance,
                            onClick = {
                                onSelectAccount(if (isSelected) null else summary.account.id)
                            }
                        )
                        if (idx < activeAccounts.lastIndex) {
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

@Composable
private fun AssetDeltaPill(
    changeMinor: Long,
    changePercent: Float?,
    rangeLabel: String,
    hideBalance: Boolean
) {
    val semantic = HubMoneyTheme.semantic
    val (bg, fg, arrow) = when {
        changeMinor > 0L -> Triple(semantic.incomeContainer, semantic.income, "▲")
        changeMinor < 0L -> Triple(semantic.expenseContainer, semantic.expense, "▼")
        else -> Triple(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.onSurfaceVariant, "•")
    }
    val text = if (hideBalance) {
        "$arrow ••• ($rangeLabel)"
    } else {
        buildString {
            append(arrow)
            append(" ")
            append(IdrFormatter.format(changeMinor, showSign = changeMinor > 0L))
            if (changePercent != null) {
                val pct = changePercent.roundToInt()
                val sign = if (pct > 0) "+" else ""
                append(" ($sign$pct%)")
            }
        }
    }
    StatusPill(
        text = text,
        containerColor = bg,
        contentColor = fg
    )
}

@Composable
private fun AssetMiniMetric(
    label: String,
    amountMinor: Long,
    hideBalance: Boolean,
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
            text = if (hideBalance) "Rp •••" else "Rp ${formatCompactIdr(amountMinor)}",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold).tabular(),
            color = if (!hideBalance && amountMinor < 0L) {
                HubMoneyTheme.semantic.expense
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AccountGrowthRow(
    summary: AccountGrowthSummary,
    isSelected: Boolean,
    hideBalance: Boolean,
    onClick: () -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val acc = summary.account
    val deltaColor = when {
        summary.changeMinor > 0L -> semantic.income
        summary.changeMinor < 0L -> semantic.expense
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryBadgeIcon(
            iconKey = acc.iconKey,
            colorHex = acc.colorHex,
            sizeDp = 38
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = acc.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (hideBalance) {
                    acc.type.label
                } else {
                    "${formatCompactIdr(summary.startBalanceMinor)} → ${formatCompactIdr(summary.endBalanceMinor)}"
                },
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            MoneyDisplayText(
                amountMinor = summary.endBalanceMinor,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = if (!hideBalance && summary.endBalanceMinor < 0L) semantic.expense else MaterialTheme.colorScheme.onSurface,
                isHidden = hideBalance
            )
            Text(
                text = if (hideBalance) {
                    "•••"
                } else {
                    IdrFormatter.format(summary.changeMinor, showSign = summary.changeMinor > 0L)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold).tabular(),
                color = deltaColor,
                maxLines = 1
            )
        }
    }
}
