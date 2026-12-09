package com.tripspend.app.data.remote

import com.tripspend.app.core.IoDispatcher
import com.tripspend.app.domain.model.CurrencyInfo
import com.tripspend.app.domain.model.DataResult
import com.tripspend.app.domain.model.ExchangeRate
import com.tripspend.app.domain.model.RemoteError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject

class FrankfurterRateDataSource @Inject constructor(
    private val api: FrankfurterApi,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : ExchangeRateDataSource {

    override suspend fun getRate(base: String, quote: String, date: LocalDate): DataResult<ExchangeRate> =
        safeCall {
            val dto = api.getRate(base, quote, date.toString())
            ExchangeRate(
                base = dto.base,
                quote = dto.quote,
                // toString evita los errores de precisión de BigDecimal(Double)
                rate = BigDecimal(dto.rate.toString()),
                date = LocalDate.parse(dto.date),
            )
        }

    override suspend fun getCurrencies(): DataResult<List<CurrencyInfo>> = safeCall {
        val recent = LocalDate.now().minusDays(CURRENCY_MAX_AGE_DAYS).toString()
        api.getCurrencies()
            // Solo monedas con cotización reciente (descarta las retiradas)
            .filter { it.endDate == null || it.endDate >= recent }
            .map { CurrencyInfo(it.isoCode, it.name) }
    }

    private suspend fun <T> safeCall(block: suspend () -> T): DataResult<T> = withContext(io) {
        try {
            DataResult.Success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            DataResult.Failure(mapHttpError(e.code()))
        } catch (e: InterruptedIOException) {
            DataResult.Failure(RemoteError.TIMEOUT)
        } catch (e: IOException) {
            DataResult.Failure(RemoteError.NO_CONNECTION)
        } catch (e: SerializationException) {
            DataResult.Failure(RemoteError.UNKNOWN)
        } catch (e: RuntimeException) {
            DataResult.Failure(RemoteError.UNKNOWN)
        }
    }

    companion object {
        private const val CURRENCY_MAX_AGE_DAYS = 30L

        fun mapHttpError(code: Int): RemoteError = when (code) {
            400 -> RemoteError.BAD_REQUEST
            404 -> RemoteError.NOT_FOUND
            422 -> RemoteError.INVALID_INPUT
            in 500..599 -> RemoteError.SERVER
            else -> RemoteError.UNKNOWN
        }
    }
}
