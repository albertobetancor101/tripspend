package com.tripspend.app.data

import com.tripspend.app.data.local.toEntity
import com.tripspend.app.data.repository.DefaultExpenseRepository
import com.tripspend.app.domain.ExpenseConverter
import com.tripspend.app.domain.model.ExpenseStatus
import com.tripspend.app.domain.model.RemoteError
import com.tripspend.app.fakes.FakeExchangeRateDataSource
import com.tripspend.app.fakes.FakeExpenseDao
import com.tripspend.app.fakes.FakeSettingsRepository
import com.tripspend.app.fakes.testExpense
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class ExpenseRepositoryTest {

    private val dao = FakeExpenseDao()
    private val rates = FakeExchangeRateDataSource(rate = BigDecimal("0.926"))
    private val settings = FakeSettingsRepository("EUR")

    private fun repository(dispatcher: TestDispatcher) =
        DefaultExpenseRepository(dao, ExpenseConverter(rates), settings, dispatcher)

    @Test
    fun `convierte los pendientes cuando vuelve la conexion`() = runTest {
        val repo = repository(StandardTestDispatcher(testScheduler))
        dao.upsert(testExpense(amount = "52.00").toEntity())
        dao.upsert(testExpense(amount = "10.00").toEntity())

        // Sin conexión: siguen pendientes
        rates.error = RemoteError.NO_CONNECTION
        val offline = repo.convertPending()
        assertEquals(0, offline.converted)
        assertEquals(RemoteError.NO_CONNECTION, offline.error)
        assertTrue(dao.all.all { it.status == ExpenseStatus.PENDING })

        // Vuelve la conexión
        rates.error = null
        val online = repo.convertPending()
        assertEquals(2, online.converted)
        assertNull(online.error)
        assertEquals(BigDecimal("48.15"), dao.all.first().amountInBase)
        assertTrue(dao.all.all { it.status == ExpenseStatus.CONVERTED })
    }

    @Test
    fun `al cambiar la moneda base se reconvierten los gastos`() = runTest {
        val repo = repository(StandardTestDispatcher(testScheduler))
        dao.upsert(testExpense(amount = "52.00", amountInBase = "48.15").toEntity())

        settings.setBaseCurrency("GBP")
        rates.rate = BigDecimal("0.80")
        repo.rebase("GBP")

        val expense = dao.all.single()
        assertEquals("GBP", expense.baseCurrency)
        assertEquals(BigDecimal("41.60"), expense.amountInBase)
        assertEquals(ExpenseStatus.CONVERTED, expense.status)
    }
}
