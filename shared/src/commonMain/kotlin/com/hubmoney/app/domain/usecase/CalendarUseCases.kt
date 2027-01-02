package com.hubmoney.app.domain.usecase

import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionType
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus

data class DayActivity(
    val date: LocalDate,
    val incomeMinor: Long = 0L,
    val expenseMinor: Long = 0L, // termasuk feeMinor transfer
    val hasTransferOnly: Boolean = false,
    val transactions: List<Transaction> = emptyList()
) {
    val netMinor: Long get() = incomeMinor - expenseMinor
    val hasAnyTransaction: Boolean get() = transactions.isNotEmpty()
}

data class MonthCalendarSummary(
    val year: Int = DateTimeFormatter.currentYearMonth().first,
    val month: Int = DateTimeFormatter.currentYearMonth().second,
    val totalIncomeMinor: Long = 0L,
    val totalExpenseMinor: Long = 0L, // termasuk feeMinor transfer
    val netMinor: Long = 0L,
    val days: Map<LocalDate, DayActivity> = emptyMap()
)

/**
 * Builds a 7-column calendar grid for (year, month).
 * Returns null slots for leading/trailing padding so total size is always a multiple of 7.
 */
fun buildCalendarCells(
    year: Int,
    month: Int,
    startOnMonday: Boolean = true
): List<LocalDate?> {
    val firstDay = LocalDate(year, month, 1)
    val lastDay = firstDay.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1))
    val daysInMonth = lastDay.day

    // kotlinx.datetime.DayOfWeek.ordinal: MONDAY=0 .. SUNDAY=6
    val leadingBlanks = if (startOnMonday) {
        firstDay.dayOfWeek.ordinal
    } else {
        (firstDay.dayOfWeek.ordinal + 1) % 7
    }

    val cells = mutableListOf<LocalDate?>()
    repeat(leadingBlanks) { cells.add(null) }
    for (day in 1..daysInMonth) {
        cells.add(LocalDate(year, month, day))
    }
    while (cells.size % 7 != 0) {
        cells.add(null)
    }
    return cells
}

class CalculateMonthCalendarUseCase {
    operator fun invoke(
        year: Int,
        month: Int,
        transactions: List<Transaction>,
        timeZone: TimeZone = DateTimeFormatter.defaultTimeZone
    ): MonthCalendarSummary {
        val (start, end) = DateTimeFormatter.monthRangeEpochMs(year, month, timeZone)
        val monthTxs = transactions
            .filter { it.occurredAtEpochMs in start until end }
            .sortedByDescending { it.occurredAtEpochMs }

        var totalIncome = 0L
        var totalExpense = 0L
        val byDate = mutableMapOf<LocalDate, MutableList<Transaction>>()

        for (tx in monthTxs) {
            val date = DateTimeFormatter.toLocalDateTime(tx.occurredAtEpochMs, timeZone).date
            byDate.getOrPut(date) { mutableListOf() }.add(tx)
        }

        val dayActivities = mutableMapOf<LocalDate, DayActivity>()
        byDate.forEach { (date, txs) ->
            var dayIncome = 0L
            var dayExpense = 0L
            var transferOnly = false

            for (tx in txs) {
                when (tx.type) {
                    TransactionType.INCOME -> dayIncome += tx.amountMinor
                    TransactionType.EXPENSE -> dayExpense += tx.amountMinor
                    TransactionType.TRANSFER -> {
                        if (tx.feeMinor > 0L) {
                            dayExpense += tx.feeMinor
                        } else {
                            transferOnly = true
                        }
                    }
                }
            }
            totalIncome += dayIncome
            totalExpense += dayExpense
            dayActivities[date] = DayActivity(
                date = date,
                incomeMinor = dayIncome,
                expenseMinor = dayExpense,
                hasTransferOnly = transferOnly && dayIncome == 0L && dayExpense == 0L,
                transactions = txs
            )
        }

        return MonthCalendarSummary(
            year = year,
            month = month,
            totalIncomeMinor = totalIncome,
            totalExpenseMinor = totalExpense,
            netMinor = totalIncome - totalExpense,
            days = dayActivities
        )
    }
}
