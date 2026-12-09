package com.tripspend.app.domain

import com.tripspend.app.domain.model.Category
import com.tripspend.app.domain.model.ExpenseFilter
import com.tripspend.app.fakes.testExpense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class ExpenseCalculatorTest {

    private val expenses = listOf(
        testExpense(id = 1, category = Category.FOOD, amountInBase = "48.15", date = LocalDate.of(2026, 10, 12)),
        testExpense(id = 2, category = Category.TRANSPORT, amountInBase = "25.00", date = LocalDate.of(2026, 10, 12)),
        testExpense(id = 3, category = Category.FOOD, amountInBase = "11.85", date = LocalDate.of(2026, 10, 13)),
        // Pendiente: no suma al total
        testExpense(id = 4, category = Category.FOOD, amountInBase = null, date = LocalDate.of(2026, 10, 14)),
        testExpense(id = 5, category = Category.SHOPPING, amountInBase = "100.00", date = LocalDate.of(2026, 10, 14)),
    )

    @Test
    fun `filtro por categoria devuelve solo esa categoria`() {
        val result = ExpenseCalculator.filter(expenses, ExpenseFilter(category = Category.FOOD))

        assertEquals(listOf(1L, 3L, 4L), result.map { it.id })
        assertTrue(result.all { it.category == Category.FOOD })
    }

    @Test
    fun `filtro por categoria recalcula el total`() {
        val all = ExpenseCalculator.summarize(expenses, "EUR")
        assertEquals(BigDecimal("185.00"), all.total)

        val food = ExpenseCalculator.filter(expenses, ExpenseFilter(category = Category.FOOD))
        val summary = ExpenseCalculator.summarize(food, "EUR")

        assertEquals(BigDecimal("60.00"), summary.total)
        assertEquals(2, summary.convertedCount)
        assertEquals(1, summary.pendingCount)
    }

    @Test
    fun `el total solo suma gastos convertidos a la moneda base actual`() {
        val withOtherBase = expenses + testExpense(id = 6, amountInBase = "999.00", baseCurrency = "GBP")

        val summary = ExpenseCalculator.summarize(withOtherBase, "EUR")

        assertEquals(BigDecimal("185.00"), summary.total)
        assertEquals(2, summary.pendingCount)
    }

    @Test
    fun `filtro por fechas incluye los extremos`() {
        val filter = ExpenseFilter(from = LocalDate.of(2026, 10, 13), to = LocalDate.of(2026, 10, 14))

        val result = ExpenseCalculator.filter(expenses, filter)

        assertEquals(listOf(3L, 4L, 5L), result.map { it.id })
    }

    @Test
    fun `filtro combinado por categoria y fecha`() {
        val filter = ExpenseFilter(category = Category.FOOD, from = LocalDate.of(2026, 10, 13))

        val result = ExpenseCalculator.filter(expenses, filter)

        assertEquals(listOf(3L, 4L), result.map { it.id })
    }

    @Test
    fun `agrupa por dia del mas reciente al mas antiguo con subtotal`() {
        val groups = ExpenseCalculator.groupByDay(expenses, "EUR")

        assertEquals(
            listOf(LocalDate.of(2026, 10, 14), LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 12)),
            groups.map { it.date },
        )
        assertEquals(BigDecimal("73.15"), groups.last().subtotal)
    }
}
