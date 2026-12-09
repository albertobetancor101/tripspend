package com.tripspend.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.tripspend.app.domain.model.Category
import com.tripspend.app.domain.model.ExpenseStatus
import java.math.BigDecimal
import java.time.LocalDate

@Database(
    entities = [ExpenseEntity::class, CurrencyEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(RoomConverters::class)
abstract class TripSpendDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun currencyDao(): CurrencyDao

    companion object {
        const val NAME = "tripspend.db"
    }
}

/** Conversión de tipos propios a columnas de SQLite. */
class RoomConverters {
    @TypeConverter fun bigDecimalToString(value: BigDecimal?): String? = value?.toPlainString()
    @TypeConverter fun stringToBigDecimal(value: String?): BigDecimal? = value?.let(::BigDecimal)

    /** Fechas como texto ISO: se ordenan bien y se leen fácil en el inspector de BD. */
    @TypeConverter fun dateToString(value: LocalDate?): String? = value?.toString()
    @TypeConverter fun stringToDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter fun categoryToString(value: Category): String = value.name
    @TypeConverter fun stringToCategory(value: String): Category = Category.valueOf(value)

    @TypeConverter fun statusToString(value: ExpenseStatus): String = value.name
    @TypeConverter fun stringToStatus(value: String): ExpenseStatus = ExpenseStatus.valueOf(value)
}
