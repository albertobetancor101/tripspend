package com.tripspend.app.ui.common

import androidx.annotation.StringRes

/** Estados comunes de una pantalla: carga, vacío, éxito y error. */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data object Empty : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(@param:StringRes val messageRes: Int) : UiState<Nothing>
}

/** Mensaje de un solo uso para mostrar en un Snackbar. */
data class UiMessage(
    @param:StringRes val textRes: Int,
    val args: List<Any> = emptyList(),
    /** Si no es null, el texto es un plural y este valor elige la forma. */
    val quantity: Int? = null,
)
