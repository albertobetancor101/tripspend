package com.tripspend.app.fakes

import com.tripspend.app.data.local.ExpenseDao
import com.tripspend.app.data.local.ExpenseEntity
import com.tripspend.app.domain.model.ExpenseStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** DAO en memoria para probar el repositorio sin Room. */
class FakeExpenseDao : ExpenseDao {

    private val rows = MutableStateFlow<Map<Long, ExpenseEntity>>(emptyMap())
    private var nextId = 1L

    val all: List<ExpenseEntity> get() = rows.value.values.sortedBy { it.id }

    override fun observeAll(): Flow<List<ExpenseEntity>> = rows.map { it.values.toList() }

    override fun observeById(id: Long): Flow<ExpenseEntity?> = rows.map { it[id] }

    override suspend fun getById(id: Long): ExpenseEntity? = rows.value[id]

    override suspend fun getByStatus(status: ExpenseStatus): List<ExpenseEntity> =
        rows.value.values.filter { it.status == status }

    override suspend fun upsert(expense: ExpenseEntity): Long {
        val id = if (expense.id == 0L) nextId++ else expense.id
        rows.value = rows.value + (id to expense.copy(id = id))
        return id
    }

    override suspend fun insertAll(expenses: List<ExpenseEntity>) {
        expenses.forEach { upsert(it) }
    }

    override suspend fun deleteById(id: Long) {
        rows.value = rows.value - id
    }

    override suspend fun deleteAll() {
        rows.value = emptyMap()
    }

    override suspend fun markPendingIfBaseDiffers(base: String) {
        rows.value = rows.value.mapValues { (_, e) ->
            if (e.baseCurrency != base) {
                e.copy(status = ExpenseStatus.PENDING, baseCurrency = base, amountInBase = null, rate = null, rateDate = null)
            } else e
        }
    }
}
