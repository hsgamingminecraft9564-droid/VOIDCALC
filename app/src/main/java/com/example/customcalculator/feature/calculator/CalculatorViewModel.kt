package com.example.customcalculator.feature.calculator

import androidx.lifecycle.ViewModel
import com.example.customcalculator.core.design.CalculatorTheme
import com.example.customcalculator.core.design.CalculatorThemes
import com.example.customcalculator.core.math.CalcEngine
import com.example.customcalculator.core.math.CalcError
import com.example.customcalculator.core.math.EvalResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CalcUiState(
    val expression: String = "",
    val result: String = "",
    val error: CalcError? = null,
    val justEvaluated: Boolean = false,
)

private val OPERATORS = setOf("+", "−", "×", "÷")
private val TRAILING_NUMBER = Regex("(\\d+\\.?\\d*|\\.\\d+)$")

class CalculatorViewModel : ViewModel() {
    private val _state = MutableStateFlow(CalcUiState())
    val state: StateFlow<CalcUiState> = _state.asStateFlow()

    private val _theme = MutableStateFlow(CalculatorThemes.all.first())
    val theme: StateFlow<CalculatorTheme> = _theme.asStateFlow()

    private val _language = MutableStateFlow(AppLanguage.SYSTEM)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun setLanguage(choice: AppLanguage) {
        _language.value = choice
    }

    fun onKey(key: String) {
        val s = _state.value
        _state.value = when (key) {
            "AC" -> CalcUiState()
            "⌫" -> if (s.justEvaluated) CalcUiState() else CalcUiState(s.expression.dropLast(1)).withPreview()
            "=" -> equalsPressed(s)
            "±" -> toggleSign(s)
            "( )" -> insertParenthesis(s)
            else -> {
                val base = when {
                    !s.justEvaluated -> s.expression
                    key in OPERATORS -> s.result   // continue from the last result
                    else -> ""                     // a digit starts a new calculation
                }
                CalcUiState(expression = base + key).withPreview()
            }
        }
    }

    fun updateTheme(theme: CalculatorTheme) {
        if (theme.validationErrors().isEmpty()) _theme.value = theme
    }

    private fun equalsPressed(s: CalcUiState): CalcUiState {
        if (s.justEvaluated || s.expression.isEmpty()) return s
        return when (val r = CalcEngine.evaluate(s.expression)) {
            is EvalResult.Success -> s.copy(result = CalcEngine.format(r.value), error = null, justEvaluated = true)
            is EvalResult.Failure -> s.copy(result = "", error = r.error)
        }
    }

    /** Flips the sign of the number being typed, or of the last result after "=". */
    private fun toggleSign(s: CalcUiState): CalcUiState {
        val base = if (s.justEvaluated) s.result else s.expression
        val match = TRAILING_NUMBER.find(base) ?: return s
        val before = base.substring(0, match.range.first)
        val unaryMinus = before.endsWith("-") &&
            (before.length == 1 || before[before.length - 2] in "+−×÷*/(^-")
        val flipped = if (unaryMinus) before.dropLast(1) + match.value else before + "-" + match.value
        return CalcUiState(expression = flipped).withPreview()
    }

    /** Opens a bracket, or closes one if a bracket is still open and the input ends with a number. */
    private fun insertParenthesis(s: CalcUiState): CalcUiState {
        val base = if (s.justEvaluated) "" else s.expression
        val open = base.count { it == '(' }
        val close = base.count { it == ')' }
        val last = base.lastOrNull()
        val closeNow = open > close && last != null && (last.isDigit() || last == ')' || last == '.')
        return CalcUiState(expression = base + (if (closeNow) ")" else "(")).withPreview()
    }

    /** Live preview: shows the result while typing, and stays blank while the input is incomplete. */
    private fun CalcUiState.withPreview(): CalcUiState {
        if (expression.isEmpty()) return CalcUiState()
        val r = CalcEngine.evaluate(expression)
        return copy(result = if (r is EvalResult.Success) CalcEngine.format(r.value) else "")
    }
}
