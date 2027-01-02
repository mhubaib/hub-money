package com.hubmoney.app.domain.usecase

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.DateTimeFormatter
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.core.util.generateId
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.CategorySpending
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.MonthlySummary
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.model.TransactionType
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import kotlinx.datetime.TimeZone

/**
 * Menghitung delta perubahan saldo per accountId untuk sebuah transaksi.
 * INCOME: accountId += +amountMinor
 * EXPENSE: accountId += -amountMinor
 * TRANSFER: accountId += -(amountMinor + feeMinor), toAccountId += +amountMinor
 */
object BalanceCalculator {
    fun deltasFor(transaction: Transaction): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        fun add(accountId: String, delta: Long) {
            if (delta == 0L) return
            result[accountId] = (result[accountId] ?: 0L) + delta
        }
        when (transaction.type) {
            TransactionType.INCOME -> add(transaction.accountId, transaction.amountMinor)
            TransactionType.EXPENSE -> add(transaction.accountId, -transaction.amountMinor)
            TransactionType.TRANSFER -> {
                add(transaction.accountId, -(transaction.amountMinor + transaction.feeMinor))
                transaction.toAccountId?.let { toId -> add(toId, transaction.amountMinor) }
            }
        }
        return result
    }

    fun combinedDeltas(previous: Transaction?, next: Transaction?): Map<String, Long> {
        val combined = mutableMapOf<String, Long>()
        if (previous != null) {
            deltasFor(previous).forEach { (id, delta) ->
                combined[id] = (combined[id] ?: 0L) - delta
            }
        }
        if (next != null) {
            deltasFor(next).forEach { (id, delta) ->
                combined[id] = (combined[id] ?: 0L) + delta
            }
        }
        return combined.filterValues { it != 0L }
    }

    fun recalculateAll(accounts: List<Account>, transactions: List<Transaction>): Map<String, Long> {
        val balances = accounts.associate { it.id to it.initialBalanceMinor }.toMutableMap()
        transactions.forEach { tx ->
            deltasFor(tx).forEach { (accountId, delta) ->
                if (accountId in balances) {
                    balances[accountId] = (balances[accountId] ?: 0L) + delta
                }
            }
        }
        return balances
    }
}

