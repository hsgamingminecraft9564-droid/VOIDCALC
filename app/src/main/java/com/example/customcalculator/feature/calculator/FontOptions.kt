package com.example.customcalculator.feature.calculator

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.example.customcalculator.R

/** A font choice for the keypad. resId is null for the built-in system families. */
data class FontOption(val id: String, val label: String, val resId: Int? = null)

private val BUILT_IN = listOf(
    FontOption("system", "System"),
    FontOption("mono", "Mono"),
    FontOption("serif", "Serif"),
)

// Cleared for public distribution: free for personal and commercial use.
private val CLEARED = listOf(
    FontOption("tokyo_matcha", "Tokyo Matcha", R.font.tokyo_matcha),
    FontOption("capture_it", "Capture it", R.font.capture_it),
)

/** Restricted fonts come from the edition's FontCatalog. The personal build adds them; the store build does not. */
fun fontOptions(): List<FontOption> = BUILT_IN + CLEARED + FontCatalog.restricted

@Composable
fun fontFamilyFor(id: String): FontFamily {
    val resId = fontOptions().firstOrNull { it.id == id }?.resId
    return when {
        resId != null -> FontFamily(Font(resId))
        id == "mono" -> FontFamily.Monospace
        id == "serif" -> FontFamily.Serif
        else -> FontFamily.Default
    }
}
