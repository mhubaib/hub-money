package com.hubmoney.app.presentation.transactions

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.ui.CategoryBadgeIcon
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.EyebrowSectionLabel
import com.hubmoney.app.core.ui.PillSegmentedSelector
import com.hubmoney.app.core.ui.StatusPill
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.TransactionFilter
import com.hubmoney.app.domain.model.TransactionType

private sealed interface FilterStep {
    data object Main : FilterStep
    data object Account : FilterStep
    data object Category : FilterStep
    data class Subcategory(val category: com.hubmoney.app.domain.model.Category) : FilterStep
}

private enum class FilterTypeOption(val label: String, val type: TransactionType?) {
    ALL("Semua", null),
    INCOME("Masuk", TransactionType.INCOME),
    EXPENSE("Keluar", TransactionType.EXPENSE),
    TRANSFER("Transfer", TransactionType.TRANSFER)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFilterBottomSheet(
    uiState: TransactionsUiState,
    onDismiss: () -> Unit,
    onApply: (TransactionFilter) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = HubMoneyTheme.semantic

    var step by remember { mutableStateOf<FilterStep>(FilterStep.Main) }
    var draftType by remember { mutableStateOf(uiState.filter.type) }
    var draftAccountId by remember { mutableStateOf(uiState.filter.accountId) }
    var draftCategoryId by remember { mutableStateOf(uiState.filter.categoryId) }
    var draftSubcategoryId by remember { mutableStateOf(uiState.filter.subcategoryId) }

    var accountQuery by remember { mutableStateOf("") }
    var categoryQuery by remember { mutableStateOf("") }
    var categoryTab by remember {
        mutableStateOf(
            when (uiState.filter.type) {
                TransactionType.INCOME -> CategoryType.INCOME
                TransactionType.EXPENSE -> CategoryType.EXPENSE
                else -> {
                    val existingCat = uiState.categories.find { it.id == uiState.filter.categoryId }
                    existingCat?.type ?: CategoryType.EXPENSE
                }
            }
        )
    }

    val accountsById = remember(uiState.accounts) { uiState.accounts.associateBy { it.id } }
    val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
    val subcategoriesById = remember(uiState.subcategories) { uiState.subcategories.associateBy { it.id } }
    val subcategoriesByCategory = remember(uiState.subcategories) {
        uiState.subcategories.groupBy { it.categoryId }
            .mapValues { (_, list) ->
                list.sortedWith(compareByDescending<Subcategory> { it.isActive }.thenBy { it.name.lowercase() })
            }
    }

    val draftFilter = TransactionFilter(
        type = draftType,
        accountId = draftAccountId,
        categoryId = draftCategoryId,
        subcategoryId = draftSubcategoryId
    )
    val hasDraftFilter = draftType != null ||
        draftAccountId != null ||
        draftCategoryId != null ||
        draftSubcategoryId != null

    val previewMatchCount = remember(uiState.monthTransactions, draftFilter) {
        filterMonthTransactions(uiState.monthTransactions, draftFilter).size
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
                .imePadding()
                .padding(bottom = 12.dp)
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = when {
                        initialState is FilterStep.Main && targetState !is FilterStep.Main -> true
                        initialState is FilterStep.Category && targetState is FilterStep.Subcategory -> true
                        else -> false
                    }
                    if (forward) {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it / 3 } + fadeOut())
                    }
                },
                label = "filter_sheet_step"
            ) { currentStep ->
                when (currentStep) {
                    is FilterStep.Main -> {
                        val selectedAccount = draftAccountId?.let { accountsById[it] }
                        val selectedCategory = draftCategoryId?.let { categoriesById[it] }
                        val selectedSubcategory = draftSubcategoryId?.let { subcategoriesById[it] }
                        val isTransferType = draftType == TransactionType.TRANSFER

                        val categoryValueText = when {
                            isTransferType -> "Tidak berlaku untuk transfer"
                            selectedCategory == null -> "Semua Kategori"
                            selectedSubcategory != null -> "${selectedCategory.name} • ${selectedSubcategory.name}"
                            else -> selectedCategory.name
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 12.dp, top = 2.dp, bottom = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Filter Transaksi",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(
                                    enabled = hasDraftFilter,
                                    onClick = {
                                        draftType = null
                                        draftAccountId = null
                                        draftCategoryId = null
                                        draftSubcategoryId = null
                                    }
                                ) {
                                    Text("Reset")
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    EyebrowSectionLabel("Tipe Transaksi", modifier = Modifier.padding(horizontal = 4.dp))
                                    PillSegmentedSelector(
                                        options = FilterTypeOption.entries,
                                        selected = FilterTypeOption.entries.firstOrNull { it.type == draftType } ?: FilterTypeOption.ALL,
                                        labelProvider = { it.label },
                                        onSelect = { option ->
                                            draftType = option.type
                                            when (option.type) {
                                                TransactionType.TRANSFER -> {
                                                    draftCategoryId = null
                                                    draftSubcategoryId = null
                                                }
                                                TransactionType.INCOME -> {
                                                    categoryTab = CategoryType.INCOME
                                                    val cat = draftCategoryId?.let { categoriesById[it] }
                                                    if (cat != null && cat.type != CategoryType.INCOME) {
                                                        draftCategoryId = null
                                                        draftSubcategoryId = null
                                                    }
                                                }
                                                TransactionType.EXPENSE -> {
                                                    categoryTab = CategoryType.EXPENSE
                                                    val cat = draftCategoryId?.let { categoriesById[it] }
                                                    if (cat != null && cat.type != CategoryType.EXPENSE) {
                                                        draftCategoryId = null
                                                        draftSubcategoryId = null
                                                    }
                                                }
                                                null -> Unit
                                            }
                                        }
                                    )
                                }

                                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                                    PickerSelectorRow(
                                        label = "Akun",
                                        value = selectedAccount?.name ?: "Semua Akun",
                                        subtitle = selectedAccount?.type?.label,
                                        iconKey = selectedAccount?.iconKey,
                                        colorHex = selectedAccount?.colorHex,
                                        isPlaceholder = selectedAccount == null,
                                        placeholderIcon = Icons.Rounded.AccountBalanceWallet,
                                        onClick = {
                                            accountQuery = ""
                                            step = FilterStep.Account
                                        }
                                    )
                                    HorizontalDivider(
                                        thickness = HubMoneyTokens.HairlineWidth,
                                        color = semantic.borderSubtle,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                    PickerSelectorRow(
                                        label = "Kategori & Subkategori",
                                        value = categoryValueText,
                                        subtitle = if (!isTransferType && selectedCategory != null) {
                                            selectedCategory.type.label
                                        } else {
                                            null
                                        },
                                        iconKey = if (isTransferType) null else selectedCategory?.iconKey,
                                        colorHex = if (isTransferType) null else selectedCategory?.colorHex,
                                        isPlaceholder = isTransferType || selectedCategory == null,
                                        placeholderIcon = Icons.Rounded.Category,
                                        onClick = {
                                            if (!isTransferType) {
                                                categoryQuery = ""
                                                if (draftType == TransactionType.INCOME) {
                                                    categoryTab = CategoryType.INCOME
                                                } else if (draftType == TransactionType.EXPENSE) {
                                                    categoryTab = CategoryType.EXPENSE
                                                }
                                                step = FilterStep.Category
                                            }
                                        },
                                        modifier = if (isTransferType) Modifier.alpha(0.5f) else Modifier
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Batal")
                                    }
                                    Button(
                                        onClick = { onApply(draftFilter) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1.4f)
                                    ) {
                                        Text("Terapkan ($previewMatchCount)")
                                    }
                                }
                            }
                        }
                    }

                    is FilterStep.Account -> {
                        val sortedAccounts = remember(uiState.accounts, accountQuery) {
                            val q = accountQuery.trim().lowercase()
                            uiState.accounts
                                .filter { q.isEmpty() || it.name.lowercase().contains(q) || it.type.label.lowercase().contains(q) }
                                .sortedWith(compareByDescending<Account> { it.isActive }.thenBy { it.name.lowercase() })
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            SheetStepHeader(
                                title = "Pilih Akun",
                                onBack = { step = FilterStep.Main }
                            )
                            if (uiState.accounts.size > 5) {
                                SearchPillBar(
                                    query = accountQuery,
                                    onQueryChange = { accountQuery = it },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (accountQuery.isBlank()) {
                                    item(key = "all_accounts") {
                                        FilterAllOptionRow(
                                            label = "Semua Akun",
                                            icon = Icons.Rounded.AccountBalanceWallet,
                                            isSelected = draftAccountId == null,
                                            onClick = {
                                                draftAccountId = null
                                                step = FilterStep.Main
                                            }
                                        )
                                    }
                                }
                                if (sortedAccounts.isEmpty()) {
                                    item(key = "no_accounts") {
                                        EmptyStateView(
                                            title = "Akun tidak ditemukan",
                                            subtitle = "Coba kata kunci lain.",
                                            icon = Icons.Rounded.Search,
                                            compact = true
                                        )
                                    }
                                } else {
                                    items(sortedAccounts, key = { it.id }) { account ->
                                        val isSelected = account.id == draftAccountId
                                        val alpha = if (account.isActive) 1f else 0.6f
                                        FilterOptionRow(
                                            isSelected = isSelected,
                                            onClick = {
                                                draftAccountId = account.id
                                                step = FilterStep.Main
                                            }
                                        ) {
                                            CategoryBadgeIcon(
                                                iconKey = account.iconKey,
                                                colorHex = account.colorHex,
                                                sizeDp = 38,
                                                alpha = alpha
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = account.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (!account.isActive) {
                                                        StatusPill(
                                                            text = "Nonaktif",
                                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = account.type.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (isSelected) {
                                                Spacer(Modifier.width(8.dp))
                                                FilterCheckMark()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is FilterStep.Category -> {
                        val effectiveCategoryType = when (draftType) {
                            TransactionType.INCOME -> CategoryType.INCOME
                            TransactionType.EXPENSE -> CategoryType.EXPENSE
                            else -> categoryTab
                        }
                        val expenseCount = remember(uiState.categories) {
                            uiState.categories.count { it.type == CategoryType.EXPENSE }
                        }
                        val incomeCount = remember(uiState.categories) {
                            uiState.categories.count { it.type == CategoryType.INCOME }
                        }

                        val filteredCategories = remember(
                            uiState.categories,
                            subcategoriesByCategory,
                            effectiveCategoryType,
                            categoryQuery
                        ) {
                            val q = categoryQuery.trim().lowercase()
                            uiState.categories
                                .filter { it.type == effectiveCategoryType }
                                .filter { cat ->
                                    if (q.isEmpty()) return@filter true
                                    if (cat.name.lowercase().contains(q)) return@filter true
                                    subcategoriesByCategory[cat.id].orEmpty().any { it.name.lowercase().contains(q) }
                                }
                                .sortedWith(compareByDescending<Category> { it.isActive }.thenBy { it.name.lowercase() })
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            SheetStepHeader(
                                title = "Pilih Kategori",
                                onBack = { step = FilterStep.Main }
                            )

                            SearchPillBar(
                                query = categoryQuery,
                                onQueryChange = { categoryQuery = it },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )

                            if (draftType == null) {
                                PillSegmentedSelector(
                                    options = listOf(CategoryType.EXPENSE, CategoryType.INCOME),
                                    selected = effectiveCategoryType,
                                    labelProvider = { type ->
                                        if (type == CategoryType.EXPENSE) {
                                            "Pengeluaran ($expenseCount)"
                                        } else {
                                            "Pemasukan ($incomeCount)"
                                        }
                                    },
                                    onSelect = { categoryTab = it },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 440.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (categoryQuery.isBlank()) {
                                    item(key = "all_categories") {
                                        FilterAllOptionRow(
                                            label = "Semua Kategori",
                                            icon = Icons.Rounded.Category,
                                            isSelected = draftCategoryId == null,
                                            onClick = {
                                                draftCategoryId = null
                                                draftSubcategoryId = null
                                                step = FilterStep.Main
                                            }
                                        )
                                    }
                                }

                                if (filteredCategories.isEmpty()) {
                                    item(key = "no_categories") {
                                        EmptyStateView(
                                            title = "Kategori tidak ditemukan",
                                            subtitle = "Coba kata kunci atau tab lain.",
                                            icon = Icons.Rounded.Search,
                                            compact = true
                                        )
                                    }
                                } else {
                                    items(filteredCategories, key = { it.id }) { cat ->
                                        val subs = subcategoriesByCategory[cat.id].orEmpty()
                                        val isSelected = cat.id == draftCategoryId
                                        val alpha = if (cat.isActive) 1f else 0.6f
                                        FilterOptionRow(
                                            isSelected = isSelected,
                                            onClick = {
                                                if (subs.isNotEmpty()) {
                                                    step = FilterStep.Subcategory(cat)
                                                } else {
                                                    draftCategoryId = cat.id
                                                    draftSubcategoryId = null
                                                    step = FilterStep.Main
                                                }
                                            }
                                        ) {
                                            CategoryBadgeIcon(
                                                iconKey = cat.iconKey,
                                                colorHex = cat.colorHex,
                                                sizeDp = 38,
                                                alpha = alpha
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = cat.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (!cat.isActive) {
                                                        StatusPill(
                                                            text = "Nonaktif",
                                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                if (subs.isNotEmpty()) {
                                                    Text(
                                                        text = "${subs.size} subkategori",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            if (subs.isNotEmpty()) {
                                                if (isSelected) {
                                                    FilterCheckMark()
                                                    Spacer(Modifier.width(6.dp))
                                                }
                                                Icon(
                                                    imageVector = Icons.Rounded.ChevronRight,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            } else if (isSelected) {
                                                FilterCheckMark()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is FilterStep.Subcategory -> {
                        val parent = currentStep.category
                        val subs = subcategoriesByCategory[parent.id].orEmpty()

                        Column(modifier = Modifier.fillMaxWidth()) {
                            SheetStepHeader(
                                title = parent.name,
                                onBack = { step = FilterStep.Category }
                            )

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 440.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                item(key = "all_in_${parent.id}") {
                                    val isAllSelected = draftCategoryId == parent.id && draftSubcategoryId == null
                                    FilterOptionRow(
                                        isSelected = isAllSelected,
                                        onClick = {
                                            draftCategoryId = parent.id
                                            draftSubcategoryId = null
                                            step = FilterStep.Main
                                        }
                                    ) {
                                        CategoryBadgeIcon(
                                            iconKey = parent.iconKey,
                                            colorHex = parent.colorHex,
                                            sizeDp = 38
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = "Semua di ${parent.name}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isAllSelected) {
                                            FilterCheckMark()
                                        }
                                    }
                                }

                                items(subs, key = { it.id }) { sub ->
                                    val isSelected = draftCategoryId == parent.id && draftSubcategoryId == sub.id
                                    val alpha = if (sub.isActive) 1f else 0.6f
                                    FilterOptionRow(
                                        isSelected = isSelected,
                                        onClick = {
                                            draftCategoryId = parent.id
                                            draftSubcategoryId = sub.id
                                            step = FilterStep.Main
                                        }
                                    ) {
                                        Box(
                                            modifier = Modifier.size(38.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.SubdirectoryArrowRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = sub.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!sub.isActive) {
                                                StatusPill(
                                                    text = "Nonaktif",
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (isSelected) {
                                            Spacer(Modifier.width(8.dp))
                                            FilterCheckMark()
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
}

@Composable
private fun SheetStepHeader(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Kembali"
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FilterOptionRow(
    isSelected: Boolean,
    onClick: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        } else {
            Color.Transparent
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
private fun FilterAllOptionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    FilterOptionRow(isSelected = isSelected, onClick = onClick) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(HubMoneyTokens.BadgeRadius))
                .background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (isSelected) {
            FilterCheckMark()
        }
    }
}

@Composable
private fun FilterCheckMark() {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = "Terpilih",
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(14.dp)
        )
    }
}
