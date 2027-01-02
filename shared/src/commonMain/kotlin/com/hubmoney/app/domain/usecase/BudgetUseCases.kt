package com.hubmoney.app.domain.usecase

import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.IdrFormatter
import com.hubmoney.app.domain.model.Budget
import com.hubmoney.app.domain.model.BudgetProgress
import com.hubmoney.app.domain.model.BudgetStatus
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionType
import kotlinx.datetime.TimeZone
import kotlin.math.abs

data class MonthlyBudgetOverview(
    val overallBudget: BudgetProgress? = null,
    val categoryBudgets: List<BudgetProgress> = emptyList(),
    val totalOutflowMinor: Long = 0L,
    val accumulatedLimitMinor: Long = 0L,
    val accumulatedSpentMinor: Long = 0L,
    val accumulatedRemainingMinor: Long = 0L,
    val accumulatedRatio: Float = 0f,
    val accumulatedStatus: BudgetStatus = BudgetStatus.SAFE
)

data class BudgetAlertNotification(
    val key: String,
    val notificationId: Int,
    val title: String,
    val body: String
)

fun evaluateBudgetAlerts(
    overview: MonthlyBudgetOverview,
    year: Int,
    month: Int,
    affectedCategoryId: String?,
    alreadySentKeys: Set<String>
): List<BudgetAlertNotification> {
    val candidates = buildList {
        overview.overallBudget?.let { add(it) }
        if (affectedCategoryId != null) {
            overview.categoryBudgets.firstOrNull { it.budget.categoryId == affectedCategoryId }?.let { add(it) }
        }
    }

    val alerts = mutableListOf<BudgetAlertNotification>()
    for (progress in candidates) {
        if (progress.status == BudgetStatus.SAFE) continue
        val key = "${year}-${month}:${progress.budget.id}:${progress.status.name}"
        if (key in alreadySentKeys) continue

        val label = progress.category?.name ?: "Total Bulanan"
        val percent = (progress.ratio * 100f).toInt()
        val spentText = IdrFormatter.format(progress.spentMinor)
        val limitText = IdrFormatter.format(progress.budget.limitMinor)
        val notifId = 8000 + (abs(progress.budget.id.hashCode()) % 1999)

        val (title, body) = when (progress.status) {
            BudgetStatus.EXCEEDED ->
                "Anggaran $label terlewati!" to "Pengeluaran mencapai $spentText (batas $limitText)."
            BudgetStatus.WARNING ->
                "Anggaran $label hampir habis" to "Sudah terpakai $percent% ($spentText dari $limitText)."
            BudgetStatus.SAFE -> continue
        }

        alerts += BudgetAlertNotification(
            key = key,
            notificationId = notifId,
            title = title,
            body = body
        )
    }
    return alerts
}

class CalculateBudgetProgressUseCase {
    operator fun invoke(
        year: Int,
        month: Int,
        budgets: List<Budget>,
        transactions: List<Transaction>,
        categories: List<Category>,
        timeZone: TimeZone = DateTimeFormatter.defaultTimeZone
    ): MonthlyBudgetOverview {
        val (start, end) = DateTimeFormatter.monthRangeEpochMs(year, month, timeZone)
        val monthTxs = transactions.filter { it.occurredAtEpochMs in start until end }

        var totalExpense = 0L
        var totalTransferFee = 0L
        val expenseByCategory = mutableMapOf<String, Long>()

        for (tx in monthTxs) {
            when (tx.type) {
                TransactionType.EXPENSE -> {
                    totalExpense += tx.amountMinor
                    tx.categoryId?.let { catId ->
                        expenseByCategory[catId] = (expenseByCategory[catId] ?: 0L) + tx.amountMinor
                    }
                }
                TransactionType.TRANSFER -> {
                    totalTransferFee += tx.feeMinor
                }
                TransactionType.INCOME -> Unit
            }
        }
        val totalOutflow = totalExpense + totalTransferFee
        val targetIndex = year * 12 + month

        val activeBudgets = budgets
            .groupBy { it.categoryId }
            .mapNotNull { (_, candidates) ->
                // Exact month budget takes precedence over recurring budgets
                val exact = candidates.firstOrNull { it.year == year && it.month == month }
                if (exact != null) return@mapNotNull exact
                candidates
                    .filter { it.isRecurring && (it.year * 12 + it.month) <= targetIndex }
                    .maxWithOrNull(compareBy<Budget> { it.year * 12 + it.month }.thenBy { it.updatedAtEpochMs })
            }

        val categoryMap = categories.associateBy { it.id }

        fun toProgress(budget: Budget): BudgetProgress {
            val spent = if (budget.categoryId == null) {
                totalOutflow
            } else {
                expenseByCategory[budget.categoryId] ?: 0L
            }
            val limit = budget.limitMinor.coerceAtLeast(1L)
            val ratio = spent.toFloat() / limit.toFloat()
            val status = when {
                spent > budget.limitMinor -> BudgetStatus.EXCEEDED
                (ratio * 100f) >= budget.alertThresholdPercent -> BudgetStatus.WARNING
                else -> BudgetStatus.SAFE
            }
            return BudgetProgress(
                budget = budget,
                category = budget.categoryId?.let { categoryMap[it] },
                spentMinor = spent,
                remainingMinor = budget.limitMinor - spent,
                ratio = ratio,
                status = status
            )
        }

        val overall = activeBudgets.firstOrNull { it.categoryId == null }?.let(::toProgress)
        val perCategory = activeBudgets
            .filter { it.categoryId != null }
            .map(::toProgress)
            .sortedWith(
                compareByDescending<BudgetProgress> { it.status.ordinal }
                    .thenByDescending { it.ratio }
                    .thenBy { it.category?.name.orEmpty().lowercase() }
            )

        val accLimit = perCategory.sumOf { it.budget.limitMinor }
        val accSpent = perCategory.sumOf { it.spentMinor }
        val accRatio = if (accLimit > 0L) accSpent.toFloat() / accLimit.toFloat() else 0f
        val accStatus = when {
            accLimit > 0L && accSpent > accLimit -> BudgetStatus.EXCEEDED
            accLimit > 0L && (accRatio * 100f) >= 80f -> BudgetStatus.WARNING
            else -> BudgetStatus.SAFE
        }

        return MonthlyBudgetOverview(
            overallBudget = overall,
            categoryBudgets = perCategory,
            totalOutflowMinor = totalOutflow,
            accumulatedLimitMinor = accLimit,
            accumulatedSpentMinor = accSpent,
            accumulatedRemainingMinor = accLimit - accSpent,
            accumulatedRatio = accRatio,
            accumulatedStatus = accStatus
        )
    }
}
