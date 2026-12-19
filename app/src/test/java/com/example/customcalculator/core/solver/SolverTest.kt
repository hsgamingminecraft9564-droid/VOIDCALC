package com.example.customcalculator.core.solver

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class SolverTest {
    private fun d(s: String) = BigDecimal(s)

    private val baseItems = listOf(
        IndexNumbers.Item(d("10"), d("5"), d("12"), d("4")),
        IndexNumbers.Item(d("20"), d("2"), d("25"), d("3")),
    )

    @Test fun baseYearIndexIsHundred() {
        val items = listOf(
            IndexNumbers.Item(d("10"), d("5"), d("10"), d("5")),
            IndexNumbers.Item(d("20"), d("2"), d("20"), d("2")),
        )
        assertEquals("100.00", IndexNumbers.laspeyres(items).answer.toPlainString())
    }

    @Test fun laspeyresPaascheFisherKnownValues() {
        assertEquals("122.22", IndexNumbers.laspeyres(baseItems).answer.toPlainString())
        assertEquals("123.00", IndexNumbers.paasche(baseItems).answer.toPlainString())
        assertEquals("122.61", IndexNumbers.fisher(baseItems).answer.toPlainString())
    }

    @Test(expected = SolverException::class)
    fun indexRejectsEmptyInput() {
        IndexNumbers.laspeyres(emptyList())
    }

    @Test(expected = SolverException::class)
    fun indexRejectsZeroPrice() {
        IndexNumbers.laspeyres(listOf(IndexNumbers.Item(d("0"), d("1"), d("5"), d("1"))))
    }

    @Test fun correlationAndRegressionKnownValues() {
        val x = listOf(1, 2, 3, 4, 5).map { BigDecimal(it) }
        val y = listOf(2, 4, 5, 4, 5).map { BigDecimal(it) }
        assertEquals("0.7746", Correlation.pearsonR(x, y).answer.toPlainString())
        val (byx, bxy) = Correlation.regressionCoefficients(x, y)
        assertEquals("0.6000", byx.answer.toPlainString())
        assertEquals("1.0000", bxy.answer.toPlainString())
    }

    @Test(expected = SolverException::class)
    fun correlationRejectsConstantSeries() {
        val x = listOf(1, 2, 3).map { BigDecimal(it) }
        val y = listOf(5, 5, 5).map { BigDecimal(it) }
        Correlation.pearsonR(x, y)
    }

    @Test fun partnershipInterestAndCommission() {
        assertEquals("50000.00", Partnership.interestOnCapital(d("500000"), d("10")).answer.toPlainString())
        assertEquals("4545.45", Partnership.commissionOnProfitAfter(d("50000"), d("10")).answer.toPlainString())
        assertEquals("5000.00", Partnership.commissionOnProfitBefore(d("50000"), d("10")).answer.toPlainString())
    }

    @Test fun drawingsInterestEqualMonthly() {
        assertEquals("780.00", Partnership.interestOnDrawings(d("1000"), 12, d("12")).answer.toPlainString())
    }

    @Test fun profitShareSumsExactly() {
        val even = Partnership.profitShare(d("100000"), listOf(1, 1, 1)).map { it.answer.toPlainString() }
        assertEquals(listOf("33333.33", "33333.33", "33333.34"), even)
        val threeTwo = Partnership.profitShare(d("90000"), listOf(3, 2)).map { it.answer.toPlainString() }
        assertEquals(listOf("54000.00", "36000.00"), threeTwo)
    }
}
