package com.tripspend.app.domain

import com.tripspend.app.domain.model.Category
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.domain.model.ExpenseStatus
import com.tripspend.app.domain.model.RemoteError
import com.tripspend.app.fakes.FakeExchangeRateDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class ExpenseConverterTest {

    private val date = LocalDate.of(2026, 10, 12)

    private fun expense(amount: String = "52.00", currency: String = "USD") = Expense(
        concept = "Cena",
        amount = BigDecimal(amount),
        currency = currency,
        category = Category.FOOD,
        date = date,
        status = ExpenseStatus.PENDING,
        baseCurrency = "EUR",
    )

    @Test
    fun `52 USD con tasa 0,926 resulta 48,15 EUR`() = runTest {
        val converter = ExpenseConverter(FakeExchangeRateDataSource(rate = BigDecimal("0.926")))

        val outcome = converter.convert(expense(), "EUR")

        assertNull(outcome.error)
        assertEquals(ExpenseStatus.CONVERTED, outcome.expense.status)
        assertEquals(BigDecimal("48.15"), outcome.expense.amountInBase)
        assertEquals(BigDecimal("0.926"), outcome.expense.rate)
        assertEquals(date, outcome.expense.rateDate)
        assertEquals("EUR", outcome.expense.baseCurrency)
    }

    @Test
    fun `si el servicio falla el gasto queda pendiente`() = runTest {
        val converter = ExpenseConverter(FakeExchangeRateDataSource(error = RemoteError.NO_CONNECTION))

        val outcome = converter.convert(expense(), "EUR")

        assertEquals(RemoteError.NO_CONNECTION, outcome.error)
        assertEquals(ExpenseStatus.PENDING, outcome.expense.status)
        assertNull(outcome.expense.amountInBase)
        assertNull(outcome.expense.rate)
        // Los datos introducidos por el usuario se conservan
        assertEquals(BigDecimal("52.00"), outcome.expense.amount)
        assertEquals("USD", outcome.expense.currency)
    }

    @Test
    fun `misma moneda que la base no llama al servicio`() = runTest {
        val fake = FakeExchangeRateDataSource(error = RemoteError.NO_CONNECTION)
        val converter = ExpenseConverter(fake)

        val outcome = converter.convert(expense(currency = "EUR"), "EUR")

        assertEquals(0, fake.calls)
        assertEquals(ExpenseStatus.CONVERTED, outcome.expense.status)
        assertEquals(BigDecimal("52.00"), outcome.expense.amountInBase)
    }

    @Test
    fun `el redondeo usa los decimales de la moneda base`() {
        assertEquals(
            BigDecimal("7250"),
            ExpenseConverter.convertAmount(BigDecimal("52.00"), BigDecimal("139.42"), "JPY"),
        )
    }
}
