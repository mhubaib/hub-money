package com.hubmoney.app.domain.usecase

import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.CategorySpending
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionType
import kotlinx.datetime.TimeZone

const val TRANSFER_FEE_CATEGORY_ID = "transfer_fee"
const val UNCATEGORIZED_CATEGORY_ID = "uncategorized"
const val OTHERS_DONUT_CATEGORY_ID = "others"

data class PeriodDelta(
    val previousMinor: Long,
    val deltaPercent: Float?
)

data class SubcategoryBreakdown(
    val subcategoryId: String?,
    val name: String,
    val totalMinor: Long,
    val transactionCount: Int,
    val percentage: Float
)

data class CategoryBreakdown(
    val categoryId: String,
    val name: String,
    val colorHex: String,
    val iconKey: String,
    val totalMinor: Long,
    val transactionCount: Int,
    val percentage: Float
)

data class TrendPoint(
    val label: String,
    val fullLabel: String,
    val amountMinor: Long,
    val year: Int,
    val month: Int
)

data class MonthlyStatisticsResult(
    val year: Int = DateTimeFormatter.currentYearMonth().first,
    val month: Int = DateTimeFormatter.currentYearMonth().second,
    val type: CategoryType = CategoryType.EXPENSE,
    val accountId: String? = null,
    val totalMinor: Long = 0L,
    val delta: PeriodDelta = PeriodDelta(0L, null),
    val transactionCount: Int = 0,
    val donutItems: List<CategorySpending> = emptyList(),
    val categories: List<CategoryBreakdown> = emptyList()
)

data class CategoryDetailResult(
    val categoryId: String,
    val name: String,
    val colorHex: String,
    val iconKey: String,
    val type: CategoryType,
    val year: Int,
    val month: Int,
    val accountId: String?,
    val totalMinor: Long,
    val delta: PeriodDelta,
    val transactionCount: Int,
    val subcategories: List<SubcategoryBreakdown>,
    val sixMonthTrend: List<TrendPoint>,
    val transactions: List<Transaction>
)

private val monthNamesShortId = listOf(
    "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
    "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
)

private fun computeDelta(current: Long, previous: Long): PeriodDelta {
    if (previous <= 0L) return PeriodDelta(previousMinor = previous, deltaPercent = null)
    val pct = ((current - previous).toFloat() / previous.toFloat()) * 100f
    return PeriodDelta(previousMinor = previous, deltaPercent = pct)
}

private fun matchingMonthTransactions(
    transactions: List<Transaction>,
    year: Int,
    month: Int,
    type: CategoryType,
    accountId: String?,
    timeZone: TimeZone
): List<Transaction> {
    val (start, end) = DateTimeFormatter.monthRangeEpochMs(year, month, timeZone)
    return transactions.filter { tx ->
        if (tx.occurredAtEpochMs !in start until end) return@filter false
        if (accountId != null && tx.accountId != accountId) return@filter false
        when (type) {
            CategoryType.INCOME -> tx.type == TransactionType.INCOME
            CategoryType.EXPENSE -> tx.type == TransactionType.EXPENSE || (tx.type == TransactionType.TRANSFER && tx.feeMinor > 0L)
        }
    }
}

private fun Transaction.effectiveAmount(type: CategoryType): Long = when (type) {
    CategoryType.INCOME -> if (this.type == TransactionType.INCOME) amountMinor else 0L
    CategoryType.EXPENSE -> when (this.type) {
        TransactionType.EXPENSE -> amountMinor
        TransactionType.TRANSFER -> feeMinor
        TransactionType.INCOME -> 0L
    }
}

