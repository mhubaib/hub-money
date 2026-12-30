package com.hubmoney.app.domain.usecase

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.data.codec.CsvTransactionCodec
import com.hubmoney.app.data.codec.JsonBackupCodec
import com.hubmoney.app.domain.model.BackupPayload
import com.hubmoney.app.domain.model.CURRENT_SCHEMA_VERSION
import com.hubmoney.app.domain.model.ImportMode
import com.hubmoney.app.domain.model.ImportPreview
import com.hubmoney.app.domain.model.ImportResult
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.CategoryRepository
import com.hubmoney.app.domain.repository.TransactionRepository

class ExportBackupJsonUseCase(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val codec: JsonBackupCodec
) {
    suspend operator fun invoke(uid: String, nowEpochMs: Long = currentEpochMs()): AppResult<String> {
        val accounts = when (val res = accountRepository.getAccounts(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val categories = when (val res = categoryRepository.getCategories(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val subcategories = when (val res = categoryRepository.getSubcategories(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val transactions = when (val res = transactionRepository.getAllTransactions(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val payload = BackupPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            appName = "Hub Money",
            currency = "IDR",
            exportedAtEpochMs = nowEpochMs,
            accounts = accounts,
            categories = categories,
            subcategories = subcategories,
            transactions = transactions
        )
        return AppResult.Success(codec.encode(payload))
    }
}

class ExportTransactionsCsvUseCase(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val codec: CsvTransactionCodec
) {
    suspend operator fun invoke(uid: String): AppResult<String> {
        val accounts = when (val res = accountRepository.getAccounts(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val categories = when (val res = categoryRepository.getCategories(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val subcategories = when (val res = categoryRepository.getSubcategories(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        val transactions = when (val res = transactionRepository.getAllTransactions(uid)) {
            is AppResult.Success -> res.data
            is AppResult.Error -> return res
        }
        return AppResult.Success(codec.encode(transactions, accounts, categories, subcategories))
    }
}

class PreviewBackupImportUseCase(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val codec: JsonBackupCodec
) {
    suspend operator fun invoke(uid: String, rawJson: String): AppResult<ImportPreview> {
        val payload = when (val parsed = codec.decodeAndValidate(rawJson)) {
            is AppResult.Success -> parsed.data
            is AppResult.Error -> return parsed
        }
        val existingAccIds = when (val res = accountRepository.getAccounts(uid)) {
            is AppResult.Success -> res.data.map { it.id }.toSet()
            is AppResult.Error -> return res
        }
        val existingCatIds = when (val res = categoryRepository.getCategories(uid)) {
            is AppResult.Success -> res.data.map { it.id }.toSet()
            is AppResult.Error -> return res
        }
        val existingSubIds = when (val res = categoryRepository.getSubcategories(uid)) {
            is AppResult.Success -> res.data.map { it.id }.toSet()
            is AppResult.Error -> return res
        }
        val existingTxIds = when (val res = transactionRepository.getAllTransactions(uid)) {
            is AppResult.Success -> res.data.map { it.id }.toSet()
            is AppResult.Error -> return res
        }

        val warnings = mutableListOf<String>()
        if (payload.transactions.isEmpty()) {
            warnings += "File backup tidak memiliki data transaksi."
        }
        val inactiveCats = payload.categories.count { !it.isActive }
        if (inactiveCats > 0) {
            warnings += "$inactiveCats kategori nonaktif akan tetap dipertahankan statusnya."
        }

        return AppResult.Success(
            ImportPreview(
                payload = payload,
                newAccountsCount = payload.accounts.count { it.id !in existingAccIds },
                skippedAccountsCount = payload.accounts.count { it.id in existingAccIds },
                newCategoriesCount = payload.categories.count { it.id !in existingCatIds },
                skippedCategoriesCount = payload.categories.count { it.id in existingCatIds },
                newSubcategoriesCount = payload.subcategories.count { it.id !in existingSubIds },
                skippedSubcategoriesCount = payload.subcategories.count { it.id in existingSubIds },
                newTransactionsCount = payload.transactions.count { it.id !in existingTxIds },
                skippedTransactionsCount = payload.transactions.count { it.id in existingTxIds },
                warnings = warnings
            )
        )
    }
}

class ExecuteBackupImportUseCase(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val recalculateBalances: RecalculateAccountBalancesUseCase
) {
    suspend operator fun invoke(
        uid: String,
        preview: ImportPreview,
        mode: ImportMode
    ): AppResult<ImportResult> {
        val payload = preview.payload
        val (accountsToWrite, catsToWrite, subsToWrite, txsToWrite, skipped) = when (mode) {
            ImportMode.REPLACE -> ImportPlan(
                payload.accounts,
                payload.categories,
                payload.subcategories,
                payload.transactions,
                0
            )
            ImportMode.MERGE -> {
                val existingAccIds = when (val res = accountRepository.getAccounts(uid)) {
                    is AppResult.Success -> res.data.map { it.id }.toSet()
                    is AppResult.Error -> return res
                }
                val existingCatIds = when (val res = categoryRepository.getCategories(uid)) {
                    is AppResult.Success -> res.data.map { it.id }.toSet()
                    is AppResult.Error -> return res
                }
                val existingSubIds = when (val res = categoryRepository.getSubcategories(uid)) {
                    is AppResult.Success -> res.data.map { it.id }.toSet()
                    is AppResult.Error -> return res
                }
                val existingTxIds = when (val res = transactionRepository.getAllTransactions(uid)) {
                    is AppResult.Success -> res.data.map { it.id }.toSet()
                    is AppResult.Error -> return res
                }
                val newAccs = payload.accounts.filter { it.id !in existingAccIds }
                val newCats = payload.categories.filter { it.id !in existingCatIds }
                val newSubs = payload.subcategories.filter { it.id !in existingSubIds }
                val newTxs = payload.transactions.filter { it.id !in existingTxIds }
                val skippedCount = (payload.accounts.size - newAccs.size) +
                    (payload.categories.size - newCats.size) +
                    (payload.subcategories.size - newSubs.size) +
                    (payload.transactions.size - newTxs.size)
                ImportPlan(newAccs, newCats, newSubs, newTxs, skippedCount)
            }
        }

        val writeRes = transactionRepository.batchImportData(
            uid = uid,
            mode = mode,
            accounts = accountsToWrite,
            categories = catsToWrite,
            subcategories = subsToWrite,
            transactions = txsToWrite
        )
        if (writeRes is AppResult.Error) return writeRes

        val recalcRes = recalculateBalances(uid)
        if (recalcRes is AppResult.Error) return recalcRes

        return AppResult.Success(
            ImportResult(
                mode = mode,
                importedAccounts = accountsToWrite.size,
                importedCategories = catsToWrite.size,
                importedSubcategories = subsToWrite.size,
                importedTransactions = txsToWrite.size,
                skippedItems = skipped
            )
        )
    }

    private data class ImportPlan(
        val accounts: List<com.hubmoney.app.domain.model.Account>,
        val categories: List<com.hubmoney.app.domain.model.Category>,
        val subcategories: List<com.hubmoney.app.domain.model.Subcategory>,
        val transactions: List<com.hubmoney.app.domain.model.Transaction>,
        val skipped: Int
    )
}
