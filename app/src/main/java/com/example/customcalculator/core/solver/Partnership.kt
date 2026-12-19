package com.example.customcalculator.core.solver

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Partnership accounts: interest on capital and drawings, manager's commission and profit sharing. */
object Partnership {
    private val MC = MathContext.DECIMAL128
    private val HUNDRED = BigDecimal(100)

    fun interestOnCapital(capital: BigDecimal, ratePercent: BigDecimal): Solution {
        requirePositive(capital, "Capital")
        requireNonNegative(ratePercent, "Rate")
        val answer = capital.multiply(ratePercent).divide(HUNDRED, MC).setScale(2, RoundingMode.HALF_UP)
        return Solution("Interest on capital", answer, listOf(
            Step("Interest = capital x rate / 100 = ${capital.toPlainString()} x ${ratePercent.toPlainString()} / 100"),
            Step("Interest = ${answer.toPlainString()}"),
        ))
    }

    /** Equal amount taken each month. Assumes each amount is taken at the start of its month. Teacher to confirm this convention. */
    fun interestOnDrawings(monthlyAmount: BigDecimal, months: Int, ratePercent: BigDecimal): Solution {
        requirePositive(monthlyAmount, "Monthly drawings")
        requireNonNegative(ratePercent, "Rate")
        if (months !in 1..12) throw SolverException("Months must be between 1 and 12")
        val total = monthlyAmount.multiply(BigDecimal(months))
        val averageMonths = BigDecimal(months + 1).divide(BigDecimal(2), MC)
        val raw = total.multiply(ratePercent).divide(HUNDRED, MC).multiply(averageMonths).divide(BigDecimal(12), MC)
        val answer = raw.setScale(2, RoundingMode.HALF_UP)
        return Solution("Interest on drawings", answer, listOf(
            Step("Total drawings = ${monthlyAmount.toPlainString()} x $months = ${total.toPlainString()}"),
            Step("Average months = (n + 1) / 2 = ${averageMonths.toPlainString()}"),
            Step("Interest = total x rate / 100 x average months / 12 = ${raw.setScale(4, RoundingMode.HALF_UP).toPlainString()}"),
            Step("Rounded to 2 decimals = ${answer.toPlainString()}"),
        ))
    }

    /** Commission on profit after charging the commission: C = P x r / (100 + r). */
    fun commissionOnProfitAfter(profit: BigDecimal, ratePercent: BigDecimal): Solution {
        requirePositive(profit, "Profit")
        requireNonNegative(ratePercent, "Rate")
        val answer = profit.multiply(ratePercent).divide(HUNDRED.add(ratePercent), MC).setScale(2, RoundingMode.HALF_UP)
        return Solution("Commission on profit after commission", answer, listOf(
            Step("Commission = P x r / (100 + r) = ${profit.toPlainString()} x ${ratePercent.toPlainString()} / (100 + ${ratePercent.toPlainString()})"),
            Step("Commission = ${answer.toPlainString()}"),
        ))
    }

    /** Commission on profit before charging the commission: C = P x r / 100. */
    fun commissionOnProfitBefore(profit: BigDecimal, ratePercent: BigDecimal): Solution {
        requirePositive(profit, "Profit")
        requireNonNegative(ratePercent, "Rate")
        val answer = profit.multiply(ratePercent).divide(HUNDRED, MC).setScale(2, RoundingMode.HALF_UP)
        return Solution("Commission on profit before commission", answer, listOf(
            Step("Commission = P x r / 100 = ${profit.toPlainString()} x ${ratePercent.toPlainString()} / 100"),
            Step("Commission = ${answer.toPlainString()}"),
        ))
    }

    /** Splits the distributable profit by profit-sharing ratio. The last partner takes the rounding difference, so the total is exact. */
    fun profitShare(distributable: BigDecimal, ratios: List<Int>): List<Solution> {
        requireNonNegative(distributable, "Distributable profit")
        if (ratios.isEmpty() || ratios.any { it <= 0 }) throw SolverException("Each ratio must be a positive whole number")
        val totalRatio = ratios.sum()
        val result = ArrayList<Solution>()
        var allocated = BigDecimal.ZERO
        for ((i, ratio) in ratios.withIndex()) {
            val share = if (i == ratios.lastIndex) {
                distributable.subtract(allocated)
            } else {
                distributable.multiply(BigDecimal(ratio)).divide(BigDecimal(totalRatio), MC).setScale(2, RoundingMode.HALF_UP)
            }
            if (share.signum() < 0) throw SolverException("A share came out negative")
            allocated = allocated.add(share)
            result.add(Solution("Partner ${i + 1} share", share, listOf(
                Step("Share = distributable x ratio / total ratio = ${distributable.toPlainString()} x $ratio / $totalRatio"),
                Step("Share = ${share.toPlainString()}"),
            )))
        }
        if (allocated.compareTo(distributable) != 0) throw SolverException("Shares do not add up to the distributable profit")
        return result
    }

    private fun requirePositive(value: BigDecimal, name: String) {
        if (value.signum() <= 0) throw SolverException("$name must be greater than zero")
    }

    private fun requireNonNegative(value: BigDecimal, name: String) {
        if (value.signum() < 0) throw SolverException("$name cannot be negative")
    }
}
