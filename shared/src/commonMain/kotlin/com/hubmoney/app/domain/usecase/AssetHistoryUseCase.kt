package com.hubmoney.app.domain.usecase

import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Transaction
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus

enum class AssetRange(val label: String, val labelStep: Int) {
    ONE_MONTH("1B", 7),
    THREE_MONTHS("3B", 3),
    SIX_MONTHS("6B", 1),
    ONE_YEAR("1T", 2),
    ALL("Semua", 2)
}

data class AssetDataPoint(
    val label: String,
    val fullLabel: String,
    val balanceMinor: Long,
    val epochMs: Long
)

data class AccountGrowthSummary(
    val account: Account,
    val startBalanceMinor: Long,
    val endBalanceMinor: Long,
    val changeMinor: Long,
    val changePercent: Float?
)

data class AssetHistoryResult(
    val range: AssetRange = AssetRange.SIX_MONTHS,
    val selectedAccountId: String? = null,
    val points: List<AssetDataPoint> = emptyList(),
    val startBalanceMinor: Long = 0L,
    val endBalanceMinor: Long = 0L,
    val changeMinor: Long = 0L,
    val changePercent: Float? = null,
    val minBalanceMinor: Long = 0L,
    val maxBalanceMinor: Long = 0L,
    val accountSummaries: List<AccountGrowthSummary> = emptyList()
)

private val monthShortId = listOf(
    "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
    "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
)

class CalculateAssetHistoryUseCase {
    operator fun invoke(
        accounts: List<Account>,
        transactions: List<Transaction>,
        range: AssetRange,
        selectedAccountId: String? = null,
        nowEpochMs: Long = currentEpochMs(),
        timeZone: TimeZone = DateTimeFormatter.defaultTimeZone
    ): AssetHistoryResult {
        val activeAccounts = accounts
            .filter { it.isActive }
            .sortedBy { it.name.lowercase() }

        val targetAccounts = when {
            selectedAccountId != null -> accounts.filter { it.id == selectedAccountId }
            else -> activeAccounts
        }
        val targetIds = targetAccounts.map { it.id }.toSet()

        val sortedTxs = transactions.sortedBy { it.occurredAtEpochMs }
        val today = DateTimeFormatter.toLocalDateTime(nowEpochMs, timeZone).date
        val endOfTodayMs = today.plus(DatePeriod(days = 1)).atStartOfDayIn(timeZone).toEpochMilliseconds() - 1L

        val checkpoints = buildCheckpoints(range, sortedTxs, today, endOfTodayMs, timeZone)

        // Running balances per account starting from initialBalanceMinor
        val runningBalances = accounts.associate { it.id to it.initialBalanceMinor }.toMutableMap()
        var txIndex = 0

        fun advanceTo(cutoffEpochMs: Long) {
            while (txIndex < sortedTxs.size && sortedTxs[txIndex].occurredAtEpochMs <= cutoffEpochMs) {
                val deltas = BalanceCalculator.deltasFor(sortedTxs[txIndex])
                deltas.forEach { (accId, delta) ->
                    runningBalances[accId] = (runningBalances[accId] ?: 0L) + delta
                }
                txIndex++
            }
        }

        // Compute start snapshot per account for AccountGrowthSummary
        val startAccountBalances = mutableMapOf<String, Long>()
        val points = checkpoints.mapIndexed { idx, (labelPair, cutoffMs) ->
            advanceTo(cutoffMs)
            if (idx == 0) {
                activeAccounts.forEach { acc ->
                    startAccountBalances[acc.id] = runningBalances[acc.id] ?: acc.initialBalanceMinor
                }
            }
            val total = targetIds.sumOf { id -> runningBalances[id] ?: 0L }
            AssetDataPoint(
                label = labelPair.first,
                fullLabel = labelPair.second,
                balanceMinor = total,
                epochMs = cutoffMs
            )
        }

        // Ensure end balances also reflect any transactions after the final checkpoint
        val finalBalances = BalanceCalculator.recalculateAll(accounts, sortedTxs)
        val endTotal = targetIds.sumOf { id -> finalBalances[id] ?: 0L }
        val adjustedPoints = if (points.isNotEmpty() && points.last().balanceMinor != endTotal) {
            points.dropLast(1) + points.last().copy(balanceMinor = endTotal)
        } else {
            points
        }

        val startTotal = adjustedPoints.firstOrNull()?.balanceMinor ?: 0L
        val changeMinor = endTotal - startTotal
        val changePercent = computeChangePercent(startTotal, changeMinor)
        val minVal = adjustedPoints.minOfOrNull { it.balanceMinor } ?: 0L
        val maxVal = adjustedPoints.maxOfOrNull { it.balanceMinor } ?: 0L

        val summaries = activeAccounts.map { acc ->
            val startBal = startAccountBalances[acc.id] ?: acc.initialBalanceMinor
            val endBal = finalBalances[acc.id] ?: acc.currentBalanceMinor
            val delta = endBal - startBal
            AccountGrowthSummary(
                account = acc,
                startBalanceMinor = startBal,
                endBalanceMinor = endBal,
                changeMinor = delta,
                changePercent = computeChangePercent(startBal, delta)
            )
        }.sortedByDescending { it.endBalanceMinor }

        return AssetHistoryResult(
            range = range,
            selectedAccountId = selectedAccountId,
            points = adjustedPoints,
            startBalanceMinor = startTotal,
            endBalanceMinor = endTotal,
            changeMinor = changeMinor,
            changePercent = changePercent,
            minBalanceMinor = minVal,
            maxBalanceMinor = maxVal,
            accountSummaries = summaries
        )
    }