class CalculateMonthlyStatisticsUseCase {
    operator fun invoke(
        year: Int,
        month: Int,
        type: CategoryType,
        transactions: List<Transaction>,
        categories: List<Category>,
        accountId: String? = null,
        timeZone: TimeZone = DateTimeFormatter.defaultTimeZone
    ): MonthlyStatisticsResult {
        val monthTxs = matchingMonthTransactions(transactions, year, month, type, accountId, timeZone)
        val (prevYear, prevMonth) = DateTimeFormatter.previousMonth(year, month)
        val prevTxs = matchingMonthTransactions(transactions, prevYear, prevMonth, type, accountId, timeZone)

        val categoryMap = categories.associateBy { it.id }
        val totals = mutableMapOf<String, Long>()
        val counts = mutableMapOf<String, Int>()
        var grandTotal = 0L

        for (tx in monthTxs) {
            val amount = tx.effectiveAmount(type)
            if (amount <= 0L) continue
            val bucketId = when {
                tx.type == TransactionType.TRANSFER -> TRANSFER_FEE_CATEGORY_ID
                tx.categoryId != null -> tx.categoryId
                else -> UNCATEGORIZED_CATEGORY_ID
            }
            grandTotal += amount
            totals[bucketId] = (totals[bucketId] ?: 0L) + amount
            counts[bucketId] = (counts[bucketId] ?: 0) + 1
        }

        val prevTotal = prevTxs.sumOf { it.effectiveAmount(type) }
        val breakdowns = totals.entries
            .sortedByDescending { it.value }
            .map { (bucketId, sum) ->
                val (name, colorHex, iconKey) = resolveCategoryMeta(bucketId, type, categoryMap)
                CategoryBreakdown(
                    categoryId = bucketId,
                    name = name,
                    colorHex = colorHex,
                    iconKey = iconKey,
                    totalMinor = sum,
                    transactionCount = counts[bucketId] ?: 0,
                    percentage = if (grandTotal > 0L) sum.toFloat() / grandTotal.toFloat() else 0f
                )
            }

        val donutItems = if (breakdowns.size <= 5) {
            breakdowns.map {
                CategorySpending(
                    categoryId = it.categoryId,
                    categoryName = it.name,
                    colorHex = it.colorHex,
                    iconKey = it.iconKey,
                    totalMinor = it.totalMinor,
                    percentage = it.percentage
                )
            }
        } else {
            val top5 = breakdowns.take(5).map {
                CategorySpending(
                    categoryId = it.categoryId,
                    categoryName = it.name,
                    colorHex = it.colorHex,
                    iconKey = it.iconKey,
                    totalMinor = it.totalMinor,
                    percentage = it.percentage
                )
            }
            val othersSum = breakdowns.drop(5).sumOf { it.totalMinor }
            top5 + CategorySpending(
                categoryId = OTHERS_DONUT_CATEGORY_ID,
                categoryName = "Lainnya",
                colorHex = "#64748B",
                iconKey = "more_horiz",
                totalMinor = othersSum,
                percentage = if (grandTotal > 0L) othersSum.toFloat() / grandTotal.toFloat() else 0f
            )
        }

        return MonthlyStatisticsResult(
            year = year,
            month = month,
            type = type,
            accountId = accountId,
            totalMinor = grandTotal,
            delta = computeDelta(grandTotal, prevTotal),
            transactionCount = monthTxs.count { it.effectiveAmount(type) > 0L },
            donutItems = donutItems,
            categories = breakdowns
        )
    }
}

