package com.hubmoney.app.presentation.budgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.core.ui.CategoryBadgeIcon
import com.hubmoney.app.core.ui.ConfirmDialog
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.EyebrowSectionLabel
import com.hubmoney.app.core.ui.IdrAmountTextField
import com.hubmoney.app.core.ui.LoadingScreen
import com.hubmoney.app.core.ui.MoneyDisplayText
import com.hubmoney.app.core.ui.PillSegmentedSelector
import com.hubmoney.app.core.ui.StatusPill
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.domain.model.Budget
import com.hubmoney.app.domain.model.BudgetProgress
import com.hubmoney.app.domain.model.BudgetStatus
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.presentation.transactions.CategoryPickerBottomSheet
import com.hubmoney.app.presentation.transactions.MonthSwitcherPill
import com.hubmoney.app.presentation.transactions.PickerSelectorRow
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(
    uiState: BudgetsUiState,
    messages: SharedFlow<String>,
    onBack: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSaveBudget: (
        existing: Budget?,
        categoryId: String?,
        limitMinor: Long,
        isRecurring: Boolean,
        alertThresholdPercent: Int,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteBudget: (Budget) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var editingBudget by remember { mutableStateOf<Budget?>(null) }
    var defaultOverallMode by remember { mutableStateOf(false) }
    var showFormSheet by remember { mutableStateOf(false) }
    var deletingBudget by remember { mutableStateOf<Budget?>(null) }

    LaunchedEffect(messages) {
        messages.collect { snackbarHostState.showSnackbar(it) }
    }

    val expenseCategories = remember(uiState.categories) {
        uiState.categories
            .filter { it.type == CategoryType.EXPENSE }
            .sortedWith(compareByDescending<Category> { it.isActive }.thenBy { it.name.lowercase() })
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
                        text = "Anggaran",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )
        },
        floatingActionButton = {
            if (!uiState.isLoading) {
                FloatingActionButton(
                    onClick = {
                        editingBudget = null
                        defaultOverallMode = uiState.overview.overallBudget == null
                        showFormSheet = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 2.dp,
                        pressedElevation = 4.dp
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah anggaran")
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
            MonthSwitcherPill(
                label = DateTimeFormatter.formatMonthYear(uiState.selectedYear, uiState.selectedMonth),
                onPrevious = onPreviousMonth,
                onNext = onNextMonth,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Overall Monthly Budget Hero Card or Accumulated Category Budgets Hero Card
                item(key = "overall_budget") {
                    val overall = uiState.overview.overallBudget
                    val hasCategoryBudgets = uiState.overview.categoryBudgets.isNotEmpty()
                    when {
                        overall != null -> {
                            OverallBudgetHeroCard(
                                progress = overall,
                                onEdit = {
                                    editingBudget = overall.budget
                                    defaultOverallMode = true
                                    showFormSheet = true
                                },
                                onDelete = { deletingBudget = overall.budget }
                            )
                        }
                        hasCategoryBudgets -> {
                            AccumulatedBudgetHeroCard(
                                categoryCount = uiState.overview.categoryBudgets.size,
                                spentMinor = uiState.overview.accumulatedSpentMinor,
                                limitMinor = uiState.overview.accumulatedLimitMinor,
                                remainingMinor = uiState.overview.accumulatedRemainingMinor,
                                ratio = uiState.overview.accumulatedRatio,
                                status = uiState.overview.accumulatedStatus,
                                totalOutflowMinor = uiState.overview.totalOutflowMinor,
                                onSetOverallBudget = {
                                    editingBudget = null
                                    defaultOverallMode = true
                                    showFormSheet = true
                                }
                            )
                        }
                        else -> {
                            SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        EyebrowSectionLabel("Total Pengeluaran Bulan Ini")
                                        MoneyDisplayText(
                                            amountMinor = uiState.overview.totalOutflowMinor,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                            color = HubMoneyTheme.semantic.expense
                                        )
                                        Text(
                                            text = "Belum ada batas anggaran total bulanan.",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    OutlinedButton(
                                        onClick = {
                                            editingBudget = null
                                            defaultOverallMode = true
                                            showFormSheet = true
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Atur")
                                    }
                                }
                            }
                        }
                    }
                }

                // Category Budgets
                item(key = "cat_header") {
                    EyebrowSectionLabel(
                        text = "Anggaran per Kategori (${uiState.overview.categoryBudgets.size})",
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                if (uiState.overview.categoryBudgets.isEmpty()) {
                    item(key = "cat_empty") {
                        SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                            EmptyStateView(
                                title = "Belum ada anggaran kategori",
                                subtitle = "Tetapkan batas bulanan untuk kategori pengeluaran seperti Makanan, Belanja, atau Transportasi.",
                                icon = Icons.Rounded.Savings,
                                compact = true,
                                actionLabel = "Tambah Anggaran",
                                onAction = {
                                    editingBudget = null
                                    defaultOverallMode = false
                                    showFormSheet = true
                                }
                            )
                        }
                    }
                } else {
                    items(uiState.overview.categoryBudgets, key = { it.budget.id }) { progress ->
                        CategoryBudgetCard(
                            progress = progress,
                            onEdit = {
                                editingBudget = progress.budget
                                defaultOverallMode = false
                                showFormSheet = true
                            },
                            onDelete = { deletingBudget = progress.budget }
                        )
                    }
                }
            }
        }
    }

    if (showFormSheet) {
        BudgetFormBottomSheet(
            existing = editingBudget,
            defaultOverall = defaultOverallMode,
            expenseCategories = expenseCategories,
            isSaving = uiState.isSaving,
            onDismiss = { showFormSheet = false },
            onSave = { categoryId, limitMinor, isRecurring, threshold ->
                onSaveBudget(editingBudget, categoryId, limitMinor, isRecurring, threshold) {
                    showFormSheet = false
                }
            }
        )
    }

    deletingBudget?.let { bud ->
        val label = if (bud.categoryId == null) {
            "Total Anggaran Bulanan"
        } else {
            uiState.categories.find { it.id == bud.categoryId }?.name ?: "kategori ini"
        }
        ConfirmDialog(
            title = "Hapus Anggaran?",
            message = "Anggaran untuk $label akan dihapus. Transaksi Anda tidak akan terpengaruh.",
            confirmLabel = "Hapus",
            isDestructive = true,
            onConfirm = {
                deletingBudget = null
                onDeleteBudget(bud)
            },
            onDismiss = { deletingBudget = null }
        )
    }
}

@Composable
private fun AccumulatedBudgetHeroCard(
    categoryCount: Int,
    spentMinor: Long,
    limitMinor: Long,
    remainingMinor: Long,
    ratio: Float,
    status: BudgetStatus,
    totalOutflowMinor: Long,
    onSetOverallBudget: () -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val barColor = when (status) {
        BudgetStatus.SAFE -> semantic.incomeOnHero
        BudgetStatus.WARNING -> Color(0xFFFBBF24)
        BudgetStatus.EXCEEDED -> semantic.expenseOnHero
    }
    val percent = (ratio * 100f).toInt()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HubMoneyTokens.HeroRadius),
        color = semantic.heroSurface,
        tonalElevation = 0.dp,
        border = BorderStroke(HubMoneyTokens.HairlineWidth, semantic.heroBorder)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val center = Offset(size.width * 0.96f, size.height * 0.1f)
                drawCircle(
                    color = barColor.copy(alpha = 0.14f),
                    radius = size.width * 0.25f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.045f),
                    radius = size.width * 0.42f,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Total Anggaran Kategori",
                            style = MaterialTheme.typography.bodyMedium,
                            color = semantic.heroMuted
                        )
                        Text(
                            text = "Akumulasi $categoryCount kategori",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.heroAccent
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(HubMoneyTokens.PillRadius),
                        color = barColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, barColor.copy(alpha = 0.28f))
                    ) {
                        Text(
                            text = "${status.label} • $percent%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold).tabular(),
                            color = barColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                MoneyDisplayText(
                    amountMinor = spentMinor,
                    style = MaterialTheme.typography.displaySmall,
                    color = semantic.heroOnSurface,
                    prefixColor = semantic.heroMuted
                )

                BudgetProgressBar(
                    ratio = ratio,
                    fillColor = barColor,
                    trackColor = semantic.heroDivider,
                    height = 8.dp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Batas ${IdrFormatter.format(limitMinor)}",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = semantic.heroMuted
                    )
                    Text(
                        text = if (remainingMinor >= 0L) {
                            "Sisa ${IdrFormatter.format(remainingMinor)}"
                        } else {
                            "Lewat ${IdrFormatter.format(-remainingMinor)}"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                        color = barColor
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Semua keluar: ${IdrFormatter.format(totalOutflowMinor)}",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = semantic.heroMuted,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Atur Total",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = semantic.heroAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onSetOverallBudget)
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OverallBudgetHeroCard(
    progress: BudgetProgress,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val barColor = when (progress.status) {
        BudgetStatus.SAFE -> semantic.incomeOnHero
        BudgetStatus.WARNING -> Color(0xFFFBBF24)
        BudgetStatus.EXCEEDED -> semantic.expenseOnHero
    }
    var menuExpanded by remember { mutableStateOf(false) }
    val percent = (progress.ratio * 100f).toInt()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(HubMoneyTokens.HeroRadius),
        color = semantic.heroSurface,
        tonalElevation = 0.dp,
        border = BorderStroke(HubMoneyTokens.HairlineWidth, semantic.heroBorder)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val center = Offset(size.width * 0.96f, size.height * 0.1f)
                drawCircle(
                    color = barColor.copy(alpha = 0.14f),
                    radius = size.width * 0.25f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.045f),
                    radius = size.width * 0.42f,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Total Anggaran Bulanan",
                            style = MaterialTheme.typography.bodyMedium,
                            color = semantic.heroMuted
                        )
                        if (progress.budget.isRecurring) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = "Berulang tiap bulan",
                                tint = semantic.heroAccent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(HubMoneyTokens.PillRadius),
                            color = barColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, barColor.copy(alpha = 0.28f))
                        ) {
                            Text(
                                text = "${progress.status.label} • $percent%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold).tabular(),
                                color = barColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Menu anggaran total",
                                    tint = semantic.heroMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Edit") },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onEdit()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDelete()
                                    }
                                )
                            }
                        }
                    }
                }

                MoneyDisplayText(
                    amountMinor = progress.spentMinor,
                    style = MaterialTheme.typography.displaySmall,
                    color = semantic.heroOnSurface,
                    prefixColor = semantic.heroMuted
                )

                BudgetProgressBar(
                    ratio = progress.ratio,
                    fillColor = barColor,
                    trackColor = semantic.heroDivider,
                    height = 8.dp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Batas ${IdrFormatter.format(progress.budget.limitMinor)}",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = semantic.heroMuted
                    )
                    Text(
                        text = if (progress.remainingMinor >= 0L) {
                            "Sisa ${IdrFormatter.format(progress.remainingMinor)}"
                        } else {
                            "Lewat ${IdrFormatter.format(-progress.remainingMinor)}"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                        color = barColor
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryBudgetCard(
    progress: BudgetProgress,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val cat = progress.category
    val statusColor = when (progress.status) {
        BudgetStatus.SAFE -> semantic.income
        BudgetStatus.WARNING -> semantic.fee
        BudgetStatus.EXCEEDED -> semantic.expense
    }
    val statusBg = when (progress.status) {
        BudgetStatus.SAFE -> semantic.incomeContainer
        BudgetStatus.WARNING -> semantic.feeContainer
        BudgetStatus.EXCEEDED -> semantic.expenseContainer
    }
    var menuExpanded by remember { mutableStateOf(false) }
    val percent = (progress.ratio * 100f).toInt()

    SurfaceSectionCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadgeIcon(
                    iconKey = cat?.iconKey ?: "category",
                    colorHex = cat?.colorHex ?: "#546E7A",
                    sizeDp = 38
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = cat?.name ?: "Kategori Dihapus",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (progress.budget.isRecurring) {
                            StatusPill(
                                text = "Rutin",
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "${IdrFormatter.format(progress.spentMinor)} / ${IdrFormatter.format(progress.budget.limitMinor)}",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = "$percent%",
                    containerColor = statusBg,
                    contentColor = statusColor
                )
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Menu anggaran",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                BudgetProgressBar(
                    ratio = progress.ratio,
                    fillColor = statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    height = 6.dp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = progress.status.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = statusColor
                    )
                    Text(
                        text = if (progress.remainingMinor >= 0L) {
                            "Sisa ${IdrFormatter.format(progress.remainingMinor)}"
                        } else {
                            "Lewat ${IdrFormatter.format(-progress.remainingMinor)}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold).tabular(),
                        color = statusColor
                    )
                }
            }
        }
    }
}

