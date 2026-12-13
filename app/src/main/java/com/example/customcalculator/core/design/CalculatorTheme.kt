package com.example.customcalculator.core.design

// Theme model with no Compose types. Colours are ARGB longs and fonts are referenced by id, so the model can be serialised later.

enum class KeyShape(val label: String) { ROUNDED("Rounded"), PILL("Pill"), SQUARE("Square") }

data class CalculatorTheme(
    val id: String,
    val name: String,
    val background: Long,
    val backgroundBottom: Long,
    val display: Long,
    val key: Long,
    val functionKey: Long,
    val operatorKey: Long,
    val equalsKey: Long,
    val text: Long,
    val shape: KeyShape = KeyShape.ROUNDED,
    val keyFontId: String = "system",
    val keyFontSp: Int = 26,
    val keyHeightDp: Int = 64,
) {
    /** An empty list means the theme is valid and safe to apply or save. */
    fun validationErrors(): List<String> = buildList {
        if (name.isBlank()) add("Theme name is required")
        if (keyHeightDp !in 40..96) add("Button height must be 40 to 96 dp")
        if (keyFontSp !in 12..40) add("Button text must be 12 to 40 sp")
    }
}

object CalculatorThemes {
    val all: List<CalculatorTheme> = listOf(
        CalculatorTheme("void", "Void", background = 0xFF1B1036L, backgroundBottom = 0xFF07040FL, display = 0x14FFFFFFL,
            key = 0xFF1E1832L, functionKey = 0xFF2C2547L, operatorKey = 0xFFF97316L, equalsKey = 0xFF8B5CF6L, text = 0xFFFFFFFFL),
        CalculatorTheme("lilac", "Lilac", background = 0xFFF8F5FFL, backgroundBottom = 0xFFE8DEFAL, display = 0x66FFFFFFL,
            key = 0xFFFFFFFFL, functionKey = 0xFFEDE7F8L, operatorKey = 0xFFF97316L, equalsKey = 0xFF7C3AEDL, text = 0xFF1E1B2EL),
        CalculatorTheme("midnight", "Midnight", background = 0xFF0B0F19L, backgroundBottom = 0xFF0B0F19L, display = 0xFF111827L,
            key = 0xFF1F2937L, functionKey = 0xFF374151L, operatorKey = 0xFFF59E0BL, equalsKey = 0xFF3B82F6L, text = 0xFFF9FAFBL,
            shape = KeyShape.PILL),
    )

    val accents: List<Long> = listOf(0xFFF97316L, 0xFFF59E0BL, 0xFF8B5CF6L, 0xFF7C3AEDL, 0xFF3B82F6L, 0xFF16A34AL, 0xFFDB2777L, 0xFFDC2626L)
}
