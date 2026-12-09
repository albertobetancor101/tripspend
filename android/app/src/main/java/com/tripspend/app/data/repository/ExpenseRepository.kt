package com.tripspend.app.data.repository

import com.tripspend.app.core.IoDispatcher
import com.tripspend.app.data.local.ExpenseDao
import com.tripspend.app.data.local.toDomain
import com.tripspend.app.data.local.toEntity
import com.tripspend.app.data.settings.SettingsRepository
import com.tripspend.app.domain.ExpenseConverter
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.domain.model.RemoteError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Resultado de convertir los gastos pendientes. */
data class PendingConversionReport(
    val converted: Int,
    val stillPending: Int,
    val error: RemoteError?,
)

interface ExpenseRepository {
    fun observeExpenses(): Flow<List<Expense>>
    fun observeExpense(id: Long): Flow<Expense?>
    suspend fun getExpense(id: Long): Expense?

    /** Inserta o actualiza. Devuelve el id del gasto. */
    suspend fun save(expense: Expense): Long
    suspend fun delete(id: Long)
    suspend fun deleteAll()
    suspend fun insertAll(expenses: List<Expense>)

    /** Intenta convertir todos los pendientes a la moneda base actual. */
    suspend fun convertPending(): PendingConversionReport

    /** Tras cambiar la moneda base, deja pendientes los gastos expresados en otra. */
    suspend fun rebase(newBase: String): PendingConversionReport
}

@Singleton
class DefaultExpenseRepository @Inject constructor(
    private val dao: ExpenseDao,
    private val converter: ExpenseConverter,
    private val settings: SettingsRepository,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : ExpenseRepository {

    /** Evita dos conversiones simultáneas de los mismos pendientes. */
    private val conversionMutex = Mutex()

    override fun observeExpenses(): Flow<List<Expense>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }.flowOn(io)

    override fun observeExpense(id: Long): Flow<Expense?> =
        dao.observeById(id).map { it?.toDomain() }.flowOn(io)

    override suspend fun getExpense(id: Long): Expense? = withContext(io) {
        dao.getById(id)?.toDomain()
    }

    override suspend fun save(expense: Expense): Long = withContext(io) {
        val rowId = dao.upsert(expense.toEntity())
        if (expense.id != 0L) expense.id else rowId
    }

    override suspend fun delete(id: Long) = withContext(io) { dao.deleteById(id) }

    override suspend fun deleteAll() = withContext(io) { dao.deleteAll() }

    override suspend fun insertAll(expenses: List<Expense>) = withContext(io) {
        dao.insertAll(expenses.map { it.toEntity().copy(id = 0) })
    }

    override suspend fun convertPending(): PendingConversionReport = withContext(io) {
        conversionMutex.withLock {
            val base = settings.current().baseCurrency
            var converted = 0
            var lastError: RemoteError? = null
            val pending = dao.getByStatus().map { it.toDomain() }
            for (expense in pending) {
                val outcome = converter.convert(expense, base)
                if (outcome.error == null) {
                    dao.upsert(outcome.expense.toEntity())
                    converted++
                } else {
                    lastError = outcome.error
                    // Sin conexión no tiene sentido seguir intentándolo con el resto
                    if (outcome.error == RemoteError.NO_CONNECTION ||
                        outcome.error == RemoteError.TIMEOUT
                    ) break
                }
            }
            PendingConversionReport(converted, pending.size - converted, lastError)
        }
    }

    override suspend fun rebase(newBase: String): PendingConversionReport = withContext(io) {
        dao.markPendingIfBaseDiffers(newBase)
        convertPending()
    }
}
