package com.hubmoney.app.data.repository

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.runAppCatching
import com.hubmoney.app.data.dto.BudgetDto
import com.hubmoney.app.data.dto.toDomain
import com.hubmoney.app.data.dto.toDto
import com.hubmoney.app.domain.model.Budget
import com.hubmoney.app.domain.repository.BudgetRepository
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FirestoreBudgetRepository : BudgetRepository {
    private val firestore by lazy { Firebase.firestore }

    private fun budgetsCollection(uid: String) =
        firestore.collection("users").document(uid).collection("budgets")

    override fun observeBudgets(uid: String): Flow<List<Budget>> =
        budgetsCollection(uid).snapshots.map { snap ->
            snap.documents.map { doc -> doc.data<BudgetDto>().toDomain(doc.id) }
        }

    override suspend fun upsertBudget(uid: String, budget: Budget): AppResult<Unit> =
        runAppCatching("Gagal menyimpan anggaran.") {
            budgetsCollection(uid).document(budget.id).set(budget.toDto(), encodeDefaults = true)
        }

    override suspend fun deleteBudget(uid: String, budgetId: String): AppResult<Unit> =
        runAppCatching("Gagal menghapus anggaran.") {
            budgetsCollection(uid).document(budgetId).delete()
        }
}
