package com.tripspend.app.data.repository

import com.tripspend.app.core.IoDispatcher
import com.tripspend.app.data.local.CurrencyDao
import com.tripspend.app.data.local.CurrencyEntity
import com.tripspend.app.data.remote.ExchangeRateDataSource
import com.tripspend.app.domain.model.CurrencyInfo
import com.tripspend.app.domain.model.DataResult
import com.tripspend.app.domain.model.RemoteError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface CurrencyRepository {
    /** Monedas guardadas; si aún no se han descargado, una lista básica para trabajar sin conexión. */
    fun observeCurrencies(): Flow<List<CurrencyInfo>>

    /** Descarga la lista de la API. Devuelve el error si falla (la lista local se mantiene). */
    suspend fun refresh(): RemoteError?
}

@Singleton
class DefaultCurrencyRepository @Inject constructor(
    private val dao: CurrencyDao,
    private val remote: ExchangeRateDataSource,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : CurrencyRepository {

    override fun observeCurrencies(): Flow<List<CurrencyInfo>> = dao.observeAll()
        .map { stored ->
            if (stored.isEmpty()) FALLBACK_CURRENCIES
            else stored.map { CurrencyInfo(it.code, it.name) }
        }
        .flowOn(io)

    override suspend fun refresh(): RemoteError? = withContext(io) {
        when (val result = remote.getCurrencies()) {
            is DataResult.Success -> {
                if (result.data.isNotEmpty()) {
                    dao.replaceAll(result.data.map { CurrencyEntity(it.code, it.name) })
                }
                null
            }
            is DataResult.Failure -> result.error
        }
    }

    companion object {
        /** Monedas más habituales, disponibles antes de la primera descarga. */
        val FALLBACK_CURRENCIES = listOf(
            "AUD" to "Australian Dollar", "BRL" to "Brazilian Real", "CAD" to "Canadian Dollar",
            "CHF" to "Swiss Franc", "CNY" to "Chinese Renminbi Yuan", "CZK" to "Czech Koruna",
            "DKK" to "Danish Krone", "EUR" to "Euro", "GBP" to "British Pound",
            "JPY" to "Japanese Yen", "MXN" to "Mexican Peso", "NOK" to "Norwegian Krone",
            "PLN" to "Polish Zloty", "SEK" to "Swedish Krona", "TRY" to "Turkish Lira",
            "USD" to "United States Dollar",
        ).map { (code, name) -> CurrencyInfo(code, name) }
    }
}
