package com.dryaqeen.app.core.common

/**
 * Typed outcome wrapper used across data, domain, and presentation layers.
 */
sealed interface AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>
    data class Error(
        val messageAr: String,
        val cause: Throwable? = null,
        val code: ErrorCode = ErrorCode.UNKNOWN,
    ) : AppResult<Nothing>
}

enum class ErrorCode {
    UNKNOWN,
    IO,
    NOT_FOUND,
    PERMISSION_DENIED,
    INVALID_FORMAT,
    NETWORK_UNAVAILABLE,
    AUTH_FAILED,
    QUOTA_EXCEEDED,
    TIMEOUT,
    INVALID_RESPONSE,
    MISSING_API_KEY,
    CANCELLED,
    OCR_UNAVAILABLE,
    RECORDING_FAILED,
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(value))
    is AppResult.Error -> this
}

inline fun <T> AppResult<T>.onSuccess(block: (T) -> Unit): AppResult<T> {
    if (this is AppResult.Success) block(value)
    return this
}

inline fun <T> AppResult<T>.onError(block: (AppResult.Error) -> Unit): AppResult<T> {
    if (this is AppResult.Error) block(this)
    return this
}
