package com.hubmoney.app.presentation.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.HubMoneyTokens
import com.hubmoney.app.core.ui.EmptyStateView
import com.hubmoney.app.core.ui.SurfaceSectionCard
import com.hubmoney.app.core.ui.hubMoneyTopBarColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionSearchScreen(
    uiState: TransactionsUiState,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onEditTransaction: (String) -> Unit
) {
    val semantic = HubMoneyTheme.semantic
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    val accountsById = remember(uiState.accounts) { uiState.accounts.associateBy { it.id } }
    val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
    val subcategoriesById = remember(uiState.subcategories) { uiState.subcategories.associateBy { it.id } }

    LaunchedEffect(Unit) {
        if (uiState.searchQuery.isEmpty()) {
            focusRequester.requestFocus()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = hubMoneyTopBarColors(),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                title = {
                    SearchPillBar(
                        query = uiState.searchQuery,
                        onQueryChange = onSearchChange,
                        modifier = Modifier.padding(end = 12.dp),
                        inputModifier = Modifier.focusRequester(focusRequester),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() })
                    )
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            when {
                uiState.searchQuery.isBlank() -> {
                    item(key = "search_prompt") {
                        SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                            EmptyStateView(
                                title = "Cari transaksi",
                                subtitle = "Ketik catatan, nama akun, kategori, atau subkategori dari seluruh riwayat.",
                                icon = Icons.Rounded.Search,
                                compact = true
                            )
                        }
                    }
                }
                uiState.searchResults.isEmpty() -> {
                    item(key = "search_empty") {
                        SurfaceSectionCard(modifier = Modifier.fillMaxWidth()) {
                            EmptyStateView(
                                title = "Tidak ada hasil",
                                subtitle = "Tidak ditemukan transaksi untuk \"${uiState.searchQuery.trim()}\".",
                                icon = Icons.Rounded.Search,
                                compact = true
                            )
                        }
                    }
                }
                else -> {
                    item(key = "search_summary") {
                        SurfaceSectionCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SummaryMiniColumn(
                                    label = "Masuk",
                                    amountMinor = uiState.searchSummary.totalIncomeMinor,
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
                                    amountMinor = uiState.searchSummary.totalExpenseMinor,
                                    color = semantic.expense,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(HubMoneyTokens.HairlineWidth)
                                        .fillMaxHeight()
                                        .background(semantic.borderSubtle)
                                )
                                SummaryMiniColumn(
                                    label = "Transfer",
                                    amountMinor = uiState.searchSummary.totalTransferMinor,
                                    color = semantic.transfer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item(key = "search_count") {
                        Text(
                            text = "${uiState.searchResults.size} transaksi ditemukan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp)
                        )
                    }

                    val totalCount = uiState.searchResults.size
                    itemsIndexed(
                        items = uiState.searchResults,
                        key = { _, tx -> tx.id }
                    ) { index, tx ->
                        val isFirst = index == 0
                        val isLast = index == totalCount - 1
                        val shape = RoundedCornerShape(
                            topStart = if (isFirst) HubMoneyTokens.CardRadius else 0.dp,
                            topEnd = if (isFirst) HubMoneyTokens.CardRadius else 0.dp,
                            bottomStart = if (isLast) HubMoneyTokens.CardRadius else 0.dp,
                            bottomEnd = if (isLast) HubMoneyTokens.CardRadius else 0.dp
                        )
                        val borderColor = semantic.borderSubtle
                        val borderWidth = HubMoneyTokens.HairlineWidth
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawWithContent {
                                    drawContent()
                                    val stroke = borderWidth.toPx()
                                    val half = stroke / 2f
                                    drawLine(borderColor, Offset(half, 0f), Offset(half, size.height), stroke)
                                    drawLine(borderColor, Offset(size.width - half, 0f), Offset(size.width - half, size.height), stroke)
                                    if (isFirst) {
                                        drawLine(borderColor, Offset(0f, half), Offset(size.width, half), stroke)
                                    }
                                    if (isLast) {
                                        drawLine(borderColor, Offset(0f, size.height - half), Offset(size.width, size.height - half), stroke)
                                    }
                                },
                            shape = shape,
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                TransactionRow(
                                    transaction = tx,
                                    accountsById = accountsById,
                                    categoriesById = categoriesById,
                                    subcategoriesById = subcategoriesById,
                                    showDate = true,
                                    onClick = { onEditTransaction(tx.id) }
                                )
                                if (!isLast) {
                                    HorizontalDivider(
                                        thickness = HubMoneyTokens.HairlineWidth,
                                        color = semantic.borderSubtle,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 16.dp)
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
