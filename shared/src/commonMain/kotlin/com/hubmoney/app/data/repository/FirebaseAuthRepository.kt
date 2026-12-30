package com.hubmoney.app.data.repository

import com.hubmoney.app.core.util.AppResult
import com.hubmoney.app.core.util.currentEpochMs
import com.hubmoney.app.core.util.runAppCatching
import com.hubmoney.app.data.dto.UserProfileDto
import com.hubmoney.app.data.dto.toDomain
import com.hubmoney.app.data.dto.toDto
import com.hubmoney.app.domain.model.DefaultSeedData
import com.hubmoney.app.domain.model.UserProfile
import com.hubmoney.app.domain.repository.AuthRepository
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.FirebaseUser
import dev.gitlive.firebase.auth.GoogleAuthProvider
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FirebaseAuthRepository : AuthRepository {
    private val auth by lazy { Firebase.auth }
    private val firestore by lazy { Firebase.firestore }

    override fun observeAuthState(): Flow<UserProfile?> =
        auth.authStateChanged.map { user -> user?.toDomain() }

    override suspend fun currentUser(): UserProfile? = auth.currentUser?.toDomain()

    override suspend fun signInWithEmail(email: String, password: String): AppResult<UserProfile> =
        runAppCatching("Gagal login. Periksa email dan password Anda.") {
            val result = auth.signInWithEmailAndPassword(email, password)
            val user = result.user ?: error("User tidak ditemukan setelah login.")
            user.toDomain()
        }

    override suspend fun registerWithEmail(
        name: String,
        email: String,
        password: String
    ): AppResult<UserProfile> = runAppCatching("Gagal membuat akun baru.") {
        val result = auth.createUserWithEmailAndPassword(email, password)
        val user = result.user ?: error("Gagal membuat akun.")
        user.updateProfile(displayName = name)
        user.toDomain(overrideName = name)
    }

    override suspend fun signInWithGoogleTokens(
        idToken: String,
        accessToken: String?
    ): AppResult<UserProfile> = runAppCatching("Gagal masuk dengan Google.") {
        val credential = GoogleAuthProvider.credential(
            idToken = idToken,
            accessToken = accessToken
        )
        val result = auth.signInWithCredential(credential)
        val user = result.user ?: error("Gagal mendapatkan profil Google.")
        user.toDomain()
    }

    override suspend fun sendPasswordReset(email: String): AppResult<Unit> =
        runAppCatching("Gagal mengirim email reset password.") {
            auth.sendPasswordResetEmail(email)
        }

    override suspend fun ensureUserProfileInitialized(user: UserProfile): AppResult<Unit> =
        runAppCatching("Gagal menyiapkan data awal pengguna.") {
            val userRef = firestore.collection("users").document(user.uid)
            val snapshot = userRef.get()
            val now = currentEpochMs()

            if (snapshot.exists) {
                val existing = snapshot.data<UserProfileDto>().toDomain(user.uid)
                if (existing.seededAtEpochMs != null) {
                    return@runAppCatching
                }
            }

            // Seed default account + income/expense categories + subcategories sekali secara atomik.
            val batch = firestore.batch()
            val profile = user.copy(
                currency = "IDR",
                seededAtEpochMs = now,
                createdAtEpochMs = if (snapshot.exists) user.createdAtEpochMs else now,
                updatedAtEpochMs = now
            )
            batch.set(userRef, profile.toDto(), encodeDefaults = true)

            DefaultSeedData.defaultAccounts(now).forEach { account ->
                val ref = userRef.collection("accounts").document(account.id)
                batch.set(ref, account.toDto(), encodeDefaults = true)
            }

            val (categories, subcategories) = DefaultSeedData.defaultCategories(now)
            categories.forEach { category ->
                val ref = userRef.collection("categories").document(category.id)
                batch.set(ref, category.toDto(), encodeDefaults = true)
            }
            subcategories.forEach { sub ->
                val ref = userRef.collection("subcategories").document(sub.id)
                batch.set(ref, sub.toDto(), encodeDefaults = true)
            }

            batch.commit()
        }

    override suspend fun signOut(): AppResult<Unit> =
        runAppCatching("Gagal keluar dari akun.") {
            auth.signOut()
        }

    private fun FirebaseUser.toDomain(overrideName: String? = null) = UserProfile(
        uid = uid,
        displayName = overrideName ?: displayName ?: email?.substringBefore("@").orEmpty(),
        email = email.orEmpty(),
        photoUrl = photoURL
    )
}
