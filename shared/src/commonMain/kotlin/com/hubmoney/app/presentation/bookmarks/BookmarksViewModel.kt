package com.hubmoney.app.presentation.bookmarks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.core.util.generateId
import com.hubmoney.app.domain.model.Account
import com.hubmoney.app.domain.model.Category
import com.hubmoney.app.domain.model.Subcategory
import com.hubmoney.app.domain.model.TransactionBookmark
import com.hubmoney.app.domain.model.TransactionType
import com.hubmoney.app.domain.repository.AccountRepository
import com.hubmoney.app.domain.repository.AuthRepository
import com.hubmoney.app.domain.repository.BookmarkRepository
import com.hubmoney.app.domain.repository.CategoryRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BookmarksUiState(
    val isLoading: Boolean = true,
    val bookmarks: List<TransactionBookmark> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val selectedType: TransactionType? = null,
    val isSaving: Boolean = false
) {
    val filteredBookmarks: List<TransactionBookmark>
        get() = sortBookmarks(
            if (selectedType == null) bookmarks else bookmarks.filter { it.type == selectedType }
        )
}

fun sortBookmarks(bookmarks: List<TransactionBookmark>): List<TransactionBookmark> =
    bookmarks.sortedWith(
        compareByDescending<TransactionBookmark> { it.useCount }
            .thenByDescending { maxOf(it.lastUsedAtEpochMs, it.updatedAtEpochMs) }
            .thenBy { it.title.lowercase() }
    )

private data class BookmarkBundle(
    val accounts: List<Account>,
    val categories: List<Category>,
    val subcategories: List<Subcategory>,
    val bookmarks: List<TransactionBookmark>
)

@OptIn(ExperimentalCoroutinesApi::class)
class BookmarksViewModel(
    private val authRepository: AuthRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val bookmarkRepository: BookmarkRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BookmarksUiState())
    val uiState: StateFlow<BookmarksUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var currentUid: String? = null

    init {
        viewModelScope.launch {
            authRepository.observeAuthState()
                .flatMapLatest { user ->
                    currentUid = user?.uid
                    if (user == null) {
                        flowOf(BookmarkBundle(emptyList(), emptyList(), emptyList(), emptyList()))
                    } else {
                        combine(
                            accountRepository.observeAccounts(user.uid),
                            categoryRepository.observeCategories(user.uid),
                            categoryRepository.observeSubcategories(user.uid),
                            bookmarkRepository.observeBookmarks(user.uid)
                                .catch { err ->
                                    _messages.tryEmit(
                                        err.message ?: "Bookmark belum dapat dimuat. Periksa aturan akses Firestore."
                                    )
                                    emit(emptyList())
                                }
                        ) { accounts, categories, subcategories, bookmarks ->
                            BookmarkBundle(accounts, categories, subcategories, bookmarks)
                        }
                    }
                }
                .collect { bundle ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            accounts = bundle.accounts,
                            categories = bundle.categories,
                            subcategories = bundle.subcategories,
                            bookmarks = bundle.bookmarks
                        )
                    }
                }
        }
    }

    fun selectType(type: TransactionType?) {
        _uiState.update { it.copy(selectedType = type) }
    }

    fun findBookmark(id: String?): TransactionBookmark? =
        if (id == null) null else _uiState.value.bookmarks.find { it.id == id }

    fun saveBookmark(
        existing: TransactionBookmark?,
        title: String,
        type: TransactionType,
        amountMinor: Long,
        feeMinor: Long,
        accountId: String,
        toAccountId: String?,
        categoryId: String?,
        subcategoryId: String?,
        note: String,
        onSaved: () -> Unit = {}
    ) {
        val uid = currentUid ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            viewModelScope.launch { _messages.emit("Nama bookmark wajib diisi.") }
            return
        }
        if (amountMinor <= 0L) {
            viewModelScope.launch { _messages.emit("Nominal harus lebih dari Rp 0.") }
            return
        }
        if (accountId.isBlank()) {
            viewModelScope.launch { _messages.emit("Pilih akun terlebih dahulu.") }
            return
        }
        if (type == TransactionType.TRANSFER && (toAccountId.isNullOrBlank() || toAccountId == accountId)) {
            viewModelScope.launch { _messages.emit("Pilih akun tujuan yang berbeda.") }
            return
        }

        val now = currentEpochMs()
        val bookmark = TransactionBookmark(
            id = existing?.id ?: "bm_${generateId()}",
            title = cleanTitle,
            type = type,
            amountMinor = amountMinor,
            feeMinor = if (type == TransactionType.TRANSFER) feeMinor else 0L,
            accountId = accountId,
            toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null,
            categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
            subcategoryId = if (type == TransactionType.TRANSFER) null else subcategoryId,
            note = note.trim(),
            useCount = existing?.useCount ?: 0,
            lastUsedAtEpochMs = existing?.lastUsedAtEpochMs ?: 0L,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (val res = bookmarkRepository.upsertBookmark(uid, bookmark)) {
                is AppResult.Success -> {
                    _messages.emit(if (existing == null) "Bookmark disimpan." else "Bookmark diperbarui.")
                    onSaved()
                }
                is AppResult.Error -> _messages.emit(res.message)
            }
            _uiState.update { it.copy(isSaving = false) }
        }
    }

    fun markUsed(bookmarkId: String) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            bookmarkRepository.incrementUsage(uid, bookmarkId, currentEpochMs())
        }
    }

    fun deleteBookmark(bookmark: TransactionBookmark) {
        val uid = currentUid ?: return
        viewModelScope.launch {
            when (val res = bookmarkRepository.deleteBookmark(uid, bookmark.id)) {
                is AppResult.Success -> _messages.emit("Bookmark \"${bookmark.title}\" dihapus.")
                is AppResult.Error -> _messages.emit(res.message)
            }
        }
    }
}
