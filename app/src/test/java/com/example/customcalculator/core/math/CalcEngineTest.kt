package com.example.customcalculator.core.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcEngineTest {

    private fun value(expression: String): String {
        val result = CalcEngine.evaluate(expression)
        assertTrue("Expected a value for '$expression' but got $result", result is EvalResult.Success)
        return CalcEngine.format((result as EvalResult.Success).value)
    }

    private fun error(expression: String): CalcError {
        val result = CalcEngine.evaluate(expression)
        assertTrue("Expected an error for '$expression' but got $result", result is EvalResult.Failure)
        return (result as EvalResult.Failure).error
    }

    @Test fun blueprintBaselines() {
        assertEquals("28", value("12 + 8 × 2"))
        assertEquals("40", value("(12 + 8) × 2"))
        assertEquals("25", value("100 ÷ 4"))
        assertEquals("1024", value("2 ^ 10"))
        assertEquals("12", value("sqrt(144)"))
        assertEquals("0.5", value("sin(30)"))
    }

    @Test fun precedenceAndAssociativity() {
        assertEquals("-4", value("-2^2"))
        assertEquals("512", value("2^3^2"))
        assertEquals("0.5", value("2^-1"))
        assertEquals("-3", value("2 − 5"))
        assertEquals("0.3", value("0.1 + 0.2"))
    }

    @Test fun percentages() {
        assertEquals("0.5", value("50%"))
        assertEquals("220", value("200 + 10%"))
        assertEquals("20", value("200 × 10%"))
    }

    @Test fun scientificFunctions() {
        assertEquals("3.14159265359", value("pi"))
        assertEquals("2", value("log(100)"))
        assertEquals("1", value("cos(0)"))
    }

    @Test fun errors() {
        assertEquals(CalcError.EMPTY, error("   "))
        assertEquals(CalcError.DIVIDE_BY_ZERO, error("5 ÷ 0"))
        assertEquals(CalcError.DOMAIN, error("sqrt(-4)"))
        assertEquals(CalcError.SYNTAX, error("2 + * 3"))
        assertEquals(CalcError.SYNTAX, error("(2 + 3"))
        assertEquals(CalcError.SYNTAX, error("1.2.3"))
        assertEquals(CalcError.TOO_LONG, error("1+".repeat(150) + "1"))
    }
}
