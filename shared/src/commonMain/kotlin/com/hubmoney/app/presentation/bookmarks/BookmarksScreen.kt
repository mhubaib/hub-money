package com.hubmoney.app.presentation.bookmarks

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.core.ui.CategoryBadgeIcon
import com.hubmoney.app.core.ui.ConfirmDialog
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.IdrAmountTextField
import com.hubmoney.app.core.ui.LoadingScreen
import com.hubmoney.app.core.ui.PillSegmentedSelector
import com.hubmoney.app.core.ui.StatusPill
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.TransactionBookmark
import com.hubmoney.app.domain.model.TransactionType
import com.hubmoney.app.domain.usecase.CategoryFilterHelper
import com.hubmoney.app.presentation.transactions.AccountPickerBottomSheet
import com.hubmoney.app.presentation.transactions.CategoryPickerBottomSheet
import com.hubmoney.app.presentation.transactions.PickerSelectorRow
import kotlinx.coroutines.flow.SharedFlow

private enum class BookmarkTypeFilter(val label: String, val type: TransactionType?) {
    ALL("Semua", null),
    EXPENSE("Keluar", TransactionType.EXPENSE),
    INCOME("Masuk", TransactionType.INCOME),
    TRANSFER("Transfer", TransactionType.TRANSFER)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    uiState: BookmarksUiState,
    messages: SharedFlow<String>,
    onBack: () -> Unit,
    onSelectType: (TransactionType?) -> Unit,
    onUseBookmark: (TransactionBookmark) -> Unit,
    onSaveBookmark: (
        existing: TransactionBookmark?,
        title: String,
        type: TransactionType,
        amountMinor: Long,
        feeMinor: Long,
        accountId: String,
        toAccountId: String?,
        categoryId: String?,
        subcategoryId: String?,
        note: String,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteBookmark: (TransactionBookmark) -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val snackbarHostState = remember { SnackbarHostState() }
    var editingBookmark by remember { mutableStateOf<TransactionBookmark?>(null) }
    var showFormSheet by remember { mutableStateOf(false) }
    var deletingBookmark by remember { mutableStateOf<TransactionBookmark?>(null) }

    LaunchedEffect(messages) {
        messages.collect { snackbarHostState.showSnackbar(it) }
    }

    val accountsById = remember(uiState.accounts) { uiState.accounts.associateBy { it.id } }
    val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
    val subcategoriesById = remember(uiState.subcategories) { uiState.subcategories.associateBy { it.id } }
    val displayed = uiState.filteredBookmarks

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
                        text = "Bookmark Transaksi",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )
        },
        floatingActionButton = {
            if (!uiState.isLoading) {
                FloatingActionButton(
                    onClick = {
                        editingBookmark = null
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
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah bookmark")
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
            PillSegmentedSelector(
                options = BookmarkTypeFilter.entries,
                selected = BookmarkTypeFilter.entries.firstOrNull { it.type == uiState.selectedType }
                    ?: BookmarkTypeFilter.ALL,
                labelProvider = { it.label },
                onSelect = { onSelectType(it.type) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (displayed.isEmpty()) {
                    item(key = "empty") {
                        SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                            EmptyStateView(
                                title = "Belum ada bookmark",
                                subtitle = "Simpan transaksi rutin seperti kopi, listrik, atau transfer bulanan agar lebih cepat dicatat.",
                                icon = Icons.Rounded.Bookmark,
                                compact = true,
                                actionLabel = "Tambah Bookmark",
                                onAction = {
                                    editingBookmark = null
                                    showFormSheet = true
                                }
                            )
                        }
                    }
                } else {
                    item(key = "hint") {
                        Text(
                            text = "Ketuk template untuk langsung mengisi form transaksi baru.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    item(key = "list") {
                        SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                            displayed.forEachIndexed { idx, bm ->
                                BookmarkRow(
                                    bookmark = bm,
                                    accountsById = accountsById,
                                    categoriesById = categoriesById,
                                    subcategoriesById = subcategoriesById,
                                    onUse = { onUseBookmark(bm) },
                                    onEdit = {
                                        editingBookmark = bm
                                        showFormSheet = true
                                    },
                                    onDelete = { deletingBookmark = bm }
                                )
                                if (idx < displayed.lastIndex) {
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

    if (showFormSheet) {
        BookmarkFormBottomSheet(
            existing = editingBookmark,
            accounts = uiState.accounts,
            categories = uiState.categories,
            subcategories = uiState.subcategories,
            isSaving = uiState.isSaving,
            onDismiss = { showFormSheet = false },
            onSave = { title, type, amount, fee, accId, toAccId, catId, subId, note ->
                onSaveBookmark(
                    editingBookmark,
                    title,
                    type,
                    amount,
                    fee,
                    accId,
                    toAccId,
                    catId,
                    subId,
                    note
                ) { showFormSheet = false }
            }
        )
    }

    deletingBookmark?.let { bm ->
        ConfirmDialog(
            title = "Hapus Bookmark?",
            message = "Template '${bm.title}' akan dihapus permanen. Transaksi lama yang dibuat darinya tidak terpengaruh.",
            confirmLabel = "Hapus",
            isDestructive = true,
            onConfirm = {
                deletingBookmark = null
                onDeleteBookmark(bm)
            },
            onDismiss = { deletingBookmark = null }
        )
    }
}

@Composable
private fun BookmarkRow(
    bookmark: TransactionBookmark,
    accountsById: Map<String, Account>,
    categoriesById: Map<String, Category>,
    subcategoriesById: Map<String, Subcategory>,
    onUse: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val account = accountsById[bookmark.accountId]
    val toAccount = bookmark.toAccountId?.let { accountsById[it] }
    val category = bookmark.categoryId?.let { categoriesById[it] }
    val subcategory = bookmark.subcategoryId?.let { subcategoriesById[it] }
    var menuExpanded by remember { mutableStateOf(false) }

    val subtitle = when (bookmark.type) {
        TransactionType.TRANSFER -> {
            "${account?.name ?: "Akun"} → ${toAccount?.name ?: "Akun tujuan"}"
        }
        TransactionType.INCOME, TransactionType.EXPENSE -> buildString {
            append(category?.name ?: bookmark.type.label)
            if (subcategory != null) {
                append(" • ")
                append(subcategory.name)
            }
            if (account != null) {
                append(" • ")
                append(account.name)
            }
        }
    }

    val (amountColor, amountText) = when (bookmark.type) {
        TransactionType.INCOME -> semantic.income to IdrFormatter.format(bookmark.amountMinor, showSign = true)
        TransactionType.EXPENSE -> semantic.expense to IdrFormatter.format(-bookmark.amountMinor)
        TransactionType.TRANSFER -> semantic.transfer to IdrFormatter.format(bookmark.amountMinor)
    }

    val iconKey = if (bookmark.type == TransactionType.TRANSFER) "payments" else category?.iconKey ?: "bookmark"
    val colorHex = if (bookmark.type == TransactionType.TRANSFER) "#2563EB" else category?.colorHex ?: "#0F766E"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onUse)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryBadgeIcon(iconKey = iconKey, colorHex = colorHex, sizeDp = 40)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = bookmark.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (bookmark.useCount > 0) {
                    StatusPill(
                        text = "${bookmark.useCount}×",
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (bookmark.note.isNotBlank()) {
                Text(
                    text = bookmark.note,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold).tabular(),
                color = amountColor,
                maxLines = 1
            )
            if (bookmark.type == TransactionType.TRANSFER && bookmark.feeMinor > 0L) {
                Text(
                    text = "Admin ${IdrFormatter.format(bookmark.feeMinor)}",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = semantic.fee
                )
            }
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Menu bookmark ${bookmark.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Gunakan") },
                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onUse()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Edit") },
                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onEdit()
                    }
                )
                HorizontalDivider(
                    thickness = HubMoneyTokens.HairlineWidth,
                    color = semantic.borderSubtle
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarkPickerBottomSheet(
    bookmarks: List<TransactionBookmark>,
    accountsById: Map<String, Account>,
    categoriesById: Map<String, Category>,
    onSelect: (TransactionBookmark) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = HubMoneyTheme.semantic
    val sorted = remember(bookmarks) { sortBookmarks(bookmarks) }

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
                text = "Gunakan Bookmark",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(6.dp))
            if (sorted.isEmpty()) {
                EmptyStateView(
                    title = "Belum ada bookmark",
                    subtitle = "Simpan transaksi rutin terlebih dahulu agar muncul di sini.",
                    icon = Icons.Rounded.Bookmark,
                    compact = true
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(sorted, key = { it.id }) { bm ->
                        val cat = bm.categoryId?.let { categoriesById[it] }
                        val acc = accountsById[bm.accountId]
                        val iconKey = if (bm.type == TransactionType.TRANSFER) "payments" else cat?.iconKey ?: "bookmark"
                        val colorHex = if (bm.type == TransactionType.TRANSFER) "#2563EB" else cat?.colorHex ?: "#0F766E"
                        val amountColor = when (bm.type) {
                            TransactionType.INCOME -> semantic.income
                            TransactionType.EXPENSE -> semantic.expense
                            TransactionType.TRANSFER -> semantic.transfer
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelect(bm) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryBadgeIcon(iconKey = iconKey, colorHex = colorHex, sizeDp = 38)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bm.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = acc?.name ?: bm.type.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = IdrFormatter.format(bm.amountMinor),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold).tabular(),
                                    color = amountColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class BookmarkPickerTarget {
    FROM_ACCOUNT,
    TO_ACCOUNT,
    CATEGORY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookmarkFormBottomSheet(
    existing: TransactionBookmark?,
    accounts: List<Account>,
    categories: List<Category>,
    subcategories: List<Subcategory>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        type: TransactionType,
        amountMinor: Long,
        feeMinor: Long,
        accountId: String,
        toAccountId: String?,
        categoryId: String?,
        subcategoryId: String?,
        note: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = HubMoneyTheme.semantic

    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var type by remember { mutableStateOf(existing?.type ?: TransactionType.EXPENSE) }
    var amountDigits by remember { mutableStateOf(existing?.amountMinor?.takeIf { it > 0L }?.toString().orEmpty()) }
    var feeDigits by remember { mutableStateOf(existing?.feeMinor?.takeIf { it > 0L }?.toString().orEmpty()) }
    var accountId by remember {
        mutableStateOf(
            existing?.accountId
                ?: accounts.firstOrNull { it.isActive }?.id
                ?: accounts.firstOrNull()?.id.orEmpty()
        )
    }
    var toAccountId by remember { mutableStateOf(existing?.toAccountId) }
    var categoryId by remember { mutableStateOf(existing?.categoryId) }
    var subcategoryId by remember { mutableStateOf(existing?.subcategoryId) }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var pickerTarget by remember { mutableStateOf<BookmarkPickerTarget?>(null) }

    val availableAccounts = remember(accounts, existing) {
        accounts.filter { it.isActive || it.id == existing?.accountId || it.id == existing?.toAccountId }
    }
    val targetCatType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    val availableCategories = remember(categories, targetCatType, existing) {
        CategoryFilterHelper.pickerCategories(categories, targetCatType, existing?.categoryId)
    }

    val selectedAccount = accounts.find { it.id == accountId }
    val selectedToAccount = toAccountId?.let { id -> accounts.find { it.id == id } }
    val selectedCategory = categoryId?.let { id -> categories.find { it.id == id } }
    val selectedSubcategory = subcategoryId?.let { id -> subcategories.find { it.id == id } }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) "Tambah Bookmark" else "Edit Bookmark",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Nama Template (mis. Kopi Pagi, WiFi)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            PillSegmentedSelector(
                options = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER),
                selected = type,
                labelProvider = { it.label },
                onSelect = { opt ->
                    if (type != opt) {
                        type = opt
                        categoryId = null
                        subcategoryId = null
                        if (opt != TransactionType.TRANSFER) {
                            toAccountId = null
                            feeDigits = ""
                        }
                    }
                }
            )

            IdrAmountTextField(
                rawDigits = amountDigits,
                onRawDigitsChange = { amountDigits = it },
                label = "Nominal (IDR)"
            )

            if (type == TransactionType.TRANSFER) {
                IdrAmountTextField(
                    rawDigits = feeDigits,
                    onRawDigitsChange = { feeDigits = it },
                    label = "Biaya Admin (Opsional)"
                )
            }

            SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                PickerSelectorRow(
                    label = if (type == TransactionType.TRANSFER) "Dari Akun" else "Akun",
                    value = selectedAccount?.name ?: "Pilih Akun",
                    iconKey = selectedAccount?.iconKey,
                    colorHex = selectedAccount?.colorHex,
                    isPlaceholder = selectedAccount == null,
                    placeholderIcon = Icons.Rounded.AccountBalanceWallet,
                    onClick = { pickerTarget = BookmarkPickerTarget.FROM_ACCOUNT }
                )
                HorizontalDivider(
                    thickness = HubMoneyTokens.HairlineWidth,
                    color = semantic.borderSubtle,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
                if (type == TransactionType.TRANSFER) {
                    PickerSelectorRow(
                        label = "Ke Akun",
                        value = selectedToAccount?.name ?: "Pilih Akun Tujuan",
                        iconKey = selectedToAccount?.iconKey,
                        colorHex = selectedToAccount?.colorHex,
                        isPlaceholder = selectedToAccount == null,
                        placeholderIcon = Icons.Rounded.AccountBalanceWallet,
                        onClick = { pickerTarget = BookmarkPickerTarget.TO_ACCOUNT }
                    )
                } else {
                    val catValue = when {
                        selectedCategory == null -> "Pilih Kategori"
                        selectedSubcategory != null -> "${selectedCategory.name} • ${selectedSubcategory.name}"
                        else -> selectedCategory.name
                    }
                    PickerSelectorRow(
                        label = "Kategori",
                        value = catValue,
                        iconKey = selectedCategory?.iconKey,
                        colorHex = selectedCategory?.colorHex,
                        isPlaceholder = selectedCategory == null,
                        placeholderIcon = Icons.Rounded.Category,
                        onClick = { pickerTarget = BookmarkPickerTarget.CATEGORY }
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Catatan (Opsional)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp),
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
                    onClick = {
                        onSave(
                            title,
                            type,
                            IdrFormatter.parse(amountDigits) ?: 0L,
                            if (type == TransactionType.TRANSFER) IdrFormatter.parse(feeDigits) ?: 0L else 0L,
                            accountId,
                            toAccountId,
                            categoryId,
                            subcategoryId,
                            note
                        )
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text(if (isSaving) "Menyimpan..." else "Simpan")
                }
            }
        }
    }

    when (pickerTarget) {
        BookmarkPickerTarget.FROM_ACCOUNT -> {
            AccountPickerBottomSheet(
                title = if (type == TransactionType.TRANSFER) "Pilih Akun Asal" else "Pilih Akun",
                accounts = availableAccounts,
                selectedAccountId = accountId,
                onSelect = { acc ->
                    accountId = acc.id
                    pickerTarget = null
                },
                onDismiss = { pickerTarget = null }
            )
        }
        BookmarkPickerTarget.TO_ACCOUNT -> {
            AccountPickerBottomSheet(
                title = "Pilih Akun Tujuan",
                accounts = availableAccounts.filter { it.id != accountId },
                selectedAccountId = toAccountId,
                onSelect = { acc ->
                    toAccountId = acc.id
                    pickerTarget = null
                },
                onDismiss = { pickerTarget = null }
            )
        }
        BookmarkPickerTarget.CATEGORY -> {
            CategoryPickerBottomSheet(
                title = "Pilih Kategori ${targetCatType.label}",
                categories = availableCategories,
                selectedCategoryId = categoryId,
                selectedSubcategoryId = subcategoryId,
                subcategoriesFor = { catId ->
                    CategoryFilterHelper.pickerSubcategories(
                        categories = categories,
                        subcategories = subcategories,
                        categoryId = catId,
                        currentlySelectedSubcategoryId = existing?.subcategoryId
                    )
                },
                onSelect = { cat, sub ->
                    categoryId = cat.id
                    subcategoryId = sub?.id
                    pickerTarget = null
                },
                onDismiss = { pickerTarget = null }
            )
        }
        null -> Unit
    }
}
