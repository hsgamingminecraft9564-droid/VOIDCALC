package com.example.customcalculator.feature.calculator

import java.util.Locale

/** App language choice. tag is null for the device language. Native names are not translated. */
enum class AppLanguage(val tag: String?, val label: String) {
    SYSTEM(null, ""),
    ENGLISH_US("en-US", "English (US)"),
    JAPANESE("ja", "日本語"),
    HINDI("hi", "हिन्दी"),
    NEPALI("ne", "नेपाली"),
    GUJARATI("gu", "ગુજરાતી"),
    MARATHI("mr", "मराठी"),
    BENGALI("bn", "বাংলা"),
    TAMIL("ta", "தமிழ்"),
    TELUGU("te", "తెలుగు"),
    KANNADA("kn", "ಕನ್ನಡ"),
    MALAYALAM("ml", "മലയാളം"),
    PUNJABI("pa", "ਪੰਜਾਬੀ"),
    URDU("ur", "اردو"),
    SPANISH("es", "Español"),
    FRENCH("fr", "Français"),
    GERMAN("de", "Deutsch"),
    PORTUGUESE("pt", "Português"),
    RUSSIAN("ru", "Русский"),
    ARABIC("ar", "العربية"),
    INDONESIAN("id", "Bahasa Indonesia"),
    CHINESE("zh", "中文");

    val locale: Locale? get() = tag?.let { Locale.forLanguageTag(it) }

    companion object {
        fun fromTag(tag: String?): AppLanguage = AppLanguage.entries.firstOrNull { it.tag == tag } ?: SYSTEM
    }
}
