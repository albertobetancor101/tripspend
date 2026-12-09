package com.tripspend.app.domain.model

/** Errores posibles al consultar la API de divisas. */
enum class RemoteError {
    NO_CONNECTION,
    TIMEOUT,
    /** HTTP 400: petición mal formada. */
    BAD_REQUEST,
    /** HTTP 404: no hay cotización para esa fecha o par. */
    NOT_FOUND,
    /** HTTP 422: moneda o fecha no válidas. */
    INVALID_INPUT,
    SERVER,
    UNKNOWN,
}

/** Resultado de una operación remota sin usar excepciones en las capas superiores. */
sealed interface DataResult<out T> {
    data class Success<T>(val data: T) : DataResult<T>
    data class Failure(val error: RemoteError) : DataResult<Nothing>
}