    private fun computeChangePercent(startMinor: Long, changeMinor: Long): Float? {
        if (startMinor == 0L) return null
        val base = if (startMinor < 0L) -startMinor else startMinor
        return (changeMinor.toFloat() / base.toFloat()) * 100f
    }

    private fun buildCheckpoints(
        range: AssetRange,
        sortedTxs: List<Transaction>,
        today: LocalDate,
        endOfTodayMs: Long,
        timeZone: TimeZone
    ): List<Pair<Pair<String, String>, Long>> {
        return when (range) {
            AssetRange.ONE_MONTH -> {
                (29 downTo 0).map { daysAgo ->
                    val d = today.minus(DatePeriod(days = daysAgo))
                    val cutoff = if (daysAgo == 0) {
                        endOfTodayMs
                    } else {
                        d.plus(DatePeriod(days = 1)).atStartOfDayIn(timeZone).toEpochMilliseconds() - 1L
                    }
                    val shortLbl = "${d.day}/${d.month.ordinal + 1}"
                    val fullLbl = DateTimeFormatter.formatDateLong(d)
                    (shortLbl to fullLbl) to cutoff
                }
            }
            AssetRange.THREE_MONTHS -> {
                (12 downTo 0).map { weeksAgo ->
                    val d = today.minus(DatePeriod(days = weeksAgo * 7))
                    val cutoff = if (weeksAgo == 0) {
                        endOfTodayMs
                    } else {
                        d.plus(DatePeriod(days = 1)).atStartOfDayIn(timeZone).toEpochMilliseconds() - 1L
                    }
                    val shortLbl = "${d.day} ${monthShortId[d.month.ordinal]}"
                    val fullLbl = DateTimeFormatter.formatDateLong(d)
                    (shortLbl to fullLbl) to cutoff
                }
            }
            AssetRange.SIX_MONTHS -> monthEndCheckpoints(today, 6, endOfTodayMs, timeZone)
            AssetRange.ONE_YEAR -> monthEndCheckpoints(today, 12, endOfTodayMs, timeZone)
            AssetRange.ALL -> {
                val firstTxDate = sortedTxs.firstOrNull()?.let {
                    DateTimeFormatter.toLocalDateTime(it.occurredAtEpochMs, timeZone).date
                } ?: today
                val monthsSpan = (today.year - firstTxDate.year) * 12 +
                    ((today.month.ordinal + 1) - (firstTxDate.month.ordinal + 1)) + 1
                if (monthsSpan <= 1) {
                    buildCheckpoints(AssetRange.ONE_MONTH, sortedTxs, today, endOfTodayMs, timeZone)
                } else {
                    monthEndCheckpoints(today, monthsSpan.coerceAtMost(36), endOfTodayMs, timeZone)
                }
            }
        }
    }

    private fun monthEndCheckpoints(
        today: LocalDate,
        count: Int,
        endOfTodayMs: Long,
        timeZone: TimeZone
    ): List<Pair<Pair<String, String>, Long>> {
        val currentYear = today.year
        val currentMonth = today.month.ordinal + 1
        val months = mutableListOf<Pair<Int, Int>>()
        var cy = currentYear
        var cm = currentMonth
        repeat(count.coerceAtLeast(2)) {
            months.add(0, cy to cm)
            val prev = DateTimeFormatter.previousMonth(cy, cm)
            cy = prev.first
            cm = prev.second
        }
        return months.mapIndexed { idx, (y, m) ->
            val isLast = idx == months.lastIndex
            val cutoff = if (isLast) {
                endOfTodayMs
            } else {
                DateTimeFormatter.monthRangeEpochMs(y, m, timeZone).second - 1L
            }
            val shortLbl = monthShortId[(m - 1).coerceIn(0, 11)]
            val fullLbl = if (isLast) {
                "Saat ini (${DateTimeFormatter.formatMonthYear(y, m)})"
            } else {
                DateTimeFormatter.formatMonthYear(y, m)
            }
            (shortLbl to fullLbl) to cutoff
        }
    }
}