class SaveTransactionUseCase(
    private val transactionRepository: TransactionRepository
) {
    suspend operator fun invoke(
        uid: String,
        previous: Transaction?,
        type: TransactionType,
        amountMinor: Long,
        feeMinor: Long,
        accountId: String,
        toAccountId: String?,
        categoryId: String?,
        subcategoryId: String?,
        note: String,
        occurredAtEpochMs: Long,
        categories: List<Category>,
        subcategories: List<Subcategory>,
        nowEpochMs: Long = currentEpochMs()
    ): AppResult<Transaction> {
        if (amountMinor <= 0L) {
            return AppResult.Error("Nominal harus lebih dari Rp 0.")
        }
        if (amountMinor > MAX_AMOUNT_MINOR) {
            return AppResult.Error("Nominal melebihi batas maksimal yang didukung.")
        }
        if (accountId.isBlank()) {
            return AppResult.Error("Pilih akun terlebih dahulu.")
        }
        val effectiveFee = if (type == TransactionType.TRANSFER) feeMinor else 0L
        if (effectiveFee < 0L) {
            return AppResult.Error("Biaya admin tidak boleh negatif.")
        }
        if (effectiveFee > MAX_AMOUNT_MINOR || amountMinor > MAX_AMOUNT_MINOR - effectiveFee) {
            return AppResult.Error("Total nominal dan biaya admin melebihi batas maksimal.")
        }
        val cleanNote = note.trim()
        if (cleanNote.length > MAX_NOTE_LENGTH) {
            return AppResult.Error("Catatan maksimal $MAX_NOTE_LENGTH karakter.")
        }

        val normalizedToAccountId: String?
        val normalizedCategoryId: String?
        val normalizedSubcategoryId: String?

        when (type) {
            TransactionType.TRANSFER -> {
                if (toAccountId.isNullOrBlank()) {
                    return AppResult.Error("Pilih akun tujuan transfer.")
                }
                if (toAccountId == accountId) {
                    return AppResult.Error("Akun asal dan akun tujuan tidak boleh sama.")
                }
                normalizedToAccountId = toAccountId
                normalizedCategoryId = null
                normalizedSubcategoryId = null
            }
            TransactionType.INCOME, TransactionType.EXPENSE -> {
                if (categoryId.isNullOrBlank()) {
                    return AppResult.Error("Pilih kategori transaksi.")
                }
                val category = categories.find { it.id == categoryId }
                    ?: return AppResult.Error("Kategori tidak ditemukan.")
                val expectedType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                if (category.type != expectedType) {
                    return AppResult.Error("Tipe kategori tidak sesuai dengan tipe transaksi.")
                }
                if (!subcategoryId.isNullOrBlank()) {
                    val sub = subcategories.find { it.id == subcategoryId }
                        ?: return AppResult.Error("Subkategori tidak ditemukan.")
                    if (sub.categoryId != category.id) {
                        return AppResult.Error("Subkategori tidak sesuai dengan kategori yang dipilih.")
                    }
                }
                normalizedToAccountId = null
                normalizedCategoryId = categoryId
                normalizedSubcategoryId = subcategoryId?.takeIf { it.isNotBlank() }
            }
        }

        val next = Transaction(
            id = previous?.id ?: "tx_${generateId()}",
            type = type,
            amountMinor = amountMinor,
            feeMinor = effectiveFee,
            accountId = accountId,
            toAccountId = normalizedToAccountId,
            categoryId = normalizedCategoryId,
            subcategoryId = normalizedSubcategoryId,
            note = cleanNote,
            occurredAtEpochMs = occurredAtEpochMs,
            createdAtEpochMs = previous?.createdAtEpochMs ?: nowEpochMs,
            updatedAtEpochMs = nowEpochMs
        )

        val deltas = BalanceCalculator.combinedDeltas(previous, next)
        return when (val result = transactionRepository.saveTransactionWithBalanceDelta(uid, next, deltas)) {
            is AppResult.Success -> AppResult.Success(next)
            is AppResult.Error -> result
        }
    }

    companion object {
        const val MAX_AMOUNT_MINOR: Long = 1_000_000_000_000_000L
        const val MAX_NOTE_LENGTH: Int = 500
    }
}

class DeleteTransactionUseCase(
    private val transactionRepository: TransactionRepository
) {
    suspend operator fun invoke(uid: String, transaction: Transaction): AppResult<Unit> {
        val deltas = BalanceCalculator.combinedDeltas(previous = transaction, next = null)
        return transactionRepository.deleteTransactionWithBalanceDelta(uid, transaction.id, deltas)
    }
}

class RecalculateAccountBalancesUseCase(
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository
) {
    suspend operator fun invoke(uid: String): AppResult<Map<String, Long>> {
        val accountsRes = accountRepository.getAccounts(uid)
        val accounts = when (accountsRes) {
            is AppResult.Success -> accountsRes.data
            is AppResult.Error -> return accountsRes
        }
        val txRes = transactionRepository.getAllTransactions(uid)
        val transactions = when (txRes) {
            is AppResult.Success -> txRes.data
            is AppResult.Error -> return txRes
        }
        val recalculated = BalanceCalculator.recalculateAll(accounts, transactions)
        return when (val updateRes = accountRepository.updateAccountBalances(uid, recalculated)) {
            is AppResult.Success -> AppResult.Success(recalculated)
            is AppResult.Error -> updateRes
        }
    }
}

