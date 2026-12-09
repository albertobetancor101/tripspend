package com.tripspend.app.fakes

import com.tripspend.app.domain.model.Category
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.domain.model.ExpenseStatus
import java.math.BigDecimal
import java.time.LocalDate

/** Crea gastos de prueba con valores por defecto razonables. */
fun testExpense(
    id: Long = 0,
    category: Category = Category.FOOD,
    amount: String = "10.00",
    currency: String = "USD",
    date: LocalDate = LocalDate.of(2026, 10, 12),
    amountInBase: String? = null,
    baseCurrency: String = "EUR",
) = Expense(
    id = id,
    concept = "Gasto $id",
    amount = BigDecimal(amount),
    currency = currency,
    category = category,
    date = date,
    status = if (amountInBase != null) ExpenseStatus.CONVERTED else ExpenseStatus.PENDING,
    baseCurrency = baseCurrency,
    amountInBase = amountInBase?.let(::BigDecimal),
    rate = amountInBase?.let { BigDecimal("0.926") },
    rateDate = amountInBase?.let { date },
)
