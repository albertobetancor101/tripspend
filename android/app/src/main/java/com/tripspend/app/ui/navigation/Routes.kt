package com.tripspend.app.ui.navigation

import kotlinx.serialization.Serializable

/** Rutas con tipo de Navigation Compose. */
@Serializable data object ExpensesRoute
@Serializable data object MapRoute
@Serializable data object SettingsRoute

@Serializable data class ExpenseDetailRoute(val id: Long)

/** id = -1 para un gasto nuevo. */
@Serializable data class ExpenseFormRoute(val id: Long = NEW_EXPENSE_ID) {
    companion object {
        const val NEW_EXPENSE_ID = -1L
    }
}
