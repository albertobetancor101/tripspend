package com.tripspend.app.data.repository

import com.tripspend.app.domain.model.ExpenseFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Filtro activo compartido entre la lista de gastos y el mapa (solo en memoria). */
@Singleton
class FilterRepository @Inject constructor() {
    private val _filter = MutableStateFlow(ExpenseFilter())
    val filter: StateFlow<ExpenseFilter> = _filter.asStateFlow()

    fun update(filter: ExpenseFilter) {
        _filter.value = filter
    }

    fun clear() = update(ExpenseFilter())
}
