package com.hubmoney.app.core.util

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(val message: String, val cause: Throwable? = null) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Error -> this
}

inline fun <T> AppResult<T>.onSuccess(action: (T) -> Unit): AppResult<T> = apply {
    if (this is AppResult.Success) action(data)
}

inline fun <T> AppResult<T>.onError(action: (AppResult.Error) -> Unit): AppResult<T> = apply {
    if (this is AppResult.Error) action(this)
}

inline fun <T> runAppCatching(
    defaultMessage: String = "Terjadi kesalahan. Silakan coba lagi.",
    block: () -> T
): AppResult<T> = try {
    AppResult.Success(block())
} catch (e: Exception) {
    if (e is kotlinx.coroutines.CancellationException) throw e
    AppResult.Error(e.message?.takeIf { it.isNotBlank() } ?: defaultMessage, e)
}
