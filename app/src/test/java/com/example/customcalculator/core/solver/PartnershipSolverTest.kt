package com.example.customcalculator.core.solver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class PartnershipSolverTest {
    private fun bd(text: String) = BigDecimal(text)

    private fun solved(outcome: Outcome): Solution {
        assertTrue("expected a solution but got $outcome", outcome is Outcome.Ok)
        return (outcome as Outcome.Ok).solution
    }

    @Test fun interestOnEndOfMonthDrawingsIsSixHundredSixty() {
        val s = solved(PartnershipSolver.interestOnDrawings(bd("12000"), bd("12"), DrawingTiming.END_OF_MONTH))
        assertEquals("660.00", s.answers.single().value.toPlainString())
    }

    @Test fun interestOnStartOfMonthDrawingsIsSevenHundredEighty() {
        val s = solved(PartnershipSolver.interestOnDrawings(bd("12000"), bd("12"), DrawingTiming.START_OF_MONTH))
        assertEquals("780.00", s.answers.single().value.toPlainString())
    }

    @Test fun invalidDrawingsAndNegativeRateAreRejected() {
        assertTrue(PartnershipSolver.interestOnDrawings(bd("0"), bd("12"), DrawingTiming.END_OF_MONTH) is Outcome.Invalid)
        assertTrue(PartnershipSolver.interestOnDrawings(bd("1000"), bd("-1"), DrawingTiming.END_OF_MONTH) is Outcome.Invalid)
    }

    @Test fun profitInRatioThreeTwoOneSharesExactly() {
        val s = solved(PartnershipSolver.profitShare(bd("66000"), listOf("A" to bd("3"), "B" to bd("2"), "C" to bd("1"))))
        assertEquals(listOf("33000.00", "22000.00", "11000.00"), s.answers.map { it.value.toPlainString() })
    }

    @Test fun roundingDifferenceGoesToLastPartner() {
        val s = solved(PartnershipSolver.profitShare(bd("100"), listOf("A" to bd("1"), "B" to bd("1"), "C" to bd("1"))))
        assertEquals(listOf("33.33", "33.33", "33.34"), s.answers.map { it.value.toPlainString() })
    }

    @Test fun lossIsSharedInTheSameWay() {
        val s = solved(PartnershipSolver.profitShare(bd("-30000"), listOf("A" to bd("1"), "B" to bd("1"))))
        assertEquals(listOf("-15000.00", "-15000.00"), s.answers.map { it.value.toPlainString() })
    }

    @Test fun sharesAlwaysAddUpToTheProfit() {
        val s = solved(PartnershipSolver.profitShare(bd("87500"), listOf("A" to bd("2"), "B" to bd("3"), "C" to bd("7"))))
        val total = s.answers.fold(BigDecimal.ZERO) { acc, a -> acc.add(a.value) }
        assertEquals("87500.00", total.toPlainString())
    }

    @Test fun zeroRatioAndNoPartnersAreRejected() {
        assertTrue(PartnershipSolver.profitShare(bd("1000"), listOf("A" to bd("0"))) is Outcome.Invalid)
        assertTrue(PartnershipSolver.profitShare(bd("1000"), emptyList()) is Outcome.Invalid)
    }
}
