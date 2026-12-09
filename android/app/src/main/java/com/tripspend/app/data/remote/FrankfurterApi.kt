package com.tripspend.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * API de Frankfurter v2 (sin clave). Formatos comprobados con curl:
 *  GET /v2/rate/USD/EUR?date=2026-10-31 -> {"date":"2026-10-31","base":"USD","quote":"EUR","rate":0.89456}
 *  (los fines de semana devuelve la misma fecha pedida)
 *  Errores -> {"status":422,"message":"invalid currency: XXX"} o {"status":404,"message":"not found"}
 */
interface FrankfurterApi {

    @GET("v2/rate/{base}/{quote}")
    suspend fun getRate(
        @Path("base") base: String,
        @Path("quote") quote: String,
        /** Fecha en formato ISO (yyyy-MM-dd). */
        @Query("date") date: String,
    ): RateDto

    @GET("v2/currencies")
    suspend fun getCurrencies(): List<CurrencyDto>

    companion object {
        const val BASE_URL = "https://api.frankfurter.dev/"
    }
}

@Serializable
data class RateDto(
    val date: String,
    val base: String,
    val quote: String,
    val rate: Double,
)

@Serializable
data class CurrencyDto(
    @SerialName("iso_code") val isoCode: String,
    val name: String,
    val symbol: String? = null,
    @SerialName("start_date") val startDate: String? = null,
    /** Última fecha con cotización; las monedas retiradas tienen una fecha antigua. */
    @SerialName("end_date") val endDate: String? = null,
)
