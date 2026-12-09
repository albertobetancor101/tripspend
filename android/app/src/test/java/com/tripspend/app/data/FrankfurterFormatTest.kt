package com.tripspend.app.data

import com.tripspend.app.data.remote.CurrencyDto
import com.tripspend.app.data.remote.FrankfurterRateDataSource
import com.tripspend.app.data.remote.RateDto
import com.tripspend.app.domain.model.RemoteError
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/** Comprueba que los DTO leen las respuestas reales de Frankfurter (copiadas de curl). */
class FrankfurterFormatTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `lee la respuesta de una tasa`() {
        val body = """{"date":"2026-10-31","base":"USD","quote":"EUR","rate":0.89456}"""

        val dto = json.decodeFromString<RateDto>(body)

        assertEquals("2026-10-31", dto.date)
        assertEquals("USD", dto.base)
        assertEquals("EUR", dto.quote)
        assertEquals(0.89456, dto.rate, 0.0)
    }

    @Test
    fun `lee la lista de monedas`() {
        val body = """[{"iso_code":"EUR","iso_numeric":"978","name":"Euro","symbol":"€",""" +
            """"start_date":"1999-01-01","end_date":"2026-11-03"}]"""

        val list = json.decodeFromString<List<CurrencyDto>>(body)

        assertEquals("EUR", list.single().isoCode)
        assertEquals("Euro", list.single().name)
        assertEquals("2026-11-03", list.single().endDate)
    }

    @Test
    fun `traduce los codigos de error HTTP`() {
        assertEquals(RemoteError.BAD_REQUEST, FrankfurterRateDataSource.mapHttpError(400))
        assertEquals(RemoteError.NOT_FOUND, FrankfurterRateDataSource.mapHttpError(404))
        assertEquals(RemoteError.INVALID_INPUT, FrankfurterRateDataSource.mapHttpError(422))
        assertEquals(RemoteError.SERVER, FrankfurterRateDataSource.mapHttpError(503))
    }
}
