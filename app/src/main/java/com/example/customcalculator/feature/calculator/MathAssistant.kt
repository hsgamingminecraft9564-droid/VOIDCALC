package com.example.customcalculator.feature.calculator

import com.example.customcalculator.core.math.CalcEngine
import com.example.customcalculator.core.math.CalcError
import com.example.customcalculator.core.math.EvalResult
import java.math.BigDecimal
import java.math.MathContext

enum class AiProblem { EMPTY, UNKNOWN, NO_SOLUTION }

sealed interface AiResult {
    data class Solved(val steps: List<String>, val answer: String) : AiResult
    data class Failed(val problem: AiProblem, val engineError: CalcError? = null) : AiResult
}

/**
 * On-device solver for question types it can check exactly: arithmetic, percentages and linear equations.
 * It is not a chatbot and does not guess. Every answer comes from written steps and exact decimal arithmetic.
 */
object MathAssistant {
    val examples = listOf("2x + 3 = 7", "15% of 80", "(12 + 8) × 2", "sqrt(144) + 3^2", "sin(30) + 1")

    private val MC = MathContext.DECIMAL128
    private val PERCENT = Regex("^(\\d+(?:\\.\\d+)?)\\s*(?:%|percent)\\s*of\\s+(\\d+(?:\\.\\d+)?)$", RegexOption.IGNORE_CASE)
    private val LINEAR = Regex(
        "^([+-]?\\d*(?:\\.\\d+)?)x\\s*([+-]\\s*\\d+(?:\\.\\d+)?)?\\s*=\\s*([+-]?\\d+(?:\\.\\d+)?)$",
        RegexOption.IGNORE_CASE,
    )
    private val TRIG = Regex("sin|cos|tan", RegexOption.IGNORE_CASE)

    fun solve(raw: String): AiResult {
        val text = raw.trim().replace('−', '-').replace('×', '*').replace('÷', '/')
        if (text.isEmpty()) return AiResult.Failed(AiProblem.EMPTY)
        PERCENT.matchEntire(text)?.let { return percent(it) }
        LINEAR.matchEntire(text)?.let { return linear(it) }
        return expression(text)
    }

    private fun percent(m: MatchResult): AiResult {
        val rate = BigDecimal(m.groupValues[1])
        val base = BigDecimal(m.groupValues[2])
        val fraction = rate.divide(BigDecimal(100), MC)
        val result = fraction.multiply(base, MC)
        return AiResult.Solved(
            steps = listOf(
                "${fmt(rate)}% = ${fmt(rate)} ÷ 100 = ${fmt(fraction)}",
                "${fmt(fraction)} × ${fmt(base)} = ${fmt(result)}",
            ),
            answer = fmt(result),
        )
    }

    private fun linear(m: MatchResult): AiResult {
        val a = coefficient(m.groupValues[1])
        val b = m.groupValues[2].filterNot { it.isWhitespace() }.let { if (it.isEmpty()) BigDecimal.ZERO else BigDecimal(it) }
        val c = BigDecimal(m.groupValues[3])
        if (a.signum() == 0) return AiResult.Failed(AiProblem.NO_SOLUTION)
        val rhs = c.subtract(b)
        val x = rhs.divide(a, MC)
        val lhs = if (b.signum() == 0) "${term(a)}x" else "${term(a)}x ${signed(b)}"
        val steps = mutableListOf("Equation: $lhs = ${fmt(c)}")
        if (b.signum() != 0) {
            steps += "Subtract ${fmt(b)} from both sides: ${term(a)}x = ${fmt(c)} - ${fmt(b)} = ${fmt(rhs)}"
        }
        steps += "Divide both sides by ${fmt(a)}: x = ${fmt(rhs)} ÷ ${fmt(a)} = ${fmt(x)}"
        return AiResult.Solved(steps, "x = ${fmt(x)}")
    }

    private fun expression(text: String): AiResult = when (val r = CalcEngine.evaluate(text)) {
        is EvalResult.Success -> {
            val steps = mutableListOf("Expression: $text", "Order: brackets and functions, powers, × and ÷, then + and −")
            if (TRIG.containsMatchIn(text)) steps += "Trigonometric functions use degrees."
            steps += "Result: ${fmt(r.value)}"
            AiResult.Solved(steps, fmt(r.value))
        }
        // A syntax error means the question wasn't recognised, so show the list of supported forms instead.
        is EvalResult.Failure -> AiResult.Failed(AiProblem.UNKNOWN, engineError = r.error.takeIf { it != CalcError.SYNTAX })
    }

    private fun coefficient(s: String): BigDecimal = when (s) {
        "", "+" -> BigDecimal.ONE
        "-" -> BigDecimal.ONE.negate()
        else -> BigDecimal(s)
    }

    private fun term(a: BigDecimal): String = when {
        a.compareTo(BigDecimal.ONE) == 0 -> ""
        a.compareTo(BigDecimal.ONE.negate()) == 0 -> "-"
        else -> fmt(a)
    }

    private fun signed(b: BigDecimal): String = if (b.signum() < 0) "- ${fmt(b.negate())}" else "+ ${fmt(b)}"

    private fun fmt(v: BigDecimal): String = CalcEngine.format(v)
}
