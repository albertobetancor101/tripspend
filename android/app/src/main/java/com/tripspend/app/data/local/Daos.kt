package com.tripspend.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.tripspend.app.domain.model.ExpenseStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {

    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    fun observeById(id: Long): Flow<ExpenseEntity?>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: Long): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE status = :status")
    suspend fun getByStatus(status: ExpenseStatus = ExpenseStatus.PENDING): List<ExpenseEntity>

    @Upsert
    suspend fun upsert(expense: ExpenseEntity): Long

    @Insert
    suspend fun insertAll(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()

    /** Marca como pendientes los gastos convertidos a otra moneda base. */
    @Query(
        "UPDATE expenses SET status = 'PENDING', base_currency = :base, amount_in_base = NULL, " +
            "rate = NULL, rate_date = NULL WHERE base_currency != :base"
    )
    suspend fun markPendingIfBaseDiffers(base: String)
}

@Dao
interface CurrencyDao {

    @Query("SELECT * FROM currencies ORDER BY code")
    fun observeAll(): Flow<List<CurrencyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(currencies: List<CurrencyEntity>)

    @Query("DELETE FROM currencies")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(currencies: List<CurrencyEntity>) {
        deleteAll()
        insertAll(currencies)
    }
}
