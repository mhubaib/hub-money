package com.hubmoney.app.data.repository

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.runAppCatching
import com.hubmoney.app.data.dto.TransactionBookmarkDto
import com.hubmoney.app.data.dto.toDomain
import com.hubmoney.app.data.dto.toDto
import com.hubmoney.app.domain.model.TransactionBookmark
import com.hubmoney.app.domain.repository.BookmarkRepository
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.FieldValue
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FirestoreBookmarkRepository : BookmarkRepository {
    private val firestore by lazy { Firebase.firestore }

    private fun bookmarksCollection(uid: String) =
        firestore.collection("users").document(uid).collection("bookmarks")

    override fun observeBookmarks(uid: String): Flow<List<TransactionBookmark>> =
        bookmarksCollection(uid).snapshots.map { snap ->
            snap.documents.map { doc -> doc.data<TransactionBookmarkDto>().toDomain(doc.id) }
        }

    override suspend fun upsertBookmark(uid: String, bookmark: TransactionBookmark): AppResult<Unit> =
        runAppCatching("Gagal menyimpan bookmark transaksi.") {
            bookmarksCollection(uid).document(bookmark.id).set(bookmark.toDto(), encodeDefaults = true)
        }

    override suspend fun incrementUsage(
        uid: String,
        bookmarkId: String,
        usedAtEpochMs: Long
    ): AppResult<Unit> = runAppCatching("Gagal memperbarui pemakaian bookmark.") {
        bookmarksCollection(uid).document(bookmarkId).update(
            "useCount" to FieldValue.increment(1),
            "lastUsedAtEpochMs" to usedAtEpochMs,
            "updatedAtEpochMs" to usedAtEpochMs
        )
    }

    override suspend fun deleteBookmark(uid: String, bookmarkId: String): AppResult<Unit> =
        runAppCatching("Gagal menghapus bookmark transaksi.") {
            bookmarksCollection(uid).document(bookmarkId).delete()
        }
}
