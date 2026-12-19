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
    val glass: Boolean = false,
    val wallpaperId: String? = null,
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
        theme("void", "Void", 0xFF1B1036L, 0xFF07040FL, 0x14FFFFFFL, 0xFF1E1832L, 0xFF2C2547L, 0xFFF97316L, 0xFF8B5CF6L, 0xFFFFFFFFL),
        theme("true_black", "True Black", 0xFF000000L, 0xFF000000L, 0xFF0A0A0AL, 0xFF121212L, 0xFF1C1C1CL, 0xFFF97316L, 0xFF8B5CF6L, 0xFFFFFFFFL),
        theme("lilac", "Lilac", 0xFFF8F5FFL, 0xFFE8DEFAL, 0x66FFFFFFL, 0xFFFFFFFFL, 0xFFEDE7F8L, 0xFFF97316L, 0xFF7C3AEDL, 0xFF1E1B2EL),
        theme("midnight", "Midnight", 0xFF0B0F19L, 0xFF0B0F19L, 0xFF111827L, 0xFF1F2937L, 0xFF374151L, 0xFFF59E0BL, 0xFF3B82F6L, 0xFFF9FAFBL, KeyShape.PILL),
        theme("ocean", "Ocean", 0xFF082F49L, 0xFF041A2BL, 0x14FFFFFFL, 0xFF0C4A6EL, 0xFF075985L, 0xFF38BDF8L, 0xFF0EA5E9L, 0xFFE0F2FEL),
        theme("forest", "Forest", 0xFF14291DL, 0xFF07120CL, 0x14FFFFFFL, 0xFF1F3D2BL, 0xFF2A5239L, 0xFF4ADE80L, 0xFF22C55EL, 0xFFECFDF5L),
        theme("sunset", "Sunset", 0xFF3B0F2EL, 0xFF170616L, 0x14FFFFFFL, 0xFF4A1538L, 0xFF5E1D47L, 0xFFFB7185L, 0xFFF43F5EL, 0xFFFFF1F2L),
        theme("aurora", "Aurora", 0xFF062A2AL, 0xFF02100FL, 0x14FFFFFFL, 0xFF0F3D3DL, 0xFF145353L, 0xFF2DD4BFL, 0xFFA78BFAL, 0xFFECFEFFL),
        theme("slate", "Slate", 0xFF1E293BL, 0xFF0F172AL, 0x14FFFFFFL, 0xFF334155L, 0xFF475569L, 0xFF94A3B8L, 0xFF0EA5E9L, 0xFFF1F5F9L),
        theme("ember", "Ember", 0xFF1C0A00L, 0xFF0A0400L, 0x14FFFFFFL, 0xFF2B1505L, 0xFF3F1F08L, 0xFFEA580CL, 0xFFFACC15L, 0xFFFFF7EDL),
        theme("mono", "Mono", 0xFF111111L, 0xFF000000L, 0xFF1A1A1AL, 0xFF262626L, 0xFF3A3A3AL, 0xFFFFFFFFL, 0xFF9CA3AFL, 0xFFF5F5F5L, KeyShape.SQUARE),
        theme("rose", "Rose", 0xFFFFF1F5L, 0xFFFCE7F3L, 0x66FFFFFFL, 0xFFFFFFFFL, 0xFFFCE4ECL, 0xFFEC4899L, 0xFFBE185DL, 0xFF3F1D2EL),
        theme("mint", "Mint", 0xFFECFDF5L, 0xFFD1FAE5L, 0x66FFFFFFL, 0xFFFFFFFFL, 0xFFE6F7EFL, 0xFF10B981L, 0xFF059669L, 0xFF064E3BL),
        theme("night_glass", "Night Glass", 0xFF120A24L, 0xFF05030AL, 0x14FFFFFFL, 0xFF211A36L, 0xFF30264AL, 0xFFF97316L, 0xFF8B5CF6L, 0xFFFFFFFFL,
            glass = true, wallpaperId = "night_steps"),
        theme("forest_glass", "Forest Glass", 0xFF0B1A12L, 0xFF030805L, 0x14FFFFFFL, 0xFF1E3A2AL, 0xFF2B4D39L, 0xFF4ADE80L, 0xFF22C55EL, 0xFFFFFFFFL,
            glass = true, wallpaperId = "redwood"),
        theme("mountain_glass", "Mountain Glass", 0xFF0E1420L, 0xFF05070CL, 0x14FFFFFFL, 0xFF1D2A3DL, 0xFF2A3B55L, 0xFF60A5FAL, 0xFF3B82F6L, 0xFFFFFFFFL,
            glass = true, wallpaperId = "mountain"),
    )

    val accents: List<Long> = listOf(0xFFF97316L, 0xFFF59E0BL, 0xFF8B5CF6L, 0xFF7C3AEDL, 0xFF3B82F6L, 0xFF16A34AL, 0xFFDB2777L, 0xFFDC2626L)
}

private fun theme(
    id: String, name: String, background: Long, backgroundBottom: Long, display: Long, key: Long,
    functionKey: Long, operatorKey: Long, equalsKey: Long, text: Long, shape: KeyShape = KeyShape.ROUNDED,
    glass: Boolean = false, wallpaperId: String? = null,
) = CalculatorTheme(
    id, name, background, backgroundBottom, display, key, functionKey, operatorKey, equalsKey, text, shape,
    glass = glass, wallpaperId = wallpaperId,
)
