package com.example.customcalculator.feature.calculator

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import com.example.customcalculator.core.design.CalculatorTheme
import com.example.customcalculator.core.design.CalculatorThemes
import com.example.customcalculator.core.math.CalcEngine
import com.example.customcalculator.core.math.EvalResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.math.BigDecimal

sealed interface Wallpaper {
    data class Picked(val uri: Uri) : Wallpaper
    data class BuiltIn(val resId: Int) : Wallpaper
}

data class CalcUiState(
    val expression: String = "",
    val result: String = "",
    val error: com.example.customcalculator.core.math.CalcError? = null,
    val justEvaluated: Boolean = false,
)

data class HistoryItem(val expression: String, val result: String)

enum class CalcTab { CALCULATOR, HISTORY, MEMORY, AI }

private val OPERATORS = setOf("+", "−", "×", "÷")
private val TRAILING_NUMBER = Regex("(\\d+\\.?\\d*|\\.\\d+)$")
private const val HISTORY_LIMIT = 50

class CalculatorViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AppStore(application)
    private val saved: SavedState = store.load()

    private val _state = MutableStateFlow(
        if (saved.justEvaluated && saved.result.isNotEmpty()) {
            CalcUiState(expression = saved.expression, result = saved.result, justEvaluated = true)
        } else {
            CalcUiState(expression = saved.expression).withPreview()
        }
    )
    val state: StateFlow<CalcUiState> = _state.asStateFlow()

    private val _theme = MutableStateFlow(saved.theme)
    val theme: StateFlow<CalculatorTheme> = _theme.asStateFlow()

    private val _language = MutableStateFlow(saved.language)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _tab = MutableStateFlow(runCatching { CalcTab.valueOf(saved.tab) }.getOrDefault(CalcTab.CALCULATOR))
    val tab: StateFlow<CalcTab> = _tab.asStateFlow()

    private val _history = MutableStateFlow(saved.history)
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    private val _memory = MutableStateFlow(saved.memory)
    val memory: StateFlow<BigDecimal> = _memory.asStateFlow()

    private val _background = MutableStateFlow(saved.background)
    val background: StateFlow<Wallpaper?> = _background.asStateFlow()

    private val _sound = MutableStateFlow(saved.sound)
    val sound: StateFlow<SoundSettings> = _sound.asStateFlow()

    private val _results = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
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
                    key in OPERATORS -> s.result
                    else -> ""
                }
                CalcUiState(expression = base + key).withPreview()
            }
        }
        persist()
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
        persist()
    }

    fun setTab(tab: CalcTab) {
        _tab.value = tab
        persist()
    }

    /** Puts a past calculation back on the calculator, ready to edit or repeat. */
    fun reuse(item: HistoryItem) {
        _tab.value = CalcTab.CALCULATOR
        _state.value = CalcUiState(expression = item.expression).withPreview()
        persist()
    }

    fun clearHistory() {
        _history.value = emptyList()
        persist()
    }

    fun setBackground(uri: Uri) {
        runCatching {
            getApplication<Application>().contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        _background.value = Wallpaper.Picked(uri)
        persist()
    }

    fun setBuiltInWallpaper(resId: Int) {
        _background.value = Wallpaper.BuiltIn(resId)
        persist()
    }

    fun removeBackground() {
        _background.value = null
        persist()
    }

    fun updateSound(settings: SoundSettings) {
        _sound.value = settings
        persist()
    }

    fun updateTheme(theme: CalculatorTheme) {
        if (theme.validationErrors().isEmpty()) {
            if (theme.id != _theme.value.id) {
                theme.wallpaperId?.let { id ->
                    wallpaperOptions().firstOrNull { it.id == id }?.let { _background.value = Wallpaper.BuiltIn(it.resId) }
                }
            }
            _theme.value = theme
            persist()
        }
    }

    fun setLanguage(choice: AppLanguage) {
        _language.value = choice
        persist()
    }

    private val handler = Handler(Looper.getMainLooper())
    private val saveNow = Runnable { writeNow() }

    /** Waits briefly so a fast run of key presses causes one write instead of one per key. */
    private fun persist() {
        handler.removeCallbacks(saveNow)
        handler.postDelayed(saveNow, 400)
    }

    /** Writes immediately. Called when the app is left, so nothing is lost if the system closes it. */
    fun flush() {
        handler.removeCallbacks(saveNow)
        writeNow()
    }

    override fun onCleared() {
        flush()
        super.onCleared()
    }

    private fun writeNow() {
        store.save(
            SavedState(
                theme = _theme.value,
                language = _language.value,
                sound = _sound.value,
                background = _background.value,
                history = _history.value,
                memory = _memory.value,
                expression = _state.value.expression,
                result = _state.value.result,
                justEvaluated = _state.value.justEvaluated,
                tab = _tab.value.name,
            )
        )
    }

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
