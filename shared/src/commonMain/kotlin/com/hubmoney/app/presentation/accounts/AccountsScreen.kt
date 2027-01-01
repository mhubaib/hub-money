package com.hubmoney.app.presentation.accounts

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ToggleOff
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.hubmoney.app.core.ui.CategoryBadgeIcon
import com.hubmoney.app.core.ui.ColorPickerRow
import com.hubmoney.app.core.ui.ConfirmDialog
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.EyebrowSectionLabel
import com.hubmoney.app.core.ui.IconCatalog
import com.hubmoney.app.core.ui.IconPickerGrid
import com.hubmoney.app.core.ui.IdrAmountTextField
import com.hubmoney.app.core.ui.LoadingScreen
import com.hubmoney.app.core.ui.MoneyDisplayText
import com.hubmoney.app.core.ui.StatusPill
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.hubMoneyTopBarColors
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.AccountType
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    uiState: AccountsUiState,
    messages: SharedFlow<String>,
    onToggleShowInactive: () -> Unit,
    onSaveAccount: (
        existing: Account?,
        name: String,
        type: AccountType,
        initialBalanceMinor: Long,
        iconKey: String,
        colorHex: String,
        isActive: Boolean,
        onSaved: () -> Unit
    ) -> Unit,
    onToggleAccountActive: (Account) -> Unit,
    onDeleteAccount: (Account) -> Unit,
    hideBalance: Boolean = false,
    onToggleHideBalance: () -> Unit = {},
    onOpenAssetGrowth: (() -> Unit)? = null
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var deletingAccount by remember { mutableStateOf<Account?>(null) }

    LaunchedEffect(messages) {
        messages.collect { snackbarHostState.showSnackbar(it) }
    }

    val displayedAccounts = if (uiState.showInactive) {
        uiState.accounts
    } else {
        uiState.accounts.filter { it.isActive }
    }

    val activeCount = uiState.accounts.count { it.isActive }
    val inactiveCount = uiState.accounts.count { !it.isActive }

    val groupedAccounts = remember(displayedAccounts) {
        AccountType.entries
            .mapNotNull { type ->
                val list = displayedAccounts.filter { it.type == type }
                if (list.isEmpty()) null else type to list
            }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = hubMoneyTopBarColors(),
                title = {
                    Text(
                        text = "Akun & Dompet",
                        style = MaterialTheme.typography.headlineMedium
                    )
                },
                actions = {
                    Row(
                        modifier = Modifier.padding(end = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onOpenAssetGrowth != null) {
                            Surface(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onOpenAssetGrowth),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(HubMoneyTokens.HairlineWidth, HubMoneyTheme.semantic.borderSubtle)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                                        contentDescription = "Grafik perkembangan aset",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(36.dp)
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
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(HubMoneyTokens.PillRadius),
                            color = if (uiState.showInactive) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                HubMoneyTokens.HairlineWidth,
                                if (uiState.showInactive) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    HubMoneyTheme.semantic.borderSubtle
                                }
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(HubMoneyTokens.PillRadius))
                                .clickable(onClick = onToggleShowInactive)
                        ) {
                            Text(
                                text = if (uiState.showInactive) "Semua" else "Aktif",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (uiState.showInactive) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (!uiState.isLoading) {
                FloatingActionButton(
                    onClick = {
                        editingAccount = null
                        showFormDialog = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 2.dp,
                        pressedElevation = 4.dp
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah akun")
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (uiState.isLoading) {
            LoadingScreen()
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact Balance Summary Header
            item {
                SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EyebrowSectionLabel("Total Saldo Aktif")
                            val totalColor = if (uiState.totalActiveBalanceMinor < 0L) {
                                HubMoneyTheme.semantic.expense
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                            MoneyDisplayText(
                                amountMinor = uiState.totalActiveBalanceMinor,
                                style = MaterialTheme.typography.headlineLarge,
                                color = totalColor,
                                prefixColor = totalColor.copy(alpha = 0.72f),
                                isHidden = hideBalance
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = "$activeCount aktif",
                                containerColor = HubMoneyTheme.semantic.incomeContainer,
                                contentColor = HubMoneyTheme.semantic.income
                            )
                            if (inactiveCount > 0) {
                                StatusPill(
                                    text = "$inactiveCount nonaktif",
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (displayedAccounts.isEmpty()) {
                item {
                    SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyStateView(
                            title = "Belum ada akun",
                            subtitle = "Tambahkan dompet tunai, rekening bank, atau e-wallet Anda.",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            compact = true,
                            actionLabel = "Tambah Akun",
                            onAction = {
                                editingAccount = null
                                showFormDialog = true
                            }
                        )
                    }
                }
            } else {
                groupedAccounts.forEach { (accountType, accountsInGroup) ->
                    val groupTotalMinor = accountsInGroup.sumOf { it.currentBalanceMinor }
                    item(key = "group_${accountType.name}") {
                        val groupTotalColor = if (groupTotalMinor < 0L) {
                            HubMoneyTheme.semantic.expense
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    EyebrowSectionLabel(accountType.label)
                                    StatusPill(
                                        text = "${accountsInGroup.size} akun",
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                MoneyDisplayText(
                                    amountMinor = groupTotalMinor,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = groupTotalColor,
                                    prefixColor = groupTotalColor.copy(alpha = 0.75f),
                                    isHidden = hideBalance
                                )
                            }

                            SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                                accountsInGroup.forEachIndexed { idx, account ->
                                    AccountItemRow(
                                        account = account,
                                        hideBalance = hideBalance,
                                        onEdit = {
                                            editingAccount = account
                                            showFormDialog = true
                                        },
                                        onToggleActive = { onToggleAccountActive(account) },
                                        onDelete = { deletingAccount = account }
                                    )
                                    if (idx < accountsInGroup.lastIndex) {
                                        HorizontalDivider(
                                            thickness = HubMoneyTokens.HairlineWidth,
                                            color = HubMoneyTheme.semantic.borderSubtle,
                                            modifier = Modifier.padding(start = 68.dp, end = 16.dp)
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

    if (showFormDialog) {
        AccountFormDialog(
            existing = editingAccount,
            isSaving = uiState.isSaving,
            onDismiss = { showFormDialog = false },
            onSave = { name, type, initialBalance, iconKey, colorHex, isActive ->
                onSaveAccount(
                    editingAccount,
                    name,
                    type,
                    initialBalance,
                    iconKey,
                    colorHex,
                    isActive
                ) { showFormDialog = false }
            }
        )
    }

    deletingAccount?.let { account ->
        ConfirmDialog(
            title = "Hapus Akun?",
            message = "Akun '${account.name}' akan dihapus permanen. Jika akun sudah memiliki transaksi, sebaiknya nonaktifkan saja.",
            confirmLabel = "Hapus",
            isDestructive = true,
            onConfirm = {
                deletingAccount = null
                onDeleteAccount(account)
            },
            onDismiss = { deletingAccount = null }
        )
    }
}

@Composable
private fun AccountItemRow(
    account: Account,
    hideBalance: Boolean,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    val alpha = if (account.isActive) 1f else 0.55f
    val amountColor = if (account.currentBalanceMinor < 0L) {
        HubMoneyTheme.semantic.expense.copy(alpha = alpha)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
    }
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
    ) {
        CategoryBadgeIcon(
            iconKey = account.iconKey,
            colorHex = account.colorHex,
            sizeDp = 42,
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
            Spacer(Modifier.height(1.dp))
            Text(
                text = account.type.label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
            )
        }
        Spacer(Modifier.width(8.dp))
        MoneyDisplayText(
            amountMinor = account.currentBalanceMinor,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = amountColor,
            prefixColor = amountColor.copy(alpha = 0.72f),
            isHidden = hideBalance
        )
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Menu akun ${account.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Edit Akun") },
                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onEdit()
                    }
                )
                DropdownMenuItem(
                    text = { Text(if (account.isActive) "Nonaktifkan" else "Aktifkan") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (account.isActive) Icons.Rounded.ToggleOff else Icons.Rounded.ToggleOn,
                            contentDescription = null
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onToggleActive()
                    }
                )
                HorizontalDivider(
                    thickness = HubMoneyTokens.HairlineWidth,
                    color = HubMoneyTheme.semantic.borderSubtle
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Hapus Akun",
                            color = MaterialTheme.colorScheme.error
                        )
                    },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountFormDialog(
    existing: Account?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        type: AccountType,
        initialBalanceMinor: Long,
        iconKey: String,
        colorHex: String,
        isActive: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var type by remember { mutableStateOf(existing?.type ?: AccountType.BANK) }
    var initialDigits by remember {
        mutableStateOf(
            existing?.initialBalanceMinor?.takeIf { it > 0L }?.toString().orEmpty()
        )
    }
    var iconKey by remember { mutableStateOf(existing?.iconKey ?: "account_balance") }
    var colorHex by remember { mutableStateOf(existing?.colorHex ?: "#0F766E") }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Akun" else "Edit Akun") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Akun (mis. BCA, GoPay)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Tipe Akun", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AccountType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(option.label) }
                        )
                    }
                }

                IdrAmountTextField(
                    rawDigits = initialDigits,
                    onRawDigitsChange = { initialDigits = it },
                    label = "Saldo Awal (IDR)"
                )

                Text("Ikon", style = MaterialTheme.typography.labelLarge)
                IconPickerGrid(
                    options = IconCatalog.accountIcons,
                    selectedKey = iconKey,
                    accentHex = colorHex,
                    onSelect = { iconKey = it }
                )

                Text("Warna", style = MaterialTheme.typography.labelLarge)
                ColorPickerRow(
                    selectedHex = colorHex,
                    onSelect = { colorHex = it }
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Akun Aktif", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                onClick = {
                    val balance = IdrFormatter.parse(initialDigits) ?: 0L
                    onSave(name, type, balance, iconKey, colorHex, isActive)
                }
            ) {
                Text(if (isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Batal")
            }
        }
    )
}
