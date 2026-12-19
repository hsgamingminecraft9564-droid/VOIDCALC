package com.example.customcalculator.core.solver

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs

/** Karl Pearson correlation and the two regression coefficients for paired X and Y values. */
object Correlation {
    private val MC = MathContext.DECIMAL128

    private data class Parts(val numer: BigDecimal, val denX: BigDecimal, val denY: BigDecimal)

    fun pearsonR(x: List<BigDecimal>, y: List<BigDecimal>): Solution {
        val r = rawR(x, y)
        val answer = BigDecimal.valueOf(r).setScale(4, RoundingMode.HALF_UP)
        return Solution("Karl Pearson correlation r", answer, listOf(
            Step("n = ${x.size}"),
            Step("Sum X = ${sum(x).toPlainString()}, Sum Y = ${sum(y).toPlainString()}"),
            Step("Sum XY = ${cross(x, y).toPlainString()}"),
            Step("r = (n x Sum XY - Sum X x Sum Y) / sqrt((n x Sum X2 - (Sum X)^2) x (n x Sum Y2 - (Sum Y)^2)) = $r"),
            Step("Checked with the deviation-from-mean method"),
            Step("Rounded to 4 decimals = ${answer.toPlainString()}"),
        ))
    }

    /** Returns (byx, bxy): byx = Sxy / Sxx predicts Y from X; bxy = Sxy / Syy predicts X from Y. */
    fun regressionCoefficients(x: List<BigDecimal>, y: List<BigDecimal>): Pair<Solution, Solution> {
        val r = rawR(x, y)
        val p = parts(x, y)
        val byx = p.numer.divide(p.denX, MC)
        val bxy = p.numer.divide(p.denY, MC)
        // Self-check: r squared must equal byx x bxy.
        if (abs(byx.toDouble() * bxy.toDouble() - r * r) > 1e-9) {
            throw SolverException("Verification failed: r squared does not equal byx x bxy")
        }
        val byxAnswer = byx.setScale(4, RoundingMode.HALF_UP)
        val bxyAnswer = bxy.setScale(4, RoundingMode.HALF_UP)
        return Pair(
            Solution("Regression coefficient byx (Y on X)", byxAnswer, listOf(
                Step("byx = Sxy / Sxx = ${p.numer.toPlainString()} / ${p.denX.toPlainString()} = ${byx.setScale(4, RoundingMode.HALF_UP).toPlainString()}"),
                Step("Rounded to 4 decimals = ${byxAnswer.toPlainString()}"),
            )),
            Solution("Regression coefficient bxy (X on Y)", bxyAnswer, listOf(
                Step("bxy = Sxy / Syy = ${p.numer.toPlainString()} / ${p.denY.toPlainString()} = ${bxy.setScale(4, RoundingMode.HALF_UP).toPlainString()}"),
                Step("Rounded to 4 decimals = ${bxyAnswer.toPlainString()}"),
            )),
        )
    }

    private fun rawR(x: List<BigDecimal>, y: List<BigDecimal>): Double {
        val p = parts(x, y)
        val r = p.numer.toDouble() / Math.sqrt(p.denX.toDouble() * p.denY.toDouble())
        // Second method: deviation from the means. The two must agree.
        if (abs(r - deviationR(x, y)) > 1e-9) throw SolverException("Verification failed: the two methods disagree")
        return r
    }

    private fun parts(x: List<BigDecimal>, y: List<BigDecimal>): Parts {
        if (x.size != y.size) throw SolverException("X and Y must have the same number of values")
        if (x.size < 3) throw SolverException("At least 3 pairs are needed")
        val n = BigDecimal(x.size)
        val numer = n.multiply(cross(x, y)).subtract(sum(x).multiply(sum(y)))
        val denX = n.multiply(cross(x, x)).subtract(sum(x).multiply(sum(x)))
        val denY = n.multiply(cross(y, y)).subtract(sum(y).multiply(sum(y)))
        if (denX.signum() <= 0 || denY.signum() <= 0) {
            throw SolverException("X or Y has no variation, so correlation is undefined")
        }
        return Parts(numer, denX, denY)
    }

    private fun deviationR(x: List<BigDecimal>, y: List<BigDecimal>): Double {
        val n = BigDecimal(x.size)
        val mx = sum(x).divide(n, MC)
        val my = sum(y).divide(n, MC)
        var sdxy = BigDecimal.ZERO
        var sdxx = BigDecimal.ZERO
        var sdyy = BigDecimal.ZERO
        for (i in x.indices) {
            val dx = x[i].subtract(mx)
            val dy = y[i].subtract(my)
            sdxy = sdxy.add(dx.multiply(dy))
            sdxx = sdxx.add(dx.multiply(dx))
            sdyy = sdyy.add(dy.multiply(dy))
        }
        return sdxy.toDouble() / Math.sqrt(sdxx.toDouble() * sdyy.toDouble())
    }

    private fun sum(values: List<BigDecimal>): BigDecimal = values.fold(BigDecimal.ZERO) { acc, v -> acc.add(v) }

    private fun cross(a: List<BigDecimal>, b: List<BigDecimal>): BigDecimal =
        a.indices.fold(BigDecimal.ZERO) { acc, i -> acc.add(a[i].multiply(b[i])) }
}