class CalculateCategoryDetailStatisticsUseCase {
    operator fun invoke(
        categoryId: String,
        type: CategoryType,
        year: Int,
        month: Int,
        transactions: List<Transaction>,
        categories: List<Category>,
        subcategories: List<Subcategory>,
        accountId: String? = null,
        timeZone: TimeZone = DateTimeFormatter.defaultTimeZone
    ): CategoryDetailResult {
        val categoryMap = categories.associateBy { it.id }
        val subcategoryMap = subcategories.associateBy { it.id }
        val (name, colorHex, iconKey) = resolveCategoryMeta(categoryId, type, categoryMap)

        fun filterForMonth(y: Int, m: Int): List<Transaction> =
            matchingMonthTransactions(transactions, y, m, type, accountId, timeZone)
                .filter { tx ->
                    when (categoryId) {
                        TRANSFER_FEE_CATEGORY_ID -> tx.type == TransactionType.TRANSFER && tx.feeMinor > 0L
                        UNCATEGORIZED_CATEGORY_ID -> tx.type != TransactionType.TRANSFER && tx.categoryId == null
                        else -> tx.type != TransactionType.TRANSFER && tx.categoryId == categoryId
                    }
                }
                .sortedByDescending { it.occurredAtEpochMs }

        val currentTxs = filterForMonth(year, month)
        val currentTotal = currentTxs.sumOf { it.effectiveAmount(type) }

        val (prevYear, prevMonth) = DateTimeFormatter.previousMonth(year, month)
        val prevTotal = filterForMonth(prevYear, prevMonth).sumOf { it.effectiveAmount(type) }

        // 6-month trend ending at (year, month)
        val months = mutableListOf<Pair<Int, Int>>()
        var cy = year
        var cm = month
        repeat(6) {
            months.add(0, cy to cm)
            val prev = DateTimeFormatter.previousMonth(cy, cm)
            cy = prev.first
            cm = prev.second
        }
        val sixMonthTrend = months.map { (y, m) ->
            val sum = filterForMonth(y, m).sumOf { it.effectiveAmount(type) }
            TrendPoint(
                label = monthNamesShortId[(m - 1).coerceIn(0, 11)],
                fullLabel = DateTimeFormatter.formatMonthYear(y, m),
                amountMinor = sum,
                year = y,
                month = m
            )
        }

        // Subcategory breakdown (only when category uses subcategories)
        val subBreakdowns = if (categoryId == TRANSFER_FEE_CATEGORY_ID) {
            emptyList()
        } else {
            val subTotals = mutableMapOf<String?, Long>()
            val subCounts = mutableMapOf<String?, Int>()
            for (tx in currentTxs) {
                val amt = tx.effectiveAmount(type)
                subTotals[tx.subcategoryId] = (subTotals[tx.subcategoryId] ?: 0L) + amt
                subCounts[tx.subcategoryId] = (subCounts[tx.subcategoryId] ?: 0) + 1
            }
            val hasNamedSub = subTotals.keys.any { it != null }
            if (!hasNamedSub) {
                emptyList()
            } else {
                subTotals.entries
                    .sortedByDescending { it.value }
                    .map { (subId, sum) ->
                        SubcategoryBreakdown(
                            subcategoryId = subId,
                            name = subId?.let { subcategoryMap[it]?.name } ?: "Tanpa Subkategori",
                            totalMinor = sum,
                            transactionCount = subCounts[subId] ?: 0,
                            percentage = if (currentTotal > 0L) sum.toFloat() / currentTotal.toFloat() else 0f
                        )
                    }
            }
        }

        return CategoryDetailResult(
            categoryId = categoryId,
            name = name,
            colorHex = colorHex,
            iconKey = iconKey,
            type = type,
            year = year,
            month = month,
            accountId = accountId,
            totalMinor = currentTotal,
            delta = computeDelta(currentTotal, prevTotal),
            transactionCount = currentTxs.size,
            subcategories = subBreakdowns,
            sixMonthTrend = sixMonthTrend,
            transactions = currentTxs
        )
    }
}

private fun resolveCategoryMeta(
    bucketId: String,
    type: CategoryType,
    categoryMap: Map<String, Category>
): Triple<String, String, String> = when (bucketId) {
    TRANSFER_FEE_CATEGORY_ID -> Triple("Biaya Admin Transfer", "#D97706", "payments")
    UNCATEGORIZED_CATEGORY_ID -> Triple(
        "Tanpa Kategori",
        if (type == CategoryType.INCOME) "#059669" else "#64748B",
        "category"
    )
    else -> {
        val cat = categoryMap[bucketId]
        Triple(
            cat?.name ?: "Kategori Dihapus",
            cat?.colorHex ?: "#546E7A",
            cat?.iconKey ?: "category"
        )
    }
}
