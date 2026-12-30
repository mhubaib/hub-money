package com.hubmoney.app.data.repository

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.core.util.runAppCatching
import com.hubmoney.app.data.dto.CategoryDto
import com.hubmoney.app.data.dto.SubcategoryDto
import com.hubmoney.app.data.dto.toDomain
import com.hubmoney.app.data.dto.toDto
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.repository.CategoryRepository
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FirestoreCategoryRepository : CategoryRepository {
    private val firestore by lazy { Firebase.firestore }

    private fun categoriesCollection(uid: String) =
        firestore.collection("users").document(uid).collection("categories")

    private fun subcategoriesCollection(uid: String) =
        firestore.collection("users").document(uid).collection("subcategories")

    override fun observeCategories(uid: String): Flow<List<Category>> =
        categoriesCollection(uid).snapshots.map { snap ->
            snap.documents.map { doc -> doc.data<CategoryDto>().toDomain(doc.id) }
        }

    override fun observeSubcategories(uid: String): Flow<List<Subcategory>> =
        subcategoriesCollection(uid).snapshots.map { snap ->
            snap.documents.map { doc -> doc.data<SubcategoryDto>().toDomain(doc.id) }
        }

    override suspend fun getCategories(uid: String): AppResult<List<Category>> =
        runAppCatching("Gagal memuat kategori.") {
            categoriesCollection(uid).get().documents.map { doc ->
                doc.data<CategoryDto>().toDomain(doc.id)
            }
        }

    override suspend fun getSubcategories(uid: String): AppResult<List<Subcategory>> =
        runAppCatching("Gagal memuat subkategori.") {
            subcategoriesCollection(uid).get().documents.map { doc ->
                doc.data<SubcategoryDto>().toDomain(doc.id)
            }
        }

    override suspend fun upsertCategory(uid: String, category: Category): AppResult<Unit> =
        runAppCatching("Gagal menyimpan kategori.") {
            categoriesCollection(uid).document(category.id).set(category.toDto(), encodeDefaults = true)
        }

    override suspend fun setCategoryActive(
        uid: String,
        categoryId: String,
        isActive: Boolean
    ): AppResult<Unit> = runAppCatching("Gagal memperbarui status kategori.") {
        categoriesCollection(uid).document(categoryId).update(
            "isActive" to isActive,
            "updatedAtEpochMs" to currentEpochMs()
        )
    }

    override suspend fun deleteCategory(uid: String, categoryId: String): AppResult<Unit> =
        runAppCatching("Gagal menghapus kategori.") {
            categoriesCollection(uid).document(categoryId).delete()
        }

    override suspend fun upsertSubcategory(uid: String, subcategory: Subcategory): AppResult<Unit> =
        runAppCatching("Gagal menyimpan subkategori.") {
            subcategoriesCollection(uid).document(subcategory.id).set(subcategory.toDto(), encodeDefaults = true)
        }

    override suspend fun setSubcategoryActive(
        uid: String,
        subcategoryId: String,
        isActive: Boolean
    ): AppResult<Unit> = runAppCatching("Gagal memperbarui status subkategori.") {
        subcategoriesCollection(uid).document(subcategoryId).update(
            "isActive" to isActive,
            "updatedAtEpochMs" to currentEpochMs()
        )
    }

    override suspend fun deleteSubcategory(uid: String, subcategoryId: String): AppResult<Unit> =
        runAppCatching("Gagal menghapus subkategori.") {
            subcategoriesCollection(uid).document(subcategoryId).delete()
        }
}
