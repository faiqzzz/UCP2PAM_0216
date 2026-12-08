package com.example.ternakku.domain.common

/**
 * Representasi type-safe untuk status dan hasil operasi asynchronous
 * antara Repository dan ViewModel.
 */
sealed interface ApiResult<out T> {
    data object Loading : ApiResult<Nothing>

    data class Success<out T>(
        val data: T,
        val message: String? = null
    ) : ApiResult<T>

    data class Error(
        val message: String,
        val httpCode: Int? = null,
        val isUnauthorized: Boolean = false
    ) : ApiResult<Nothing>
}
