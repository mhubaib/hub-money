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
import dev.gitlive.firebase.auth.EmailAuthProvider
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
        runAuthCatching("Gagal login. Periksa email dan password Anda.") {
            val result = auth.signInWithEmailAndPassword(email, password)
            val user = result.user ?: error("User tidak ditemukan setelah login.")
            user.toDomain()
        }

    override suspend fun registerWithEmail(
        name: String,
        email: String,
        password: String
    ): AppResult<UserProfile> = runAuthCatching("Gagal membuat akun baru.") {
        val result = auth.createUserWithEmailAndPassword(email, password)
        val user = result.user ?: error("Gagal membuat akun.")
        user.updateProfile(displayName = name)
        user.toDomain(overrideName = name)
    }

    override suspend fun signInWithGoogleTokens(
        idToken: String,
        accessToken: String?
    ): AppResult<UserProfile> = runAuthCatching("Gagal masuk dengan Google.") {
        val credential = GoogleAuthProvider.credential(
            idToken = idToken,
            accessToken = accessToken
        )
        val result = auth.signInWithCredential(credential)
        val user = result.user ?: error("Gagal mendapatkan profil Google.")
        user.toDomain()
    }

    override suspend fun sendPasswordReset(email: String): AppResult<Unit> =
        runAuthCatching("Gagal mengirim email reset password.") {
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

    override fun usesPasswordProvider(): Boolean =
        auth.currentUser?.providerData?.any { it.providerId == "password" } == true

    override suspend fun reauthenticateWithPassword(password: String): AppResult<Unit> =
        runAuthCatching("Verifikasi password gagal. Pastikan password Anda benar.") {
            val user = auth.currentUser ?: error("Sesi tidak ditemukan.")
            val email = user.email?.takeIf { it.isNotBlank() } ?: error("Email akun tidak tersedia.")
            val credential = EmailAuthProvider.credential(email = email, password = password)
            user.reauthenticate(credential)
        }

    override suspend fun reauthenticateWithGoogleTokens(
        idToken: String,
        accessToken: String?
    ): AppResult<Unit> = runAuthCatching("Verifikasi ulang Google gagal.") {
        val user = auth.currentUser ?: error("Sesi tidak ditemukan.")
        val credential = GoogleAuthProvider.credential(idToken = idToken, accessToken = accessToken)
        user.reauthenticate(credential)
    }

    override suspend fun deleteCurrentUserAccount(): AppResult<Unit> =
        runAuthCatching("Gagal menghapus akun. Silakan keluar dan masuk kembali lalu coba lagi.") {
            val user = auth.currentUser ?: error("Sesi tidak ditemukan.")
            user.delete()
        }

    private inline fun <T> runAuthCatching(
        defaultMessage: String,
        block: () -> T
    ): AppResult<T> = try {
        AppResult.Success(block())
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        AppResult.Error(mapAuthErrorMessage(e, defaultMessage), e)
    }

    private fun mapAuthErrorMessage(e: Exception, defaultMessage: String): String {
        val raw = e.message.orEmpty().lowercase()
        return when {
            "recent" in raw && "login" in raw ->
                "Demi keamanan, silakan keluar dan masuk kembali terlebih dahulu sebelum menghapus akun."
            "network" in raw ->
                "Koneksi internet bermasalah. Silakan coba lagi."
            "too many" in raw || "too_many" in raw || "blocked" in raw ->
                "Terlalu banyak percobaan. Silakan tunggu beberapa saat lalu coba lagi."
            "already in use" in raw || "email_exists" in raw ->
                "Alamat email sudah terdaftar."
            "weak" in raw && "password" in raw ->
                "Password terlalu lemah. Gunakan kombinasi minimal 8 karakter."
            "invalid" in raw && ("email" in raw || "credential" in raw || "password" in raw) ->
                "Email atau password tidak sesuai."
            "wrong" in raw && "password" in raw ->
                "Password yang Anda masukkan tidak sesuai."
            else -> defaultMessage
        }
    }

    private fun FirebaseUser.toDomain(overrideName: String? = null) = UserProfile(
        uid = uid,
        displayName = overrideName ?: displayName ?: email?.substringBefore("@").orEmpty(),
        email = email.orEmpty(),
        photoUrl = photoURL
    )
}
