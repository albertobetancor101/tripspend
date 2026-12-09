package com.tripspend.app.domain

import com.tripspend.app.domain.model.Expense
import com.tripspend.app.domain.model.ExpenseFilter
import java.math.BigDecimal
import java.time.LocalDate

/** Total del viaje: solo suma gastos convertidos a la moneda base actual. */
data class ExpenseSummary(
    val baseCurrency: String,
    val total: BigDecimal,
    val convertedCount: Int,
    val pendingCount: Int,
)

data class DayGroup(
    val date: LocalDate,
    val expenses: List<Expense>,
    val subtotal: BigDecimal,
)

/** Operaciones puras sobre listas de gastos (sin Android), fáciles de probar. */
object ExpenseCalculator {

    fun filter(expenses: List<Expense>, filter: ExpenseFilter): List<Expense> =
        expenses.filter(filter::matches)

    fun summarize(expenses: List<Expense>, baseCurrency: String): ExpenseSummary {
        val converted = expenses.filter { it.isConverted && it.baseCurrency == baseCurrency }
        return ExpenseSummary(
            baseCurrency = baseCurrency,
            total = converted.fold(BigDecimal.ZERO) { acc, e -> acc + e.amountInBase!! },
            convertedCount = converted.size,
            pendingCount = expenses.size - converted.size,
        )
    }

    /** Agrupa por día, del más reciente al más antiguo. */
    fun groupByDay(expenses: List<Expense>, baseCurrency: String): List<DayGroup> =
        expenses.groupBy { it.date }
            .toSortedMap(compareByDescending { it })
            .map { (date, items) ->
                DayGroup(date, items, summarize(items, baseCurrency).total)
            }
}
