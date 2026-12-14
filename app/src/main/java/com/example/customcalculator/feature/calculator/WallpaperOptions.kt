package com.example.customcalculator.feature.calculator

import com.example.customcalculator.R

/** A built-in picture the user can use as the app background. */
data class WallpaperOption(val id: String, val label: String, val resId: Int)

/** The store build includes only the first picture. The personal build adds the rest from WallpaperCatalog. */
fun wallpaperOptions(): List<WallpaperOption> = listOf(
    WallpaperOption("night_steps", "Night steps", R.drawable.wall_night_steps),
) + WallpaperCatalog.restricted
