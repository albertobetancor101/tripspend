package com.tripspend.app.domain.model

import java.math.BigDecimal
import java.time.LocalDate

/** Categorías fijas de gasto. El icono, el color y el texto se asignan en la capa de UI. */
enum class Category { FOOD, TRANSPORT, LODGING, LEISURE, SHOPPING }

/** Un gasto está convertido cuando ya tiene su importe en moneda base y la tasa aplicada. */
enum class ExpenseStatus { CONVERTED, PENDING }

data class Coordinates(val latitude: Double, val longitude: Double)

/**
 * Gasto de viaje. Se guarda la tasa aplicada y su fecha para que el total no cambie
 * aunque la cotización varíe otro día.
 */
data class Expense(
    val id: Long = 0,
    val concept: String,
    val amount: BigDecimal,
    val currency: String,
    val category: Category,
    val date: LocalDate,
    val status: ExpenseStatus,
    /** Moneda en la que está expresado [amountInBase]. */
    val baseCurrency: String,
    val amountInBase: BigDecimal? = null,
    val rate: BigDecimal? = null,
    val rateDate: LocalDate? = null,
    val placeName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
) {
    val coordinates: Coordinates?
        get() = if (latitude != null && longitude != null) Coordinates(latitude, longitude) else null

    val isConverted: Boolean get() = status == ExpenseStatus.CONVERTED && amountInBase != null

    /** Devuelve una copia sin conversión, pendiente de convertir a [base]. */
    fun asPending(base: String): Expense = copy(
        status = ExpenseStatus.PENDING,
        baseCurrency = base,
        amountInBase = null,
        rate = null,
        rateDate = null,
    )
}

data class ExchangeRate(
    val base: String,
    val quote: String,
    val rate: BigDecimal,
    /** Fecha de la cotización que devuelve la API. */
    val date: LocalDate,
)

/** Moneda disponible. El nombre localizado se obtiene en la UI con java.util.Currency. */
data class CurrencyInfo(val code: String, val name: String)
