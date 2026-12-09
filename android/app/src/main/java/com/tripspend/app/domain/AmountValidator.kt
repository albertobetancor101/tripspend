package com.tripspend.app.domain

import java.math.BigDecimal

/** Motivos por los que un importe escrito por el usuario no es válido. */
enum class AmountError { EMPTY, NOT_A_NUMBER, NOT_POSITIVE, TOO_MANY_DECIMALS, TOO_LARGE }

sealed interface AmountValidation {
    data class Valid(val amount: BigDecimal) : AmountValidation
    data class Invalid(val error: AmountError) : AmountValidation
}

/**
 * Valida el importe del formulario. Acepta coma o punto como separador decimal
 * ("52,00" y "52.00") y, si aparecen ambos, el último se toma como decimal ("1.234,56").
 */
object AmountValidator {

    private const val MAX_DECIMALS = 2
    private val MAX_AMOUNT = BigDecimal("1000000000")

    fun validate(input: String): AmountValidation {
        val text = input.trim().replace(" ", "").replace(" ", "")
        if (text.isEmpty()) return AmountValidation.Invalid(AmountError.EMPTY)

        val amount = parse(text) ?: return AmountValidation.Invalid(AmountError.NOT_A_NUMBER)
        return when {
            amount.signum() <= 0 -> AmountValidation.Invalid(AmountError.NOT_POSITIVE)
            amount.stripTrailingZeros().scale() > MAX_DECIMALS ->
                AmountValidation.Invalid(AmountError.TOO_MANY_DECIMALS)
            amount >= MAX_AMOUNT -> AmountValidation.Invalid(AmountError.TOO_LARGE)
            else -> AmountValidation.Valid(amount)
        }
    }

    private fun parse(text: String): BigDecimal? {
        val lastComma = text.lastIndexOf(',')
        val lastDot = text.lastIndexOf('.')
        val normalized = when {
            lastComma >= 0 && lastDot >= 0 && lastComma > lastDot ->
                text.replace(".", "").replace(',', '.')
            lastComma >= 0 && lastDot >= 0 -> text.replace(",", "")
            else -> text.replace(',', '.')
        }
        if (!normalized.matches(Regex("-?\\d+(\\.\\d+)?"))) return null
        return normalized.toBigDecimalOrNull()
    }
}
