package com.hubmoney.app.domain.usecase

import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.CategoryWithSubcategories
import com.hubmoney.app.domain.model.Subcategory

/**
 * Helper untuk aturan aktif/nonaktif kategori & subkategori.
 * - Transaksi baru hanya menampilkan kategori aktif & subkategori aktif di dalam induk yang aktif.
 * - Menonaktifkan induk TIDAK mengubah flag isActive milik anak.
 * - Saat edit transaksi lama, item yang sedang dipilih tetap ditampilkan meski nonaktif.
 */
object CategoryFilterHelper {
    fun groupByCategory(
        categories: List<Category>,
        subcategories: List<Subcategory>,
        type: CategoryType? = null
    ): List<CategoryWithSubcategories> {
        val subsByCat = subcategories.groupBy { it.categoryId }
        return categories
            .filter { type == null || it.type == type }
            .sortedWith(compareBy<Category> { it.sortOrder }.thenBy { it.name.lowercase() })
            .map { cat ->
                CategoryWithSubcategories(
                    category = cat,
                    subcategories = subsByCat[cat.id].orEmpty()
                        .sortedWith(compareBy<Subcategory> { it.sortOrder }.thenBy { it.name.lowercase() })
                )
            }
    }

    fun pickerCategories(
        categories: List<Category>,
        type: CategoryType,
        currentlySelectedCategoryId: String? = null
    ): List<Category> = categories
        .filter { it.type == type && (it.isActive || it.id == currentlySelectedCategoryId) }
        .sortedWith(compareBy<Category> { !it.isActive }.thenBy { it.sortOrder }.thenBy { it.name.lowercase() })

    fun pickerSubcategories(
        categories: List<Category>,
        subcategories: List<Subcategory>,
        categoryId: String,
        currentlySelectedSubcategoryId: String? = null
    ): List<Subcategory> {
        val parentActive = categories.find { it.id == categoryId }?.isActive ?: false
        return subcategories
            .filter { sub ->
                sub.categoryId == categoryId && (
                    (parentActive && sub.isActive) || sub.id == currentlySelectedSubcategoryId
                    )
            }
            .sortedWith(compareBy<Subcategory> { !it.isActive }.thenBy { it.sortOrder }.thenBy { it.name.lowercase() })
    }
}
