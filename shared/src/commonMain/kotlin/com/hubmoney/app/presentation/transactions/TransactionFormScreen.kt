package com.hubmoney.app.presentation.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.core.ui.ConfirmDialog
import com.hubmoney.app.core.ui.EyebrowSectionLabel
import com.hubmoney.app.core.ui.HeroAmountInput
import com.hubmoney.app.core.ui.IdrAmountTextField
import com.hubmoney.app.core.ui.PillSegmentedSelector
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionType
import com.hubmoney.app.domain.usecase.CategoryFilterHelper
import com.hubmoney.app.domain.model.TransactionBookmark
import com.hubmoney.app.presentation.bookmarks.BookmarkPickerBottomSheet
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private enum class ActivePickerSheet {
    FROM_ACCOUNT,
    TO_ACCOUNT,
    CATEGORY,
    BOOKMARK
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormScreen(
    existing: Transaction?,
    uiState: TransactionsUiState,
    messages: SharedFlow<String>,
    onBack: () -> Unit,
    onSave: (
        previous: Transaction?,
        type: TransactionType,
        amountMinor: Long,
        feeMinor: Long,
        accountId: String,
        toAccountId: String?,
        categoryId: String?,
        subcategoryId: String?,
        note: String,
        occurredAtEpochMs: Long
    ) -> Unit,
    onDelete: (Transaction) -> Unit,
    initialType: TransactionType? = null,
    initialBookmark: TransactionBookmark? = null,
    bookmarks: List<TransactionBookmark> = emptyList(),
    onSaveBookmark: (
        title: String,
        type: TransactionType,
        amountMinor: Long,
        feeMinor: Long,
        accountId: String,
        toAccountId: String?,
        categoryId: String?,
        subcategoryId: String?,
        note: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onBookmarkUsed: (String) -> Unit = {},
    bookmarkMessages: SharedFlow<String>? = null,
    initialDateEpochMs: Long? = null
) {
    val semantic = HubMoneyTheme.semantic
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(messages) {
        messages.collect { snackbarHostState.showSnackbar(it) }
    }
    LaunchedEffect(bookmarkMessages) {
        bookmarkMessages?.collect { snackbarHostState.showSnackbar(it) }
    }

    var type by remember(existing, initialType, initialBookmark) {
        mutableStateOf(existing?.type ?: initialBookmark?.type ?: initialType ?: TransactionType.EXPENSE)
    }
    var amountDigits by remember(existing, initialBookmark) {
        mutableStateOf((existing?.amountMinor ?: initialBookmark?.amountMinor)?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var feeDigits by remember(existing, initialBookmark) {
        mutableStateOf((existing?.feeMinor ?: initialBookmark?.feeMinor)?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var accountId by remember(existing, initialBookmark, uiState.accounts) {
        mutableStateOf(
            existing?.accountId
                ?: initialBookmark?.accountId?.takeIf { id -> uiState.accounts.any { it.id == id } }
                ?: uiState.accounts.firstOrNull { it.isActive }?.id
                ?: uiState.accounts.firstOrNull()?.id.orEmpty()
        )
    }
    var toAccountId by remember(existing, initialBookmark, uiState.accounts) {
        mutableStateOf(existing?.toAccountId ?: initialBookmark?.toAccountId)
    }
    var categoryId by remember(existing, initialBookmark) {
        mutableStateOf(existing?.categoryId ?: initialBookmark?.categoryId)
    }
    var subcategoryId by remember(existing, initialBookmark) {
        mutableStateOf(existing?.subcategoryId ?: initialBookmark?.subcategoryId)
    }
    var note by remember(existing, initialBookmark) {
        mutableStateOf(existing?.note ?: initialBookmark?.note.orEmpty())
    }
    var occurredAtEpochMs by remember(existing, initialDateEpochMs) {
        mutableStateOf(existing?.occurredAtEpochMs ?: initialDateEpochMs ?: currentEpochMs())
    }

    var activeSheet by remember { mutableStateOf<ActivePickerSheet?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showSaveBookmarkDialog by remember { mutableStateOf(false) }

    val availableAccounts = remember(uiState.accounts, existing) {
        uiState.accounts.filter {
            it.isActive || it.id == existing?.accountId || it.id == existing?.toAccountId
        }
    }

    val targetCategoryType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
    val availableCategories = remember(uiState.categories, targetCategoryType, existing) {
        CategoryFilterHelper.pickerCategories(
            categories = uiState.categories,
            type = targetCategoryType,
            currentlySelectedCategoryId = existing?.categoryId
        )
    }

    LaunchedEffect(type, availableCategories) {
        if (type != TransactionType.TRANSFER && categoryId == null && availableCategories.isNotEmpty()) {
            categoryId = availableCategories.first().id
        }
    }

    val selectedAccount = remember(uiState.accounts, accountId) {
        uiState.accounts.firstOrNull { it.id == accountId }
    }
    val selectedToAccount = remember(uiState.accounts, toAccountId) {
        toAccountId?.let { id -> uiState.accounts.firstOrNull { it.id == id } }
    }
    val selectedCategory = remember(uiState.categories, categoryId) {
        categoryId?.let { id -> uiState.categories.firstOrNull { it.id == id } }
    }
    val selectedSubcategory = remember(uiState.subcategories, subcategoryId) {
        subcategoryId?.let { id -> uiState.subcategories.firstOrNull { it.id == id } }
    }

    val parsedAmount = IdrFormatter.parse(amountDigits) ?: 0L
    val parsedFee = if (type == TransactionType.TRANSFER) IdrFormatter.parse(feeDigits) ?: 0L else 0L
    val accentColor = when (type) {
        TransactionType.EXPENSE -> semantic.expense
        TransactionType.INCOME -> semantic.income
        TransactionType.TRANSFER -> semantic.transfer
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = hubMoneyTopBarColors(),
                title = {
                    Text(
                        text = if (existing == null) "Catat Transaksi" else "Edit Transaksi",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    IconButton(onClick = { showSaveBookmarkDialog = true }) {
                        Icon(
                            Icons.Rounded.BookmarkBorder,
                            contentDescription = "Simpan sebagai bookmark",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (existing != null) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus transaksi",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = semantic.borderSubtle
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Button(
                            enabled = !uiState.isSaving,
                            onClick = {
                                onSave(
                                    existing,
                                    type,
                                    parsedAmount,
                                    parsedFee,
                                    accountId,
                                    toAccountId,
                                    categoryId,
                                    subcategoryId,
                                    note,
                                    occurredAtEpochMs
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text(
                                text = when {
                                    uiState.isSaving -> "Menyimpan..."
                                    existing == null -> "Simpan Transaksi"
                                    else -> "Simpan Perubahan"
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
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

            if (existing == null && bookmarks.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(HubMoneyTokens.PillRadius),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.Start)
                        .clickable { activeSheet = ActivePickerSheet.BOOKMARK }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Gunakan Bookmark (${bookmarks.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            HeroAmountInput(
                rawDigits = amountDigits,
                onRawDigitsChange = { amountDigits = it },
                accentColor = accentColor,
                label = "Nominal ${type.label}"
            )

            // Detail Transaksi (Selector Rows -> Bottom Sheet)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EyebrowSectionLabel("Detail Transaksi")
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    if (type == TransactionType.TRANSFER) {
                        PickerSelectorRow(
                            label = "Dari Akun",
                            value = selectedAccount?.let {
                                if (it.isActive) it.name else "${it.name} (Nonaktif)"
                            } ?: "Pilih akun asal",
                            subtitle = selectedAccount?.let {
                                "Saldo ${IdrFormatter.format(it.currentBalanceMinor)}"
                            },
                            iconKey = selectedAccount?.iconKey,
                            colorHex = selectedAccount?.colorHex,
                            isPlaceholder = selectedAccount == null,
                            placeholderIcon = Icons.Rounded.AccountBalanceWallet,
                            onClick = { activeSheet = ActivePickerSheet.FROM_ACCOUNT }
                        )

                        TransferSwapDivider(
                            canSwap = selectedAccount != null && selectedToAccount != null,
                            onSwap = {
                                val target = toAccountId
                                if (target != null) {
                                    toAccountId = accountId
                                    accountId = target
                                }
                            }
                        )

                        PickerSelectorRow(
                            label = "Ke Akun",
                            value = selectedToAccount?.let {
                                if (it.isActive) it.name else "${it.name} (Nonaktif)"
                            } ?: "Pilih akun tujuan",
                            subtitle = selectedToAccount?.let {
                                "Saldo ${IdrFormatter.format(it.currentBalanceMinor)}"
                            },
                            iconKey = selectedToAccount?.iconKey,
                            colorHex = selectedToAccount?.colorHex,
                            isPlaceholder = selectedToAccount == null,
                            placeholderIcon = Icons.Rounded.AccountBalanceWallet,
                            onClick = { activeSheet = ActivePickerSheet.TO_ACCOUNT }
                        )
                    } else {
                        PickerSelectorRow(
                            label = "Akun",
                            value = selectedAccount?.let {
                                if (it.isActive) it.name else "${it.name} (Nonaktif)"
                            } ?: "Pilih akun",
                            subtitle = selectedAccount?.let {
                                "Saldo ${IdrFormatter.format(it.currentBalanceMinor)}"
                            },
                            iconKey = selectedAccount?.iconKey,
                            colorHex = selectedAccount?.colorHex,
                            isPlaceholder = selectedAccount == null,
                            placeholderIcon = Icons.Rounded.AccountBalanceWallet,
                            onClick = { activeSheet = ActivePickerSheet.FROM_ACCOUNT }
                        )

                        HorizontalDivider(
                            thickness = HubMoneyTokens.HairlineWidth,
                            color = semantic.borderSubtle,
                            modifier = Modifier.padding(start = 64.dp, end = 16.dp)
                        )

                        PickerSelectorRow(
                            label = "Kategori",
                            value = selectedCategory?.let {
                                if (it.isActive) it.name else "${it.name} (Nonaktif)"
                            } ?: "Pilih kategori",
                            subtitle = when {
                                selectedCategory == null -> "Ketuk untuk memilih kategori"
                                selectedSubcategory != null -> {
                                    if (selectedSubcategory.isActive) {
                                        selectedSubcategory.name
                                    } else {
                                        "${selectedSubcategory.name} (Nonaktif)"
                                    }
                                }
                                else -> null
                            },
                            iconKey = selectedCategory?.iconKey,
                            colorHex = selectedCategory?.colorHex,
                            isPlaceholder = selectedCategory == null,
                            onClick = { activeSheet = ActivePickerSheet.CATEGORY }
                        )
                    }
                }
            }

            if (type == TransactionType.TRANSFER) {
                IdrAmountTextField(
                    rawDigits = feeDigits,
                    onRawDigitsChange = { feeDigits = it },
                    label = "Biaya Admin (Opsional)",
                    supportingText = "Akan ikut memotong saldo akun pengirim."
                )

                if (parsedAmount > 0L) {
                    SurfaceSectionCard(
                        containerColor = semantic.feeContainer,
                        borderColor = semantic.fee.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TransferBreakdownRow(
                                label = "Diterima akun tujuan",
                                value = IdrFormatter.format(parsedAmount),
                                valueColor = MaterialTheme.colorScheme.onSurface
                            )
                            if (parsedFee > 0L) {
                                TransferBreakdownRow(
                                    label = "Biaya admin",
                                    value = IdrFormatter.format(parsedFee),
                                    valueColor = semantic.fee
                                )
                            }
                            HorizontalDivider(
                                thickness = HubMoneyTokens.HairlineWidth,
                                color = semantic.fee.copy(alpha = 0.25f)
                            )
                            TransferBreakdownRow(
                                label = "Total terpotong",
                                value = IdrFormatter.format(parsedAmount + parsedFee),
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                bold = true
                            )
                        }
                    }
                }
            }

            // Grouped Date, Time & Note Card
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EyebrowSectionLabel("Waktu & Catatan")
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showDatePicker = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = DateTimeFormatter.formatDateShort(occurredAtEpochMs),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(HubMoneyTokens.HairlineWidth)
                                .fillMaxHeight()
                                .background(semantic.borderSubtle)
                        )
                        Row(
                            modifier = Modifier
                                .weight(0.75f)
                                .clickable { showTimePicker = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = DateTimeFormatter.formatTime(occurredAtEpochMs),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold).tabular(),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = HubMoneyTokens.HairlineWidth,
                        color = semantic.borderSubtle
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (note.isEmpty()) {
                                Text(
                                    text = "Tambahkan catatan (opsional)...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                            BasicTextField(
                                value = note,
                                onValueChange = { note = it },
                                maxLines = 3,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    when (activeSheet) {
        ActivePickerSheet.FROM_ACCOUNT -> {
            AccountPickerBottomSheet(
                title = if (type == TransactionType.TRANSFER) "Pilih Akun Asal" else "Pilih Akun",
                accounts = availableAccounts,
                selectedAccountId = accountId,
                onSelect = { acc ->
                    accountId = acc.id
                    if (toAccountId == acc.id) toAccountId = null
                    activeSheet = null
                },
                onDismiss = { activeSheet = null }
            )
        }
        ActivePickerSheet.TO_ACCOUNT -> {
            AccountPickerBottomSheet(
                title = "Pilih Akun Tujuan",
                accounts = availableAccounts.filter { it.id != accountId },
                selectedAccountId = toAccountId,
                onSelect = { acc ->
                    toAccountId = acc.id
                    activeSheet = null
                },
                onDismiss = { activeSheet = null }
            )
        }
        ActivePickerSheet.CATEGORY -> {
            CategoryPickerBottomSheet(
                title = "Pilih Kategori ${type.label}",
                categories = availableCategories,
                selectedCategoryId = categoryId,
                selectedSubcategoryId = subcategoryId,
                subcategoriesFor = { catId ->
                    CategoryFilterHelper.pickerSubcategories(
                        categories = uiState.categories,
                        subcategories = uiState.subcategories,
                        categoryId = catId,
                        currentlySelectedSubcategoryId = existing?.subcategoryId
                    )
                },
                onSelect = { cat, sub ->
                    categoryId = cat.id
                    subcategoryId = sub?.id
                    activeSheet = null
                },
                onDismiss = { activeSheet = null }
            )
        }
        ActivePickerSheet.BOOKMARK -> {
            val accMap = remember(uiState.accounts) { uiState.accounts.associateBy { it.id } }
            val catMap = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
            BookmarkPickerBottomSheet(
                bookmarks = bookmarks,
                accountsById = accMap,
                categoriesById = catMap,
                onSelect = { bm ->
                    type = bm.type
                    amountDigits = bm.amountMinor.takeIf { it > 0L }?.toString().orEmpty()
                    feeDigits = bm.feeMinor.takeIf { it > 0L }?.toString().orEmpty()
                    if (uiState.accounts.any { it.id == bm.accountId }) accountId = bm.accountId
                    toAccountId = bm.toAccountId
                    categoryId = bm.categoryId
                    subcategoryId = bm.subcategoryId
                    note = bm.note
                    activeSheet = null
                    onBookmarkUsed(bm.id)
                },
                onDismiss = { activeSheet = null }
            )
        }
        null -> Unit
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = occurredAtEpochMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selectedMillis = datePickerState.selectedDateMillis
                    if (selectedMillis != null) {
                        val oldDt = DateTimeFormatter.toLocalDateTime(occurredAtEpochMs)
                        val pickedDate = Instant.fromEpochMilliseconds(selectedMillis)
                            .toLocalDateTime(TimeZone.UTC).date
                        occurredAtEpochMs = DateTimeFormatter.toEpochMs(
                            LocalDateTime(
                                pickedDate.year,
                                pickedDate.month,
                                pickedDate.day,
                                oldDt.hour,
                                oldDt.minute
                            )
                        )
                    }
                    showDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val dt = DateTimeFormatter.toLocalDateTime(occurredAtEpochMs)
        val timePickerState = rememberTimePickerState(
            initialHour = dt.hour,
            initialMinute = dt.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Pilih Waktu") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(onClick = {
                    occurredAtEpochMs = DateTimeFormatter.toEpochMs(
                        LocalDateTime(dt.year, dt.month, dt.day, timePickerState.hour, timePickerState.minute)
                    )
                    showTimePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Batal") }
            }
        )
    }

    if (showDeleteConfirm && existing != null) {
        ConfirmDialog(
            title = "Hapus Transaksi?",
            message = "Saldo akun terkait akan otomatis disesuaikan kembali.",
            confirmLabel = "Hapus",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDelete(existing)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showSaveBookmarkDialog) {
        val suggestedTitle = note.trim().ifBlank {
            selectedSubcategory?.name ?: selectedCategory?.name ?: type.label
        }
        var bookmarkTitle by remember { mutableStateOf(suggestedTitle) }
        AlertDialog(
            onDismissRequest = { showSaveBookmarkDialog = false },
            title = { Text("Simpan sebagai Bookmark") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Simpan detail transaksi ini sebagai template agar cepat dipakai lagi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = bookmarkTitle,
                        onValueChange = { bookmarkTitle = it },
                        label = { Text("Nama Template") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveBookmark(
                            bookmarkTitle,
                            type,
                            parsedAmount,
                            parsedFee,
                            accountId,
                            toAccountId,
                            categoryId,
                            subcategoryId,
                            note
                        )
                        showSaveBookmarkDialog = false
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveBookmarkDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun TransferBreakdownRow(
    label: String,
    value: String,
    valueColor: Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold) else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)).tabular(),
            color = valueColor
        )
    }
}
