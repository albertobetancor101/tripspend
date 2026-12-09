package com.tripspend.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class AmountValidatorTest {

    @Test
    fun `cero se rechaza`() {
        assertEquals(AmountValidation.Invalid(AmountError.NOT_POSITIVE), AmountValidator.validate("0"))
        assertEquals(AmountValidation.Invalid(AmountError.NOT_POSITIVE), AmountValidator.validate("0,00"))
    }

    @Test
    fun `vacio se rechaza`() {
        assertEquals(AmountValidation.Invalid(AmountError.EMPTY), AmountValidator.validate(""))
        assertEquals(AmountValidation.Invalid(AmountError.EMPTY), AmountValidator.validate("   "))
    }

    @Test
    fun `negativo se rechaza`() {
        assertEquals(AmountValidation.Invalid(AmountError.NOT_POSITIVE), AmountValidator.validate("-5"))
        assertEquals(AmountValidation.Invalid(AmountError.NOT_POSITIVE), AmountValidator.validate("-52,00"))
    }

    @Test
    fun `52 con coma decimal se acepta`() {
        val result = AmountValidator.validate("52,00")
        assertEquals(AmountValidation.Valid(BigDecimal("52.00")), result)
    }

    @Test
    fun `52 con punto decimal se acepta`() {
        assertEquals(AmountValidation.Valid(BigDecimal("52.00")), AmountValidator.validate("52.00"))
    }

    @Test
    fun `separador de miles y decimales se interpreta`() {
        assertEquals(AmountValidation.Valid(BigDecimal("1234.56")), AmountValidator.validate("1.234,56"))
        assertEquals(AmountValidation.Valid(BigDecimal("1234.56")), AmountValidator.validate("1,234.56"))
    }

    @Test
    fun `texto no numerico y demasiados decimales se rechazan`() {
        assertEquals(AmountValidation.Invalid(AmountError.NOT_A_NUMBER), AmountValidator.validate("abc"))
        assertEquals(AmountValidation.Invalid(AmountError.NOT_A_NUMBER), AmountValidator.validate("5,2,1"))
        assertEquals(AmountValidation.Invalid(AmountError.TOO_MANY_DECIMALS), AmountValidator.validate("5,123"))
    }
}
