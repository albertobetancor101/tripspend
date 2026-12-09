package com.tripspend.app.fakes

import com.tripspend.app.data.remote.ExchangeRateDataSource
import com.tripspend.app.domain.model.CurrencyInfo
import com.tripspend.app.domain.model.DataResult
import com.tripspend.app.domain.model.ExchangeRate
import com.tripspend.app.domain.model.RemoteError
import java.math.BigDecimal
import java.time.LocalDate

/** Servicio de divisas falso: devuelve una tasa fija o un error, sin red. */
class FakeExchangeRateDataSource(
    var rate: BigDecimal = BigDecimal("0.926"),
    var error: RemoteError? = null,
) : ExchangeRateDataSource {

    var calls = 0
        private set

    override suspend fun getRate(base: String, quote: String, date: LocalDate): DataResult<ExchangeRate> {
        calls++
        return error?.let { DataResult.Failure(it) }
            ?: DataResult.Success(ExchangeRate(base, quote, rate, date))
    }

    override suspend fun getCurrencies(): DataResult<List<CurrencyInfo>> =
        error?.let { DataResult.Failure(it) }
            ?: DataResult.Success(listOf(CurrencyInfo("EUR", "Euro"), CurrencyInfo("USD", "US Dollar")))
}
