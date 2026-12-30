package com.hubmoney.app.presentation.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.core.util.generateId
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.CategoryType
import com.hubmoney.app.domain.model.CategoryWithSubcategories
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.CategoryRepository
import com.hubmoney.app.domain.repository.TransactionRepository
import com.hubmoney.app.domain.usecase.CategoryFilterHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CategoriesUiState(
    val isLoading: Boolean = true,
    val selectedType: CategoryType = CategoryType.EXPENSE,
    val allCategories: List<Category> = emptyList(),
    val allSubcategories: List<Subcategory> = emptyList(),
    val groupedItems: List<CategoryWithSubcategories> = emptyList(),
    val expandedCategoryIds: Set<String> = emptySet(),
    val isSaving: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class CategoriesViewModel(
    private val authRepository: AuthRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CategoriesUiState())
    val uiState: StateFlow<CategoriesUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var currentUid: String? = null

    init {
        viewModelScope.launch {
            authRepository.observeAuthState()
                .flatMapLatest { user ->
                    currentUid = user?.uid
                    if (user == null) {
                        flowOf(emptyList<Category>() to emptyList<Subcategory>())
                    } else {
                        combine(
                            categoryRepository.observeCategories(user.uid),
                            categoryRepository.observeSubcategories(user.uid)
                        ) { cats, subs -> cats to subs }
                    }
                }
                .collect { (cats, subs) ->
                    _uiState.update { state ->
                        val grouped = CategoryFilterHelper.groupByCategory(cats, subs, state.selectedType)
                        state.copy(
                            isLoading = false,
                            allCategories = cats,
                            allSubcategories = subs,
                            groupedItems = grouped
                        )
                    }
                }
        }
    }

    fun selectType(type: CategoryType) {
        _uiState.update { state ->
            state.copy(
                selectedType = type,
                groupedItems = CategoryFilterHelper.groupByCategory(state.allCategories, state.allSubcategories, type)
            )
        }
    }

    fun toggleExpand(categoryId: String) {
        _uiState.update { state ->
            val updated = if (categoryId in state.expandedCategoryIds) {
                state.expandedCategoryIds - categoryId
            } else {
                state.expandedCategoryIds + categoryId
            }
            state.copy(expandedCategoryIds = updated)
        }
    }

    fun saveCategory(
        existing: Category?,
        name: String,
        type: CategoryType,
        iconKey: String,
        colorHex: String,
        isActive: Boolean,
        onSaved: () -> Unit
    ) {
        val uid = currentUid ?: return
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            viewModelScope.launch { _messages.emit("Nama kategori tidak boleh kosong.") }
            return
        }
        val now = currentEpochMs()
        val category = Category(
            id = existing?.id ?: "cat_${generateId()}",
            name = cleanName,
            type = type,
            iconKey = iconKey,
            colorHex = colorHex,
            isActive = isActive,
            sortOrder = existing?.sortOrder ?: _uiState.value.allCategories.count { it.type == type },
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val res = categoryRepository.upsertCategory(uid, category)) {
                is AppResult.Success -> {
                    _messages.emit(if (existing == null) "Kategori ditambahkan." else "Kategori diperbarui.")
                    onSaved()
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isSaving = false) }
        }
    }

    fun toggleCategoryActive(category: Category) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            val next = !category.isActive
            when (val res = categoryRepository.setCategoryActive(uid, category.id, next)) {
                is AppResult.Success -> _messages.emit(
                    if (next) "Kategori '${category.name}' diaktifkan."
                    else "Kategori '${category.name}' dinonaktifkan."
                )
                is AppResult.Error -> _messages.emit(res.message)
            }
        }
    }

    fun deleteCategory(category: Category) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            val hasSubs = _uiState.value.allSubcategories.any { it.categoryId == category.id }
            if (hasSubs) {
                _messages.emit("Kategori masih memiliki subkategori. Nonaktifkan saja atau hapus subkategorinya dulu.")
                return@launch
            }
            when (val hasTx = transactionRepository.hasTransactionsForCategory(uid, category.id)) {
                is AppResult.Success -> {
                    if (hasTx.data) {
                        _messages.emit("Kategori sudah dipakai transaksi. Nonaktifkan saja agar riwayat tetap utuh.")
                        return@launch
                    }
                }
                is AppResult.Error -> {
                    _messages.emit(hasTx.message)
                    return@launch
                }
            }
            when (val res = categoryRepository.deleteCategory(uid, category.id)) {
                is AppResult.Success -> _messages.emit("Kategori '${category.name}' dihapus.")
                is AppResult.Error -> _messages.emit(res.message)
            }
        }
    }

    fun saveSubcategory(
        categoryId: String,
        existing: Subcategory?,
        name: String,
        isActive: Boolean,
        onSaved: () -> Unit
    ) {
        val uid = currentUid ?: return
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            viewModelScope.launch { _messages.emit("Nama subkategori tidak boleh kosong.") }
            return
        }
        val now = currentEpochMs()
        val sub = Subcategory(
            id = existing?.id ?: "sub_${generateId()}",
            categoryId = categoryId,
            name = cleanName,
            iconKey = existing?.iconKey,
            isActive = isActive,
            sortOrder = existing?.sortOrder ?: _uiState.value.allSubcategories.count { it.categoryId == categoryId },
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val res = categoryRepository.upsertSubcategory(uid, sub)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(expandedCategoryIds = it.expandedCategoryIds + categoryId) }
                    _messages.emit(if (existing == null) "Subkategori ditambahkan." else "Subkategori diperbarui.")
                    onSaved()
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isSaving = false) }
        }
    }

    fun toggleSubcategoryActive(subcategory: Subcategory) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            val next = !subcategory.isActive
            when (val res = categoryRepository.setSubcategoryActive(uid, subcategory.id, next)) {
                is AppResult.Success -> _messages.emit(
                    if (next) "Subkategori '${subcategory.name}' diaktifkan."
                    else "Subkategori '${subcategory.name}' dinonaktifkan."
                )
                is AppResult.Error -> _messages.emit(res.message)
            }
        }
    }

    fun deleteSubcategory(subcategory: Subcategory) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            when (val hasTx = transactionRepository.hasTransactionsForSubcategory(uid, subcategory.id)) {
                is AppResult.Success -> {
                    if (hasTx.data) {
                        _messages.emit("Subkategori sudah dipakai transaksi. Nonaktifkan saja agar riwayat tetap utuh.")
                        return@launch
                    }
                }
                is AppResult.Error -> {
                    _messages.emit(hasTx.message)
                    return@launch
                }
            }
            when (val res = categoryRepository.deleteSubcategory(uid, subcategory.id)) {
                is AppResult.Success -> _messages.emit("Subkategori '${subcategory.name}' dihapus.")
                is AppResult.Error -> _messages.emit(res.message)
            }
        }
    }
}
