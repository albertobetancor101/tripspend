package com.tripspend.app.data

import com.tripspend.app.data.seed.SeedFile
import com.tripspend.app.domain.model.Category
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

/** Valida el archivo de semillas del repositorio (viaje de ejemplo a Nueva York). */
class SeedFileTest {

    private val seed: SeedFile = Json.decodeFromString(
        File("src/main/assets/seed/demo_trip_nyc.json").readText(),
    )

    @Test
    fun `contiene gastos en USD y EUR`() {
        val currencies = seed.expenses.map { it.currency }.toSet()
        assertEquals(setOf("USD", "EUR"), currencies)
    }

    @Test
    fun `todos los campos son validos`() {
        seed.expenses.forEach { item ->
            assertTrue(BigDecimal(item.amount).signum() > 0)
            Category.valueOf(item.category)
            LocalDate.parse(item.date)
            item.rateDate?.let(LocalDate::parse)
        }
    }

    @Test
    fun `incluye gastos sin coordenadas y pendientes para la demo`() {
        assertTrue(seed.expenses.any { it.latitude == null })
        assertTrue(seed.expenses.any { it.currency != seed.baseCurrency && it.rate == null })
    }
}
