package com.example.customcalculator.feature.calculator

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/** Shows content in the chosen language. A null locale keeps the device language. Uses API 21 calls only. */
@Composable
fun LocalizedContent(locale: Locale?, content: @Composable () -> Unit) {
    if (locale == null) {
        content()
        return
    }
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val (context, config) = remember(locale, baseConfig) {
        val config = Configuration(baseConfig)
        config.locale = locale   // the field form works on API 21; setLocale() needs API 24
        baseContext.createConfigurationContext(config) to config
    }
    CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides config) {
        content()
    }
}
