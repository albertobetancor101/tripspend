package com.tripspend.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tripspend.app.domain.model.Category
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.domain.model.ExpenseStatus
import java.math.BigDecimal
import java.time.LocalDate

/** Tabla de gastos. Los importes se guardan como BigDecimal (texto) para no perder precisión. */
@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val concept: String,
    val amount: BigDecimal,
    val currency: String,
    val category: Category,
    val date: LocalDate,
    val status: ExpenseStatus,
    @ColumnInfo(name = "base_currency") val baseCurrency: String,
    @ColumnInfo(name = "amount_in_base") val amountInBase: BigDecimal?,
    val rate: BigDecimal?,
    @ColumnInfo(name = "rate_date") val rateDate: LocalDate?,
    @ColumnInfo(name = "place_name") val placeName: String?,
    val latitude: Double?,
    val longitude: Double?,
)

fun ExpenseEntity.toDomain() = Expense(
    id = id,
    concept = concept,
    amount = amount,
    currency = currency,
    category = category,
    date = date,
    status = status,
    baseCurrency = baseCurrency,
    amountInBase = amountInBase,
    rate = rate,
    rateDate = rateDate,
    placeName = placeName,
    latitude = latitude,
    longitude = longitude,
)

fun Expense.toEntity() = ExpenseEntity(
    id = id,
    concept = concept,
    amount = amount,
    currency = currency,
    category = category,
    date = date,
    status = status,
    baseCurrency = baseCurrency,
    amountInBase = amountInBase,
    rate = rate,
    rateDate = rateDate,
    placeName = placeName,
    latitude = latitude,
    longitude = longitude,
)
