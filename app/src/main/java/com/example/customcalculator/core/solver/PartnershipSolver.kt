package com.example.customcalculator.core.solver

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** One line of working: what was done, the formula, and the value it produced. */
data class Step(val title: String, val working: String, val value: BigDecimal)

data class Amount(val label: String, val value: BigDecimal)

data class Solution(val answers: List<Amount>, val steps: List<Step>)

sealed interface Outcome {
    data class Ok(val solution: Solution) : Outcome
    data class Invalid(val reason: String) : Outcome
}

/** Drawings are taken at a fixed point in each month over a 12-month year. */
enum class DrawingTiming(val averageMonths: BigDecimal, val label: String) {
    END_OF_MONTH(BigDecimal("5.5"), "drawn at the end of each month"),
    START_OF_MONTH(BigDecimal("6.5"), "drawn at the start of each month"),
}

/**
 * Deterministic partnership calculations. Money is BigDecimal rounded to 2 places (half-up).
 * The average-period convention must be confirmed against the board's method by a teacher before release.
 */
object PartnershipSolver {
    private val MC = MathContext.DECIMAL128
    private val HUNDRED = BigDecimal(100)
    private val TWELVE = BigDecimal(12)

    private fun money(value: BigDecimal): BigDecimal = value.setScale(2, RoundingMode.HALF_UP)

    private fun plain(value: BigDecimal): String = value.stripTrailingZeros().toPlainString()

    fun interestOnDrawings(totalDrawings: BigDecimal, annualRatePercent: BigDecimal, timing: DrawingTiming): Outcome {
        if (totalDrawings.signum() <= 0) return Outcome.Invalid("Total drawings must be greater than zero")
        if (annualRatePercent.signum() < 0) return Outcome.Invalid("Interest rate cannot be negative")

        val steps = mutableListOf<Step>()
        steps += Step("Average period", "${timing.label}: average ${timing.averageMonths} months", timing.averageMonths)
        val rate = annualRatePercent.divide(HUNDRED, MC)
        val interest = totalDrawings.multiply(rate, MC).multiply(timing.averageMonths, MC).divide(TWELVE, MC)
        steps += Step(
            "Interest on drawings",
            "${plain(totalDrawings)} × ${plain(annualRatePercent)}% × ${plain(timing.averageMonths)} ÷ 12",
            money(interest),
        )
        return Outcome.Ok(Solution(listOf(Amount("Interest on drawings", money(interest))), steps))
    }

    /** Shares a profit or loss in the given ratio. Rounding differences go to the last partner. */
    fun profitShare(profit: BigDecimal, partners: List<Pair<String, BigDecimal>>): Outcome {
        if (partners.isEmpty()) return Outcome.Invalid("Enter at least one partner")
        if (partners.any { it.second.signum() <= 0 }) return Outcome.Invalid("Every profit ratio must be greater than zero")

        val totalRatio = partners.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.second) }
        val ratioText = partners.joinToString(":") { plain(it.second) }
        val steps = mutableListOf<Step>()
        steps += Step("Total ratio", ratioText, totalRatio)
        steps += Step("Value of one part", "${plain(profit)} ÷ ${plain(totalRatio)}", money(profit.divide(totalRatio, MC)))

        val shares = partners.map { (name, ratio) ->
            val share = money(profit.multiply(ratio, MC).divide(totalRatio, MC))
            steps += Step("Share of $name", "${plain(profit)} × ${plain(ratio)} ÷ ${plain(totalRatio)}", share)
            name to share
        }.toMutableList()

        val difference = money(profit).subtract(shares.fold(BigDecimal.ZERO) { acc, s -> acc.add(s.second) })
        if (difference.signum() != 0) {
            val last = shares.last()
            shares[shares.lastIndex] = last.first to money(last.second.add(difference))
            steps += Step("Rounding adjustment", "difference ${plain(difference)} added to ${last.first}", difference)
        }
        return Outcome.Ok(Solution(shares.map { Amount(it.first, it.second) }, steps))
    }
}
