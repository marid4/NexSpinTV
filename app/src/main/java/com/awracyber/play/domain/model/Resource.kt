package com.awracyber.play.domain.model

sealed interface Resource<out T> {
    data object Loading : Resource<Nothing>
    data class Success<T>(val data: T, val isFromFallback: Boolean = false) : Resource<T>
    data object Empty : Resource<Nothing>
    data class Error(val message: String, val throwable: Throwable? = null) : Resource<Nothing>
}
