package com.hubmoney.app.presentation.transactions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hubmoney.app.core.theme.HubMoneyTheme
import com.hubmoney.app.core.theme.tabular
import com.hubmoney.app.core.ui.CategoryBadgeIcon
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionType

@Composable
fun TransactionRow(
    transaction: Transaction,
    accountsById: Map<String, Account>,
    categoriesById: Map<String, Category>,
    subcategoriesById: Map<String, Subcategory>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hideAmount: Boolean = false,
    showDate: Boolean = false
) {
    val semantic = HubMoneyTheme.semantic
    val account = accountsById[transaction.accountId]
    val toAccount = transaction.toAccountId?.let { accountsById[it] }
    val category = transaction.categoryId?.let { categoriesById[it] }
    val subcategory = transaction.subcategoryId?.let { subcategoriesById[it] }

    val title = when (transaction.type) {
        TransactionType.TRANSFER -> {
            val fromName = account?.name ?: "Akun"
            val toName = toAccount?.name ?: "Akun tujuan"
            "$fromName → $toName"
        }
        TransactionType.INCOME, TransactionType.EXPENSE -> {
            buildString {
                append(category?.name ?: transaction.type.label)
                if (subcategory != null) {
                    append(" • ")
                    append(subcategory.name)
                }
            }
        }
    }

    val subtitle = buildString {
        if (transaction.note.isNotBlank()) {
            append(transaction.note)
            append(" • ")
        }
        if (transaction.type != TransactionType.TRANSFER && account != null) {
            append(account.name)
            append(" • ")
        }
        if (showDate) {
            append(DateTimeFormatter.formatDateShort(transaction.occurredAtEpochMs))
            append(", ")
        }
        append(DateTimeFormatter.formatTime(transaction.occurredAtEpochMs))
    }

    val (amountColor, amountText) = when (transaction.type) {
        TransactionType.INCOME -> semantic.income to IdrFormatter.format(transaction.amountMinor, showSign = true)
        TransactionType.EXPENSE -> semantic.expense to IdrFormatter.format(-transaction.amountMinor)
        TransactionType.TRANSFER -> semantic.transfer to IdrFormatter.format(transaction.amountMinor)
    }

    val iconKey = when (transaction.type) {
        TransactionType.TRANSFER -> "payments"
        TransactionType.INCOME, TransactionType.EXPENSE -> category?.iconKey ?: "category"
    }
    val colorHex = when (transaction.type) {
        TransactionType.TRANSFER -> "#2563EB"
        TransactionType.INCOME, TransactionType.EXPENSE -> category?.colorHex ?: "#546E7A"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryBadgeIcon(iconKey = iconKey, colorHex = colorHex, sizeDp = 40)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (hideAmount) "Rp •••••" else amountText,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold).tabular(),
                color = amountColor,
                maxLines = 1
            )
            if (transaction.type == TransactionType.TRANSFER && transaction.feeMinor > 0L) {
                Text(
                    text = if (hideAmount) "Admin •••" else "Admin ${IdrFormatter.format(transaction.feeMinor)}",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = semantic.fee
                )
            }
        }
    }
}
