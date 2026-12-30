package com.hubmoney.app.data.repository

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.core.util.runAppCatching
import com.hubmoney.app.data.dto.AccountDto
import com.hubmoney.app.data.dto.toDomain
import com.hubmoney.app.data.dto.toDto
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.repository.AccountRepository
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FirestoreAccountRepository : AccountRepository {
    private val firestore by lazy { Firebase.firestore }

    private fun accountsCollection(uid: String) =
        firestore.collection("users").document(uid).collection("accounts")

    override fun observeAccounts(uid: String): Flow<List<Account>> =
        accountsCollection(uid).snapshots.map { snap ->
            snap.documents.map { doc -> doc.data<AccountDto>().toDomain(doc.id) }
        }

    override suspend fun getAccounts(uid: String): AppResult<List<Account>> =
        runAppCatching("Gagal memuat daftar akun.") {
            accountsCollection(uid).get().documents.map { doc ->
                doc.data<AccountDto>().toDomain(doc.id)
            }
        }

    override suspend fun upsertAccount(uid: String, account: Account): AppResult<Unit> =
        runAppCatching("Gagal menyimpan akun.") {
            accountsCollection(uid).document(account.id).set(account.toDto(), encodeDefaults = true)
        }

    override suspend fun setAccountActive(
        uid: String,
        accountId: String,
        isActive: Boolean
    ): AppResult<Unit> = runAppCatching("Gagal memperbarui status akun.") {
        accountsCollection(uid).document(accountId).update(
            "isActive" to isActive,
            "updatedAtEpochMs" to currentEpochMs()
        )
    }

    override suspend fun deleteAccount(uid: String, accountId: String): AppResult<Unit> =
        runAppCatching("Gagal menghapus akun.") {
            accountsCollection(uid).document(accountId).delete()
        }

    override suspend fun updateAccountBalances(
        uid: String,
        balancesById: Map<String, Long>
    ): AppResult<Unit> = runAppCatching("Gagal menghitung ulang saldo akun.") {
        if (balancesById.isEmpty()) return@runAppCatching
        val now = currentEpochMs()
        balancesById.entries.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (accountId, balance) ->
                val ref = accountsCollection(uid).document(accountId)
                batch.update(
                    ref,
                    "currentBalanceMinor" to balance,
                    "updatedAtEpochMs" to now
                )
            }
            batch.commit()
        }
    }

    companion object {
        private const val BATCH_CHUNK_SIZE = 400
    }
}
