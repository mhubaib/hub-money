package com.hubmoney.app.data.codec

import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import kotlinx.datetime.TimeZone

/**
 * Encoder CSV sesuai RFC 4180 untuk export laporan transaksi Hub Money.
 */
class CsvTransactionCodec {
    fun encode(
        transactions: List<Transaction>,
        accounts: List<Account>,
        categories: List<Category>,
        subcategories: List<Subcategory>,
        timeZone: TimeZone = DateTimeFormatter.defaultTimeZone
    ): String {
        val accountMap = accounts.associateBy { it.id }
        val categoryMap = categories.associateBy { it.id }
        val subcategoryMap = subcategories.associateBy { it.id }

        val sb = StringBuilder()
        sb.appendLine("Date,Time,Type,AmountIDR,FeeIDR,Account,ToAccount,Category,Subcategory,Note")

        transactions
            .sortedByDescending { it.occurredAtEpochMs }
            .forEach { tx ->
                val fields = listOf(
                    DateTimeFormatter.formatIsoDate(tx.occurredAtEpochMs, timeZone),
                    DateTimeFormatter.formatTime(tx.occurredAtEpochMs, timeZone),
                    tx.type.name,
                    tx.amountMinor.toString(),
                    tx.feeMinor.toString(),
                    accountMap[tx.accountId]?.name.orEmpty(),
                    tx.toAccountId?.let { accountMap[it]?.name }.orEmpty(),
                    tx.categoryId?.let { categoryMap[it]?.name }.orEmpty(),
                    tx.subcategoryId?.let { subcategoryMap[it]?.name }.orEmpty(),
                    tx.note
                )
                sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
            }

        return sb.toString()
    }

    internal fun escapeCsv(value: String): String {
        val needsQuoting = value.contains(',') ||
            value.contains('"') ||
            value.contains('\n') ||
            value.contains('\r')
        return if (needsQuoting) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
