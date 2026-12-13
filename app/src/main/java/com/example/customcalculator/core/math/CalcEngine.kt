package com.example.customcalculator.core.math

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

// Pure Kotlin expression engine: no Android or Compose imports.
// + - * / ^ and % use BigDecimal. sqrt, trig and log use double precision and are rounded to 15 digits.

enum class CalcError(val message: String) {
    EMPTY("Enter a calculation"),
    TOO_LONG("Calculation is too long"),
    SYNTAX("Check the calculation"),
    DIVIDE_BY_ZERO("Cannot divide by zero"),
    DOMAIN("Result is undefined"),
    OVERFLOW("Number is too large"),
}

sealed interface EvalResult {
    data class Success(val value: BigDecimal) : EvalResult
    data class Failure(val error: CalcError) : EvalResult
}

object CalcEngine {
    const val MAX_LENGTH = 200

    fun evaluate(expression: String): EvalResult {
        if (expression.isBlank()) return EvalResult.Failure(CalcError.EMPTY)
        if (expression.length > MAX_LENGTH) return EvalResult.Failure(CalcError.TOO_LONG)
        return try {
            EvalResult.Success(Parser(tokenize(expression)).parse())
        } catch (e: CalcException) {
            EvalResult.Failure(e.error)
        }
    }

    /** Presentation only. The stored value stays exact; rounding happens here. */
    fun format(value: BigDecimal): String {
        val r = value.round(DISPLAY).stripTrailingZeros()
        val magnitude = r.precision() - r.scale() - 1
        return if (magnitude in -9..14) r.toPlainString() else r.toString()
    }
}

private val MATH = MathContext.DECIMAL128
private val SCIENTIFIC = MathContext(15, RoundingMode.HALF_EVEN)
private val DISPLAY = MathContext(12, RoundingMode.HALF_EVEN)
private val HUNDRED = BigDecimal(100)
private val PI = BigDecimal("3.14159265358979323846264338327950288")
private const val MAX_EXPONENT = 1000

private val FUNCTIONS: Map<String, (Double) -> Double> = mapOf(
    "sqrt" to { x: Double -> Math.sqrt(x) },
    "sin" to { x: Double -> Math.sin(Math.toRadians(x)) },
    "cos" to { x: Double -> Math.cos(Math.toRadians(x)) },
    "tan" to { x: Double -> Math.tan(Math.toRadians(x)) },
    "log" to { x: Double -> Math.log10(x) },
    "ln" to { x: Double -> Math.log(x) },
)

private class CalcException(val error: CalcError) : RuntimeException()

private sealed interface Token {
    class Num(val value: BigDecimal) : Token
    class Op(val symbol: Char) : Token
    class Word(val name: String) : Token
    object Open : Token
    object Close : Token
}

private fun tokenize(input: String): List<Token> {
    val s = input.replace('×', '*').replace('÷', '/').replace('−', '-')
    val out = ArrayList<Token>()
    var i = 0
    while (i < s.length) {
        val c = s[i]
        when {
            c.isWhitespace() -> i++
            c.isDigit() || c == '.' -> {
                val start = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                val number = s.substring(start, i).toBigDecimalOrNull() ?: throw CalcException(CalcError.SYNTAX)
                out += Token.Num(number)
            }
            c.isLetter() -> {
                val start = i
                while (i < s.length && s[i].isLetter()) i++
                out += Token.Word(s.substring(start, i).lowercase())
            }
            c in "+-*/^%" -> { out += Token.Op(c); i++ }
            c == '(' -> { out += Token.Open; i++ }
            c == ')' -> { out += Token.Close; i++ }
            else -> throw CalcException(CalcError.SYNTAX)
        }
    }
    return out
}

// Grammar, lowest to highest precedence:
// expr := term (('+'|'-') term ['%'])*   term := unary (('*'|'/') unary)*
// unary := ('-'|'+') unary | power       power := primary ('^' unary)?
// primary := number | '(' expr ')' | function '(' expr ')' | 'pi'
private class Parser(private val tokens: List<Token>) {
    private var pos = 0

    fun parse(): BigDecimal {
        var v = expr()
        while (isOp('%')) { pos++; v = v.divide(HUNDRED, MATH) }
        if (pos != tokens.size) throw CalcException(CalcError.SYNTAX)
        return v
    }

    private fun peek(): Token? = tokens.getOrNull(pos)

    private fun isOp(vararg symbols: Char): Boolean {
        val t = peek()
        return t is Token.Op && t.symbol in symbols
    }

    private fun expr(): BigDecimal {
        var left = term()
        while (isOp('+', '-')) {
            val op = (tokens[pos++] as Token.Op).symbol
            var right = term()
            // "200 + 10%" means 10% of 200, as on a standard calculator
            if (isOp('%')) { pos++; right = left.multiply(right).divide(HUNDRED, MATH) }
            left = if (op == '+') left.add(right) else left.subtract(right)
        }
        return left
    }

    private fun term(): BigDecimal {
        var left = unary()
        while (isOp('*', '/')) {
            val op = (tokens[pos++] as Token.Op).symbol
            val right = unary()
            left = if (op == '*') {
                left.multiply(right, MATH)
            } else {
                if (right.signum() == 0) throw CalcException(CalcError.DIVIDE_BY_ZERO)
                left.divide(right, MATH)
            }
        }
        return left
    }

    private fun unary(): BigDecimal = when {
        isOp('-') -> { pos++; unary().negate() }
        isOp('+') -> { pos++; unary() }
        else -> power()
    }

    private fun power(): BigDecimal {
        val base = primary()
        if (!isOp('^')) return base
        pos++
        return raise(base, unary()) // right-associative, so 2^3^2 = 2^9
    }

    private fun primary(): BigDecimal = when (val t = peek() ?: throw CalcException(CalcError.SYNTAX)) {
        is Token.Num -> { pos++; t.value }
        is Token.Word -> { pos++; word(t.name) }
        Token.Open -> group()
        else -> throw CalcException(CalcError.SYNTAX)
    }

    private fun group(): BigDecimal {
        if (peek() != Token.Open) throw CalcException(CalcError.SYNTAX)
        pos++
        val v = expr()
        if (peek() != Token.Close) throw CalcException(CalcError.SYNTAX)
        pos++
        return v
    }

    private fun raise(base: BigDecimal, exp: BigDecimal): BigDecimal {
        val e = exp.stripTrailingZeros()
        if (e.scale() <= 0) {
            if (e.abs() > BigDecimal(MAX_EXPONENT)) throw CalcException(CalcError.OVERFLOW)
            val n = e.toInt()
            if (n >= 0) return base.pow(n, MATH)
            if (base.signum() == 0) throw CalcException(CalcError.DIVIDE_BY_ZERO)
            return BigDecimal.ONE.divide(base.pow(-n, MATH), MATH)
        }
        val r = Math.pow(base.toDouble(), exp.toDouble())
        if (r.isNaN() || r.isInfinite()) throw CalcException(CalcError.DOMAIN)
        return BigDecimal.valueOf(r).round(SCIENTIFIC)
    }

    private fun word(name: String): BigDecimal {
        if (name == "pi" || name == "π") return PI
        val f = FUNCTIONS[name] ?: throw CalcException(CalcError.SYNTAX)
        val r = f(group().toDouble())
        if (r.isNaN() || r.isInfinite()) throw CalcException(CalcError.DOMAIN)
        return BigDecimal.valueOf(r).round(SCIENTIFIC)
    }
}
