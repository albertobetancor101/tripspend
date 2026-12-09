package com.tripspend.app.data.remote

import com.tripspend.app.domain.model.CurrencyInfo
import com.tripspend.app.domain.model.DataResult
import com.tripspend.app.domain.model.ExchangeRate
import java.time.LocalDate

/** Fuente de cotizaciones. Se define como interfaz para sustituirla por una falsa en las pruebas. */
interface ExchangeRateDataSource {
    suspend fun getRate(base: String, quote: String, date: LocalDate): DataResult<ExchangeRate>
    suspend fun getCurrencies(): DataResult<List<CurrencyInfo>>
}
