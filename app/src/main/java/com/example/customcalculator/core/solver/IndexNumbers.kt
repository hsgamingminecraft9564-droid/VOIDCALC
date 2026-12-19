package com.example.customcalculator.core.solver

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Price index numbers. Base year is 0 and current year is 1.
 * Each item gives p0, q0 (base year) and p1, q1 (current year).
 * Results are rounded to 2 decimals, half up, only at the end.
 */
object IndexNumbers {
    private val MC = MathContext.DECIMAL128
    private val HUNDRED = BigDecimal(100)

    data class Item(val p0: BigDecimal, val q0: BigDecimal, val p1: BigDecimal, val q1: BigDecimal)

    fun laspeyres(items: List<Item>): Solution {
        validate(items)
        val num = total(items) { it.p1.multiply(it.q0) }
        val den = total(items) { it.p0.multiply(it.q0) }
        return indexSolution("Laspeyres index", "sum(p1 x q0)", num, "sum(p0 x q0)", den)
    }

    fun paasche(items: List<Item>): Solution {
        validate(items)
        val num = total(items) { it.p1.multiply(it.q1) }
        val den = total(items) { it.p0.multiply(it.q1) }
        return indexSolution("Paasche index", "sum(p1 x q1)", num, "sum(p0 x q1)", den)
    }

    /** Fisher index = square root of (Laspeyres x Paasche), using unrounded values. Double is used only for the root. */
    fun fisher(items: List<Item>): Solution {
        validate(items)
        val lRaw = rawIndex(total(items) { it.p1.multiply(it.q0) }, total(items) { it.p0.multiply(it.q0) }, "Laspeyres")
        val pRaw = rawIndex(total(items) { it.p1.multiply(it.q1) }, total(items) { it.p0.multiply(it.q1) }, "Paasche")
        val root = Math.sqrt(lRaw.toDouble() * pRaw.toDouble())
        // Self-check: a geometric mean of two values must lie between them.
        if (root < lRaw.min(pRaw).toDouble() || root > lRaw.max(pRaw).toDouble()) {
            throw SolverException("Fisher check failed: result is outside the Laspeyres and Paasche range")
        }
        val answer = BigDecimal.valueOf(root).setScale(2, RoundingMode.HALF_UP)
        return Solution("Fisher index", answer, listOf(
            Step("Laspeyres (unrounded) = ${lRaw.setScale(4, RoundingMode.HALF_UP).toPlainString()}"),
            Step("Paasche (unrounded) = ${pRaw.setScale(4, RoundingMode.HALF_UP).toPlainString()}"),
            Step("Fisher = sqrt(L x P) = $root"),
            Step("Rounded to 2 decimals = ${answer.toPlainString()}"),
        ))
    }

    private fun indexSolution(label: String, numLabel: String, num: BigDecimal, denLabel: String, den: BigDecimal): Solution {
        val raw = rawIndex(num, den, label)
        val answer = raw.setScale(2, RoundingMode.HALF_UP)
        return Solution(label, answer, listOf(
            Step("$numLabel = ${num.toPlainString()}"),
            Step("$denLabel = ${den.toPlainString()}"),
            Step("$label = ${num.toPlainString()} / ${den.toPlainString()} x 100 = ${raw.setScale(4, RoundingMode.HALF_UP).toPlainString()}"),
            Step("Rounded to 2 decimals = ${answer.toPlainString()}"),
        ))
    }

    private fun rawIndex(num: BigDecimal, den: BigDecimal, name: String): BigDecimal {
        if (den.signum() == 0) throw SolverException("$name: the denominator is zero")
        return num.divide(den, MC).multiply(HUNDRED)
    }

    private fun total(items: List<Item>, value: (Item) -> BigDecimal): BigDecimal =
        items.fold(BigDecimal.ZERO) { acc, item -> acc.add(value(item)) }

    private fun validate(items: List<Item>) {
        if (items.isEmpty()) throw SolverException("Enter at least one item")
        for (item in items) {
            if (item.p0.signum() <= 0 || item.p1.signum() <= 0) throw SolverException("Prices must be greater than zero")
            if (item.q0.signum() < 0 || item.q1.signum() < 0) throw SolverException("Quantities cannot be negative")
        }
    }
}