@Composable
private fun BudgetProgressBar(
    ratio: Float,
    fillColor: Color,
    trackColor: Color,
    height: androidx.compose.ui.unit.Dp
) {
    val clamped = ratio.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(height)
                    .clip(CircleShape)
                    .background(fillColor)
            )
        }
    }
}

private enum class BudgetScopeOption(val label: String) {
    OVERALL("Total Bulanan"),
    CATEGORY("Per Kategori")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetFormBottomSheet(
    existing: Budget?,
    defaultOverall: Boolean,
    expenseCategories: List<Category>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        categoryId: String?,
        limitMinor: Long,
        isRecurring: Boolean,
        alertThresholdPercent: Int
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = HubMoneyTheme.semantic

    var scope by remember {
        mutableStateOf(
            when {
                existing != null -> if (existing.categoryId == null) BudgetScopeOption.OVERALL else BudgetScopeOption.CATEGORY
                defaultOverall -> BudgetScopeOption.OVERALL
                else -> BudgetScopeOption.CATEGORY
            }
        )
    }
    var selectedCategoryId by remember {
        mutableStateOf(existing?.categoryId ?: expenseCategories.firstOrNull { it.isActive }?.id)
    }
    var limitDigits by remember {
        mutableStateOf(existing?.limitMinor?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var isRecurring by remember { mutableStateOf(existing?.isRecurring ?: true) }
    var threshold by remember { mutableStateOf(existing?.alertThresholdPercent ?: 80) }
    var showCategoryPicker by remember { mutableStateOf(false) }

    val selectedCategory = selectedCategoryId?.let { id -> expenseCategories.find { it.id == id } }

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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (existing == null) "Tambah Anggaran" else "Edit Anggaran",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            if (existing == null) {
                PillSegmentedSelector(
                    options = BudgetScopeOption.entries,
                    selected = scope,
                    labelProvider = { it.label },
                    onSelect = { scope = it }
                )
            }

            if (scope == BudgetScopeOption.CATEGORY) {
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    PickerSelectorRow(
                        label = "Kategori Pengeluaran",
                        value = selectedCategory?.name ?: "Pilih Kategori",
                        iconKey = selectedCategory?.iconKey,
                        colorHex = selectedCategory?.colorHex,
                        isPlaceholder = selectedCategory == null,
                        placeholderIcon = Icons.Rounded.Category,
                        onClick = { showCategoryPicker = true }
                    )
                }
            } else {
                Text(
                    text = "Batas ini menghitung seluruh pengeluaran bulan berjalan termasuk biaya admin transfer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            IdrAmountTextField(
                rawDigits = limitDigits,
                onRawDigitsChange = { limitDigits = it },
                label = "Batas Anggaran Bulanan (IDR)"
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EyebrowSectionLabel("Batas Peringatan", modifier = Modifier.padding(horizontal = 4.dp))
                PillSegmentedSelector(
                    options = listOf(70, 80, 90),
                    selected = threshold,
                    labelProvider = { "$it%" },
                    onSelect = { threshold = it }
                )
            }

            SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Berulang Tiap Bulan",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Otomatis berlaku untuk bulan-bulan berikutnya",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(checked = isRecurring, onCheckedChange = { isRecurring = it })
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Batal")
                }
                Button(
                    enabled = !isSaving && (scope == BudgetScopeOption.OVERALL || selectedCategoryId != null),
                    onClick = {
                        onSave(
                            if (scope == BudgetScopeOption.OVERALL) null else selectedCategoryId,
                            IdrFormatter.parse(limitDigits) ?: 0L,
                            isRecurring,
                            threshold
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text(if (isSaving) "Menyimpan..." else "Simpan")
                }
            }
        }
    }

    if (showCategoryPicker) {
        CategoryPickerBottomSheet(
            title = "Pilih Kategori Pengeluaran",
            categories = expenseCategories,
            selectedCategoryId = selectedCategoryId,
            selectedSubcategoryId = null,
            subcategoriesFor = { emptyList() },
            onSelect = { cat, _ ->
                selectedCategoryId = cat.id
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false }
        )
    }
}
