package com.tripspend.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Copia local de la lista de monedas para poder elegirlas sin conexión. */
@Entity(tableName = "currencies")
data class CurrencyEntity(
    @PrimaryKey val code: String,
    val name: String,
)
