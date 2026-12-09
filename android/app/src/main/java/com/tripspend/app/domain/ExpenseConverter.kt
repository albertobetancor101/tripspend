package com.tripspend.app.domain

import com.tripspend.app.data.remote.ExchangeRateDataSource
import com.tripspend.app.domain.model.DataResult
import com.tripspend.app.domain.model.ExchangeRate
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.domain.model.ExpenseStatus
import com.tripspend.app.domain.model.RemoteError
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.util.Currency
import javax.inject.Inject

/** Resultado de intentar convertir un gasto: si falla, el gasto vuelve como pendiente. */
data class ConversionOutcome(val expense: Expense, val error: RemoteError? = null)

/** Convierte gastos a la moneda base con la tasa de la fecha del gasto. */
class ExpenseConverter @Inject constructor(
    private val rates: ExchangeRateDataSource,
) {

    /** Obtiene la tasa (1 si las monedas coinciden, sin usar la red). */
    suspend fun rateFor(from: String, to: String, date: LocalDate): DataResult<ExchangeRate> =
        if (from == to) {
            DataResult.Success(ExchangeRate(from, to, BigDecimal.ONE, date))
        } else {
            rates.getRate(from, to, date)
        }

    suspend fun convert(expense: Expense, baseCurrency: String): ConversionOutcome =
        when (val result = rateFor(expense.currency, baseCurrency, expense.date)) {
            is DataResult.Success -> ConversionOutcome(applyRate(expense, result.data))
            is DataResult.Failure -> ConversionOutcome(expense.asPending(baseCurrency), result.error)
        }

    companion object {
        /** Aplica una tasa ya conocida y redondea a los decimales de la moneda base. */
        fun applyRate(expense: Expense, rate: ExchangeRate): Expense = expense.copy(
            status = ExpenseStatus.CONVERTED,
            baseCurrency = rate.quote,
            amountInBase = convertAmount(expense.amount, rate.rate, rate.quote),
            rate = rate.rate,
            rateDate = rate.date,
        )

        fun convertAmount(amount: BigDecimal, rate: BigDecimal, quoteCurrency: String): BigDecimal {
            val decimals = runCatching { Currency.getInstance(quoteCurrency).defaultFractionDigits }
                .getOrDefault(2)
                .coerceAtLeast(0)
            return amount.multiply(rate).setScale(decimals, RoundingMode.HALF_UP)
        }
    }
}
