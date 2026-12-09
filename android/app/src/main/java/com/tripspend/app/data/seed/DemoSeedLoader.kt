package com.tripspend.app.data.seed

import android.content.Context
import com.tripspend.app.core.IoDispatcher
import com.tripspend.app.data.repository.ExpenseRepository
import com.tripspend.app.data.settings.SettingsRepository
import com.tripspend.app.domain.ExpenseConverter
import com.tripspend.app.domain.model.Category
import com.tripspend.app.domain.model.ExchangeRate
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.domain.model.ExpenseStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject

/** Formato del archivo de semillas app/src/main/assets/seed/demo_trip_nyc.json. */
@Serializable
data class SeedFile(
    val trip: String,
    /** Moneda a la que corresponden las tasas guardadas en el archivo. */
    val baseCurrency: String,
    val expenses: List<SeedExpense>,
)

@Serializable
data class SeedExpense(
    val concept: String,
    val amount: String,
    val currency: String,
    val category: String,
    val date: String,
    val rate: String? = null,
    val rateDate: String? = null,
    val place: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

/** Carga el viaje de ejemplo a Nueva York desde el archivo de semillas. */
class DemoSeedLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
    private val repository: ExpenseRepository,
    private val settings: SettingsRepository,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) {

    /** Inserta los gastos de ejemplo y devuelve cuántos se han añadido. */
    suspend fun load(): Int = withContext(io) {
        val text = context.assets.open(SEED_PATH).bufferedReader().use { it.readText() }
        val seed = json.decodeFromString<SeedFile>(text)
        val base = settings.current().baseCurrency
        val expenses = seed.expenses.map { toExpense(it, seed.baseCurrency, base) }
        repository.insertAll(expenses)
        expenses.size
    }

    /**
     * Si la moneda base del usuario coincide con la del archivo, se usan las tasas guardadas
     * (funciona sin conexión). Si no, el gasto queda pendiente y se convertirá con la API.
     */
    private fun toExpense(item: SeedExpense, seedBase: String, base: String): Expense {
        val date = LocalDate.parse(item.date)
        val expense = Expense(
            concept = item.concept,
            amount = BigDecimal(item.amount),
            currency = item.currency,
            category = Category.valueOf(item.category),
            date = date,
            status = ExpenseStatus.PENDING,
            baseCurrency = base,
            placeName = item.place,
            latitude = item.latitude,
            longitude = item.longitude,
        )
        val rate = when {
            item.currency == base -> ExchangeRate(base, base, BigDecimal.ONE, date)
            seedBase == base && item.rate != null ->
                ExchangeRate(item.currency, base, BigDecimal(item.rate), LocalDate.parse(item.rateDate ?: item.date))
            else -> null
        }
        return if (rate != null) ExpenseConverter.applyRate(expense, rate) else expense
    }

    private companion object {
        const val SEED_PATH = "seed/demo_trip_nyc.json"
    }
}
