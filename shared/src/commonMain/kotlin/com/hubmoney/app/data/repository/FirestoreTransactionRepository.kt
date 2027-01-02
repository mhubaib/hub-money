package com.hubmoney.app.data.repository

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.core.util.runAppCatching
import com.hubmoney.app.data.dto.TransactionDto
import com.hubmoney.app.data.dto.toDomain
import com.hubmoney.app.data.dto.toDto
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.DeleteAllDataResult
import com.hubmoney.app.domain.model.ImportMode
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.Transaction
import com.hubmoney.app.domain.repository.TransactionRepository
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.DocumentReference
import dev.gitlive.firebase.firestore.FieldValue
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FirestoreTransactionRepository : TransactionRepository {
    private val firestore by lazy { Firebase.firestore }

    private fun userDoc(uid: String) = firestore.collection("users").document(uid)
    private fun accountsCollection(uid: String) = userDoc(uid).collection("accounts")
    private fun categoriesCollection(uid: String) = userDoc(uid).collection("categories")
    private fun subcategoriesCollection(uid: String) = userDoc(uid).collection("subcategories")
    private fun transactionsCollection(uid: String) = userDoc(uid).collection("transactions")

    override fun observeTransactions(uid: String): Flow<List<Transaction>> =
        transactionsCollection(uid).snapshots.map { snap ->
            snap.documents.map { doc -> doc.data<TransactionDto>().toDomain(doc.id) }
        }

    override fun observeTransactionsInRange(
        uid: String,
        startEpochMs: Long,
        endEpochMs: Long
    ): Flow<List<Transaction>> =
        transactionsCollection(uid)
            .where { "occurredAtEpochMs" greaterThanOrEqualTo startEpochMs }
            .where { "occurredAtEpochMs" lessThan endEpochMs }
            .snapshots
            .map { snap ->
                snap.documents.map { doc -> doc.data<TransactionDto>().toDomain(doc.id) }
            }

    override suspend fun getAllTransactions(uid: String): AppResult<List<Transaction>> =
        runAppCatching("Gagal memuat transaksi.") {
            transactionsCollection(uid).get().documents.map { doc ->
                doc.data<TransactionDto>().toDomain(doc.id)
            }
        }

    override suspend fun hasTransactionsForAccount(uid: String, accountId: String): AppResult<Boolean> =
        runAppCatching("Gagal memeriksa riwayat transaksi akun.") {
            val asSource = transactionsCollection(uid)
                .where { "accountId" equalTo accountId }
                .limit(1)
                .get()
            if (asSource.documents.isNotEmpty()) return@runAppCatching true
            val asTarget = transactionsCollection(uid)
                .where { "toAccountId" equalTo accountId }
                .limit(1)
                .get()
            asTarget.documents.isNotEmpty()
        }

    override suspend fun hasTransactionsForCategory(uid: String, categoryId: String): AppResult<Boolean> =
        runAppCatching("Gagal memeriksa riwayat transaksi kategori.") {
            transactionsCollection(uid)
                .where { "categoryId" equalTo categoryId }
                .limit(1)
                .get()
                .documents
                .isNotEmpty()
        }

    override suspend fun hasTransactionsForSubcategory(uid: String, subcategoryId: String): AppResult<Boolean> =
        runAppCatching("Gagal memeriksa riwayat transaksi subkategori.") {
            transactionsCollection(uid)
                .where { "subcategoryId" equalTo subcategoryId }
                .limit(1)
                .get()
                .documents
                .isNotEmpty()
        }

    override suspend fun saveTransactionWithBalanceDelta(
        uid: String,
        transaction: Transaction,
        balanceDeltas: Map<String, Long>
    ): AppResult<Unit> = runAppCatching("Gagal menyimpan transaksi.") {
        val now = currentEpochMs()
        val batch = firestore.batch()
        batch.set(
            transactionsCollection(uid).document(transaction.id),
            transaction.toDto(),
            encodeDefaults = true
        )
        balanceDeltas.forEach { (accountId, delta) ->
            if (delta != 0L) {
                batch.update(
                    accountsCollection(uid).document(accountId),
                    "currentBalanceMinor" to incrementValue(delta),
                    "updatedAtEpochMs" to now
                )
            }
        }
        batch.commit()
    }

    override suspend fun deleteTransactionWithBalanceDelta(
        uid: String,
        transactionId: String,
        balanceDeltas: Map<String, Long>
    ): AppResult<Unit> = runAppCatching("Gagal menghapus transaksi.") {
        val now = currentEpochMs()
        val batch = firestore.batch()
        batch.delete(transactionsCollection(uid).document(transactionId))
        balanceDeltas.forEach { (accountId, delta) ->
            if (delta != 0L) {
                batch.update(
                    accountsCollection(uid).document(accountId),
                    "currentBalanceMinor" to incrementValue(delta),
                    "updatedAtEpochMs" to now
                )
            }
        }
        batch.commit()
    }

    override suspend fun batchImportData(
        uid: String,
        mode: ImportMode,
        accounts: List<Account>,
        categories: List<Category>,
        subcategories: List<Subcategory>,
        transactions: List<Transaction>
    ): AppResult<Unit> = runAppCatching("Gagal mengimpor data ke Firestore.") {
        // Saat REPLACE, jalankan seluruh batch DELETE sampai selesai terlebih dahulu
        // agar tidak ada risiko tabrakan ID atau state parsial dengan dokumen baru.
        if (mode == ImportMode.REPLACE) {
            val deleteOps = mutableListOf<BatchOp.Delete>()
            listOf(
                transactionsCollection(uid),
                subcategoriesCollection(uid),
                categoriesCollection(uid),
                accountsCollection(uid)
            ).forEach { col ->
                col.get().documents.forEach { doc ->
                    deleteOps += BatchOp.Delete(col.document(doc.id))
                }
            }
            commitBatchOps(deleteOps)
        }

        val setOps = mutableListOf<BatchOp.SetData>()
        accounts.forEach { account ->
            setOps += BatchOp.SetData(accountsCollection(uid).document(account.id), account.toDto())
        }
        categories.forEach { category ->
            setOps += BatchOp.SetData(categoriesCollection(uid).document(category.id), category.toDto())
        }
        subcategories.forEach { sub ->
            setOps += BatchOp.SetData(subcategoriesCollection(uid).document(sub.id), sub.toDto())
        }
        transactions.forEach { tx ->
            setOps += BatchOp.SetData(transactionsCollection(uid).document(tx.id), tx.toDto())
        }
        commitBatchOps(setOps)
    }

    override suspend fun deleteAllTransactions(uid: String): AppResult<Int> =
        runAppCatching("Gagal menghapus seluruh transaksi.") {
            val col = transactionsCollection(uid)
            val docs = col.get().documents
            commitBatchOps(docs.map { BatchOp.Delete(col.document(it.id)) })
            docs.size
        }

    override suspend fun deleteAllUserData(uid: String): AppResult<DeleteAllDataResult> =
        runAppCatching("Gagal menghapus seluruh data.") {
            val txCol = transactionsCollection(uid)
            val subCol = subcategoriesCollection(uid)
            val catCol = categoriesCollection(uid)
            val accCol = accountsCollection(uid)
            val budgetCol = userDoc(uid).collection("budgets")
            val bookmarkCol = userDoc(uid).collection("bookmarks")
            val deviceCol = userDoc(uid).collection("devices")

            val txDocs = txCol.get().documents
            val subDocs = subCol.get().documents
            val catDocs = catCol.get().documents
            val accDocs = accCol.get().documents
            val budgetDocs = budgetCol.get().documents
            val bookmarkDocs = bookmarkCol.get().documents
            val deviceDocs = deviceCol.get().documents

            val deleteOps = buildList {
                txDocs.forEach { add(BatchOp.Delete(txCol.document(it.id))) }
                subDocs.forEach { add(BatchOp.Delete(subCol.document(it.id))) }
                catDocs.forEach { add(BatchOp.Delete(catCol.document(it.id))) }
                accDocs.forEach { add(BatchOp.Delete(accCol.document(it.id))) }
                budgetDocs.forEach { add(BatchOp.Delete(budgetCol.document(it.id))) }
                bookmarkDocs.forEach { add(BatchOp.Delete(bookmarkCol.document(it.id))) }
                deviceDocs.forEach { add(BatchOp.Delete(deviceCol.document(it.id))) }
            }
            commitBatchOps(deleteOps)

            DeleteAllDataResult(
                deletedAccounts = accDocs.size,
                deletedCategories = catDocs.size,
                deletedSubcategories = subDocs.size,
                deletedTransactions = txDocs.size,
                deletedBudgets = budgetDocs.size,
                deletedBookmarks = bookmarkDocs.size
            )
        }

    override suspend fun deleteUserAccountData(uid: String): AppResult<Unit> =
        runAppCatching("Gagal menghapus seluruh data akun.") {
            val res = deleteAllUserData(uid)
            if (res is AppResult.Error) throw res.cause ?: IllegalStateException(res.message)
            userDoc(uid).delete()
        }

    private suspend fun commitBatchOps(ops: List<BatchOp>) {
        ops.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { op ->
                when (op) {
                    is BatchOp.Delete -> batch.delete(op.ref)
                    is BatchOp.SetData -> batch.set(op.ref, op.data, encodeDefaults = true)
                }
            }
            batch.commit()
        }
    }

    private sealed interface BatchOp {
        data class Delete(val ref: DocumentReference) : BatchOp
        data class SetData(val ref: DocumentReference, val data: Any) : BatchOp
    }

    private fun incrementValue(delta: Long): FieldValue =
        if (delta in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
            FieldValue.increment(delta.toInt())
        } else {
            FieldValue.increment(delta.toDouble())
        }

    companion object {
        const val BATCH_CHUNK_SIZE = 400
    }
}