class CalculateMonthlySummaryUseCase {
    operator fun invoke(
        year: Int,
        month: Int,
        transactions: List<Transaction>,
        categories: List<Category>,
        timeZone: TimeZone = DateTimeFormatter.defaultTimeZone
    ): MonthlySummary {
        val (start, end) = DateTimeFormatter.monthRangeEpochMs(year, month, timeZone)
        val monthTxs = transactions.filter { it.occurredAtEpochMs in start until end }

        var income = 0L
        var expense = 0L
        var transferFee = 0L
        val expenseByCategory = mutableMapOf<String, Long>()

        for (tx in monthTxs) {
            when (tx.type) {
                TransactionType.INCOME -> income += tx.amountMinor
                TransactionType.EXPENSE -> {
                    expense += tx.amountMinor
                    val catId = tx.categoryId ?: "uncategorized"
                    expenseByCategory[catId] = (expenseByCategory[catId] ?: 0L) + tx.amountMinor
                }
                TransactionType.TRANSFER -> {
                    // Transfer tidak dihitung ganda sebagai income/expense; biaya admin dicatat terpisah.
                    transferFee += tx.feeMinor
                }
            }
        }

        val categoryMap = categories.associateBy { it.id }
        val topExpenses = expenseByCategory.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (catId, total) ->
                val cat = categoryMap[catId]
                CategorySpending(
                    categoryId = catId,
                    categoryName = cat?.name ?: "Tanpa Kategori",
                    colorHex = cat?.colorHex ?: "#546E7A",
                    iconKey = cat?.iconKey ?: "category",
                    totalMinor = total,
                    percentage = if (expense > 0L) total.toFloat() / expense.toFloat() else 0f
                )
            }

        return MonthlySummary(
            year = year,
            month = month,
            totalIncomeMinor = income,
            totalExpenseMinor = expense,
            totalTransferFeeMinor = transferFee,
            netCashflowMinor = income - expense - transferFee,
            topExpenseCategories = topExpenses
        )
    }
}

class ClearAllTransactionsUseCase(
    private val transactionRepository: TransactionRepository,
    private val recalculateAccountBalances: RecalculateAccountBalancesUseCase
) {
    suspend operator fun invoke(uid: String): AppResult<Int> {
        val deletedCount = when (val res = transactionRepository.deleteAllTransactions(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val recalcRes = recalculateAccountBalances(uid)
        if (recalcRes is AppResult.Error) return recalcRes
        return AppResult.Success(deletedCount)
    }
}

class ClearAllDataUseCase(
    private val transactionRepository: TransactionRepository
) {
    suspend operator fun invoke(uid: String): AppResult<com.hubmoney.app.domain.model.DeleteAllDataResult> =
        transactionRepository.deleteAllUserData(uid)
}

class DeleteAccountUseCase(
    private val authRepository: com.hubmoney.app.domain.repository.AuthRepository,
    private val transactionRepository: TransactionRepository,
    private val notificationRepository: com.hubmoney.app.domain.repository.NotificationRepository
) {
    suspend operator fun invoke(
        uid: String,
        password: String? = null,
        googleIdToken: String? = null,
        googleAccessToken: String? = null
    ): AppResult<Unit> {
        if (password != null) {
            when (val reauth = authRepository.reauthenticateWithPassword(password)) {
                is AppResult.Error -> return reauth
                is AppResult.Success -> Unit
            }
        } else if (!googleIdToken.isNullOrBlank()) {
            when (val reauth = authRepository.reauthenticateWithGoogleTokens(googleIdToken, googleAccessToken)) {
                is AppResult.Error -> return reauth
                is AppResult.Success -> Unit
            }
        }

        when (val wipe = transactionRepository.deleteUserAccountData(uid)) {
            is AppResult.Error -> return wipe
            is AppResult.Success -> Unit
        }

        notificationRepository.cancelLocalReminder()
        com.hubmoney.app.core.notifications.clearSentBudgetAlertKeys()

        return authRepository.deleteCurrentUserAccount()
    }
}
