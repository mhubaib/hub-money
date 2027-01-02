package com.hubmoney.app.presentation.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.LoadingScreen
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.formatCompactIdr
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.usecase.DayActivity
import com.hubmoney.app.domain.usecase.buildCalendarCells
import com.hubmoney.app.presentation.transactions.MonthSwitcherPill
import com.hubmoney.app.presentation.transactions.SummaryMiniColumn
import com.hubmoney.app.presentation.transactions.TransactionRow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

private val weekdayLabelsId = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    uiState: CalendarUiState,
    onBack: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onJumpToToday: () -> Unit,
    onAddTransactionOnDate: (Long) -> Unit,
    onEditTransaction: (String) -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    var sheetDate by remember { mutableStateOf<LocalDate?>(null) }

    val cells = remember(uiState.selectedYear, uiState.selectedMonth) {
        buildCalendarCells(uiState.selectedYear, uiState.selectedMonth, startOnMonday = true)
    }
    val weeks = remember(cells) { cells.chunked(7) }

    val isCurrentMonth = uiState.selectedYear == uiState.today.year &&
        uiState.selectedMonth == (uiState.today.month.ordinal + 1)

    val accountsById = remember(uiState.accounts) { uiState.accounts.associateBy { it.id } }
    val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
    val subcategoriesById = remember(uiState.subcategories) { uiState.subcategories.associateBy { it.id } }

    fun epochMsForDate(date: LocalDate): Long {
        val now = DateTimeFormatter.toLocalDateTime(currentEpochMs())
        return DateTimeFormatter.toEpochMs(LocalDateTime(date.year, date.month, date.day, now.hour, now.minute))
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
                        text = "Kalender",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    if (!isCurrentMonth) {
                        TextButton(
                            onClick = onJumpToToday,
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Text("Hari Ini")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (!uiState.isLoading) {
                FloatingActionButton(
                    onClick = { onAddTransactionOnDate(epochMsForDate(uiState.selectedDate)) },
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
        if (uiState.isLoading) {
            LoadingScreen()
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MonthSwitcherPill(
                label = DateTimeFormatter.formatMonthYear(uiState.selectedYear, uiState.selectedMonth),
                onPrevious = onPreviousMonth,
                onNext = onNextMonth,
                modifier = Modifier.padding(top = 4.dp)
            )

            // Monthly Summary Strip
            SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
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
                    val totalNet = uiState.summary.netMinor
                    val totalColor = when {
                        totalNet > 0L -> semantic.income
                        totalNet < 0L -> semantic.expense
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    SummaryMiniColumn(
                        label = "Total",
                        amountMinor = totalNet,
                        color = totalColor,
                        showSign = totalNet > 0L,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Full Monthly Calendar Grid
            SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Weekday Header (Sen - Min)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                    ) {
                        weekdayLabelsId.forEachIndexed { idx, label ->
                            Text(
                                text = label.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.4.sp
                                ),
                                color = if (idx >= 5) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = semantic.borderSubtle
                    )

                    // Weeks
                    weeks.forEachIndexed { weekIdx, weekDates ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 3.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            weekDates.forEach { date ->
                                if (date == null) {
                                    Spacer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(68.dp)
                                    )
                                } else {
                                    val activity = uiState.summary.days[date]
                                    val isToday = date == uiState.today
                                    val isSelected = date == uiState.selectedDate
                                    CalendarDayCell(
                                        date = date,
                                        activity = activity,
                                        isToday = isToday,
                                        isSelected = isSelected,
                                        onClick = {
                                            onSelectDate(date)
                                            sheetDate = date
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        if (weekIdx < weeks.lastIndex) {
                            HorizontalDivider(
                                thickness = HubMoneyTokens.HairlineWidth,
                                color = semantic.borderSubtle.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }

            // Quiet helper caption
            Text(
                text = "Ketuk tanggal mana pun untuk melihat atau menambah transaksi.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp)
            )
        }
    }

    sheetDate?.let { date ->
        val activity = uiState.summary.days[date] ?: DayActivity(date = date)
        DayTransactionsBottomSheet(
            activity = activity,
            accountsById = accountsById,
            categoriesById = categoriesById,
            subcategoriesById = subcategoriesById,
            onAddTransaction = {
                sheetDate = null
                onAddTransactionOnDate(epochMsForDate(date))
            },
            onEditTransaction = { txId ->
                sheetDate = null
                onEditTransaction(txId)
            },
            onDismiss = { sheetDate = null }
        )
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    activity: DayActivity?,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = HubMoneyTheme.semantic
    val hasIncome = (activity?.incomeMinor ?: 0L) > 0L
    val hasExpense = (activity?.expenseMinor ?: 0L) > 0L
    val hasTransferOnly = activity?.hasTransferOnly == true

    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        else -> Color.Transparent
    }
    val borderModifier = when {
        isSelected -> Modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
            shape = RoundedCornerShape(10.dp)
        )
        isToday -> Modifier.border(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
            shape = RoundedCornerShape(10.dp)
        )
        else -> Modifier
    }

    Column(
        modifier = modifier
            .height(68.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .then(borderModifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Day Number
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = date.day.toString(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isToday || isSelected || activity != null) FontWeight.Bold else FontWeight.Normal
                ).tabular(),
                color = when {
                    isToday -> MaterialTheme.colorScheme.onPrimary
                    activity != null || isSelected -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                }
            )
        }

        val incomeVal = activity?.incomeMinor ?: 0L
        val expenseVal = activity?.expenseMinor ?: 0L
        // Compact numeric daily totals (or subtle blue dot for fee-less transfer)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            if (hasIncome) {
                Text(
                    text = formatCompactIdr(incomeVal),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    ).tabular(),
                    color = semantic.income,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
            if (hasExpense) {
                Text(
                    text = formatCompactIdr(expenseVal),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    ).tabular(),
                    color = semantic.expense,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
            if (!hasIncome && !hasExpense && hasTransferOnly) {
                Box(
                    modifier = Modifier
                        .padding(bottom = 3.dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(semantic.transfer)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayTransactionsBottomSheet(
    activity: DayActivity,
    accountsById: Map<String, Account>,
    categoriesById: Map<String, Category>,
    subcategoriesById: Map<String, Subcategory>,
    onAddTransaction: () -> Unit,
    onEditTransaction: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = HubMoneyTheme.semantic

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
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DateTimeFormatter.formatDateLong(activity.date),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${activity.transactions.size} transaksi",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (activity.hasAnyTransaction) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(HubMoneyTokens.HairlineWidth, semantic.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SummaryMiniColumn(
                            label = "Masuk",
                            amountMinor = activity.incomeMinor,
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
                            amountMinor = activity.expenseMinor,
                            color = semantic.expense,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(HubMoneyTokens.HairlineWidth)
                                .fillMaxHeight()
                                .background(semantic.borderSubtle)
                        )
                        val netColor = when {
                            activity.netMinor > 0L -> semantic.income
                            activity.netMinor < 0L -> semantic.expense
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        SummaryMiniColumn(
                            label = "Total",
                            amountMinor = activity.netMinor,
                            color = netColor,
                            showSign = activity.netMinor > 0L,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(activity.transactions.size, key = { idx -> activity.transactions[idx].id }) { idx ->
                            val tx = activity.transactions[idx]
                            TransactionRow(
                                transaction = tx,
                                accountsById = accountsById,
                                categoriesById = categoriesById,
                                subcategoriesById = subcategoriesById,
                                showDate = false,
                                onClick = { onEditTransaction(tx.id) }
                            )
                            if (idx < activity.transactions.lastIndex) {
                                HorizontalDivider(
                                    thickness = HubMoneyTokens.HairlineWidth,
                                    color = semantic.borderSubtle,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyStateView(
                        title = "Belum ada transaksi",
                        subtitle = "Tidak ada catatan keuangan pada tanggal ini.",
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        compact = true
                    )
                }
            }

            Button(
                onClick = onAddTransaction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Catat di Tanggal Ini", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
