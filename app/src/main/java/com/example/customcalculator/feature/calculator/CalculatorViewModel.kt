package com.example.customcalculator.feature.calculator

import android.net.Uri
import androidx.lifecycle.ViewModel
import com.example.customcalculator.core.design.CalculatorTheme
import com.example.customcalculator.core.design.CalculatorThemes
import com.example.customcalculator.core.math.CalcEngine
import com.example.customcalculator.core.math.EvalResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.math.BigDecimal

data class CalcUiState(
    val expression: String = "",
    val result: String = "",
    val error: com.example.customcalculator.core.math.CalcError? = null,
    val justEvaluated: Boolean = false,
)

sealed interface Wallpaper {
    data class Picked(val uri: Uri) : Wallpaper
    data class BuiltIn(val resId: Int) : Wallpaper
}

data class HistoryItem(val expression: String, val result: String)

enum class CalcTab { CALCULATOR, HISTORY, MEMORY }

private val OPERATORS = setOf("+", "−", "×", "÷")
private val TRAILING_NUMBER = Regex("(\\d+\\.?\\d*|\\.\\d+)$")
private const val HISTORY_LIMIT = 50

class CalculatorViewModel : ViewModel() {
    private val _state = MutableStateFlow(CalcUiState())
    val state: StateFlow<CalcUiState> = _state.asStateFlow()

    private val _theme = MutableStateFlow(CalculatorThemes.all.first())
    val theme: StateFlow<CalculatorTheme> = _theme.asStateFlow()

    private val _language = MutableStateFlow(AppLanguage.SYSTEM)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _tab = MutableStateFlow(CalcTab.CALCULATOR)
    val tab: StateFlow<CalcTab> = _tab.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryItem>>(emptyList())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    private val _memory = MutableStateFlow(BigDecimal.ZERO)
    val memory: StateFlow<BigDecimal> = _memory.asStateFlow()

    private val _background = MutableStateFlow<Wallpaper?>(null)
    val background: StateFlow<Wallpaper?> = _background.asStateFlow()

    private val _sound = MutableStateFlow(SoundSettings())
    val sound: StateFlow<SoundSettings> = _sound.asStateFlow()

    fun updateSound(settings: SoundSettings) { _sound.value = settings }

    private val _results = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Fires once each time a calculation succeeds, so the result sound plays once. */
    val results: SharedFlow<Unit> = _results.asSharedFlow()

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

    /** MC, MR, M+ and M− from the Memory tab. */
    fun memoryKey(key: String) {
        when (key) {
            "MC" -> _memory.value = BigDecimal.ZERO
            "MR" -> {
                _tab.value = CalcTab.CALCULATOR
                onKey(CalcEngine.format(_memory.value))
            }
            "M+" -> currentValue()?.let { _memory.value = _memory.value.add(it) }
            "M−" -> currentValue()?.let { _memory.value = _memory.value.subtract(it) }
        }
    }

    fun setTab(tab: CalcTab) { _tab.value = tab }

    /** Puts a past calculation back on the calculator, ready to edit or repeat. */
    fun reuse(item: HistoryItem) {
        _tab.value = CalcTab.CALCULATOR
        _state.value = CalcUiState(expression = item.expression).withPreview()
    }

    fun clearHistory() { _history.value = emptyList() }

    fun setBackground(uri: Uri) { _background.value = Wallpaper.Picked(uri) }

    fun setBuiltInWallpaper(resId: Int) { _background.value = Wallpaper.BuiltIn(resId) }

    fun removeBackground() { _background.value = null }

    fun updateTheme(theme: CalculatorTheme) {
        if (theme.validationErrors().isEmpty()) {
            if (theme.id != _theme.value.id) {
                theme.wallpaperId?.let { id ->
                    wallpaperOptions().firstOrNull { it.id == id }?.let { _background.value = Wallpaper.BuiltIn(it.resId) }
                }
            }
            _theme.value = theme
        }
    }

    fun setLanguage(choice: AppLanguage) { _language.value = choice }

    private fun currentValue(): BigDecimal? = _state.value.result.toBigDecimalOrNull()

    private fun equalsPressed(s: CalcUiState): CalcUiState {
        if (s.justEvaluated || s.expression.isEmpty()) return s
        return when (val r = CalcEngine.evaluate(s.expression)) {
            is EvalResult.Success -> {
                val text = CalcEngine.format(r.value)
                _history.value = (listOf(HistoryItem(s.expression, text)) + _history.value).take(HISTORY_LIMIT)
                _results.tryEmit(Unit)
                s.copy(result = text, error = null, justEvaluated = true)
            }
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
