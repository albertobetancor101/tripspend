package com.tripspend.app.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.os.ConfigurationCompat
import com.tripspend.app.R
import com.tripspend.app.domain.AmountError
import com.tripspend.app.domain.model.RemoteError
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale

/** Idioma activo de la interfaz (cambia con el selector de idioma de Ajustes). */
@Composable
@ReadOnlyComposable
fun currentLocale(): Locale =
    ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()

object Formatters {

    fun money(amount: BigDecimal, currencyCode: String, locale: Locale): String {
        val format = NumberFormat.getCurrencyInstance(locale)
        runCatching {
            val currency = Currency.getInstance(currencyCode)
            format.currency = currency
            format.minimumFractionDigits = currency.defaultFractionDigits.coerceAtLeast(0)
            format.maximumFractionDigits = currency.defaultFractionDigits.coerceAtLeast(0)
        }.onFailure { return "${number(amount, locale)} $currencyCode" }
        return format.format(amount)
    }

    fun number(value: BigDecimal, locale: Locale, maxDecimals: Int = 2): String =
        NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = maxDecimals
        }.format(value)

    fun rate(value: BigDecimal, locale: Locale): String = number(value, locale, maxDecimals = 6)

    fun date(date: LocalDate, locale: Locale, style: FormatStyle = FormatStyle.MEDIUM): String =
        DateTimeFormatter.ofLocalizedDate(style).withLocale(locale).format(date)

    /** Fecha larga para cabeceras de día, p. ej. "lunes, 12 de octubre de 2026". */
    fun longDate(date: LocalDate, locale: Locale): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).format(date)
            .replaceFirstChar { it.titlecase(locale) }

    fun coordinate(value: Double, locale: Locale): String = String.format(locale, "%.5f", value)

    /** Nombre de la moneda en el idioma activo (o el de la API si Java no la conoce). */
    fun currencyName(code: String, fallback: String, locale: Locale): String =
        runCatching { Currency.getInstance(code).getDisplayName(locale) }
            .getOrNull()
            ?.takeIf { it != code }
            ?: fallback
}

@StringRes
fun RemoteError.messageRes(): Int = when (this) {
    RemoteError.NO_CONNECTION -> R.string.error_no_connection
    RemoteError.TIMEOUT -> R.string.error_timeout
    RemoteError.BAD_REQUEST -> R.string.error_bad_request
    RemoteError.NOT_FOUND -> R.string.error_not_found
    RemoteError.INVALID_INPUT -> R.string.error_invalid_input
    RemoteError.SERVER -> R.string.error_server
    RemoteError.UNKNOWN -> R.string.error_unknown
}

@StringRes
fun AmountError.messageRes(): Int = when (this) {
    AmountError.EMPTY -> R.string.amount_error_empty
    AmountError.NOT_A_NUMBER -> R.string.amount_error_nan
    AmountError.NOT_POSITIVE -> R.string.amount_error_not_positive
    AmountError.TOO_MANY_DECIMALS -> R.string.amount_error_decimals
    AmountError.TOO_LARGE -> R.string.amount_error_large
}
