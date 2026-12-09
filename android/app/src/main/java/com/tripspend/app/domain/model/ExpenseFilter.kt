package com.tripspend.app.domain.model

import java.time.LocalDate

/** Filtro activo de la lista y del mapa. Los campos nulos no filtran. */
data class ExpenseFilter(
    val category: Category? = null,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
) {
    val isActive: Boolean get() = category != null || from != null || to != null

    fun matches(expense: Expense): Boolean =
        (category == null || expense.category == category) &&
            (from == null || !expense.date.isBefore(from)) &&
            (to == null || !expense.date.isAfter(to))
}
