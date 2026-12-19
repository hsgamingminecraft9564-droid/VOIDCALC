package com.example.customcalculator.feature.calculator

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.customcalculator.R
import com.example.customcalculator.core.design.CalculatorTheme
import com.example.customcalculator.core.design.CalculatorThemes
import com.example.customcalculator.core.design.KeyShape
import com.example.customcalculator.core.math.CalcEngine
import com.example.customcalculator.core.math.CalcError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal

private val ROWS = listOf(
    listOf("AC", "±", "%", "÷"),
    listOf("7", "8", "9", "×"),
    listOf("4", "5", "6", "−"),
    listOf("1", "2", "3", "+"),
)
private val OPERATOR_KEYS = setOf("÷", "×", "−", "+")
private val FUNCTION_KEYS = setOf("AC", "±", "%")

@Composable
fun CalculatorScreen(vm: CalculatorViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val theme by vm.theme.collectAsState()
    val language by vm.language.collectAsState()
    val tab by vm.tab.collectAsState()
    val history by vm.history.collectAsState()
    val memory by vm.memory.collectAsState()
    val background by vm.background.collectAsState()
    val sound by vm.sound.collectAsState()
    val context = LocalContext.current
    val feedback = remember { SoundFeedback(context) }
    DisposableEffect(feedback) { onDispose { feedback.release() } }
    val currentSound by rememberUpdatedState(sound)
    LaunchedEffect(feedback) { vm.results.collect { feedback.resultShown(currentSound) } }
    val wallpaper = rememberWallpaper(background)
    var showCustomise by remember { mutableStateOf(false) }
    val pickWallpaper = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.setBackground(uri)
    }

    BackHandler(enabled = tab != CalcTab.CALCULATOR) { vm.setTab(CalcTab.CALCULATOR) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(theme.background), Color(theme.backgroundBottom)))),
    ) {
        if (wallpaper != null) {
            Image(bitmap = wallpaper, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color(theme.background).copy(alpha = 0.72f)))
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp)) {
            Header(theme, onSettings = { showCustomise = true })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    CalcTab.CALCULATOR -> CalculatorPage(state, theme, onKey = { key -> feedback.keyPressed(sound); vm.onKey(key) })
                    CalcTab.HISTORY -> HistoryPage(history, theme, onReuse = vm::reuse, onClear = vm::clearHistory)
                    CalcTab.MEMORY -> MemoryPage(memory, theme, onAction = vm::memoryKey)
                    CalcTab.AI -> AiMathPage(theme, language)
                }
            }
            BottomNav(tab, theme, onTab = vm::setTab, onSettings = { showCustomise = true })
        }
    }

    if (showCustomise) {
        CustomiseSheet(
            theme = theme,
            onChange = vm::updateTheme,
            language = language,
            onLanguage = vm::setLanguage,
            background = background,
            onBuiltInWallpaper = vm::setBuiltInWallpaper,
            onPickBackground = { pickWallpaper.launch(arrayOf("image/*")) },
            onRemoveBackground = vm::removeBackground,
            sound = sound,
            onSound = vm::updateSound,
            onPreview = { feedback.preview(sound) },
            onDismiss = { showCustomise = false },
        )
    }
}

@Composable
private fun Header(theme: CalculatorTheme, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.app_logo),
            contentDescription = stringResource(R.string.app_logo_description),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.width(10.dp))
        Text("VOID", color = Color(theme.text), fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text("CALC", color = Color(theme.equalsKey), fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(theme.functionKey)).clickable(onClick = onSettings),
            contentAlignment = Alignment.Center,
        ) {
            Text("⚙", color = Color(theme.text), fontSize = 18.sp)
        }
    }
}

@Composable
private fun CalculatorPage(state: CalcUiState, theme: CalculatorTheme, onKey: (String) -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Display(state, theme, onKey)
        }
        Keypad(theme, onKey)
    }
}

@Composable
private fun Display(state: CalcUiState, theme: CalculatorTheme, onKey: (String) -> Unit) {
    val ink = Color(theme.text)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(theme.display))
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            UtilityChip("( )", theme) { onKey("( )") }
            UtilityChip("⌫", theme) { onKey("⌫") }
        }
        Text(
            text = spaced(state.expression).ifEmpty { " " },
            color = ink.copy(alpha = 0.55f),
            fontSize = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = state.error?.let { errorText(it) } ?: groupDigits(state.result).ifEmpty { "0" },
            color = if (state.error != null) MaterialTheme.colorScheme.error else ink,
            fontSize = if (state.error != null) 20.sp else 60.sp,
            fontWeight = FontWeight.Light,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun UtilityChip(label: String, theme: CalculatorTheme, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(theme.functionKey))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color(theme.text), fontSize = 14.sp)
    }
}

@Composable
private fun Keypad(theme: CalculatorTheme, onKey: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ROWS.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { code -> Key(code, theme, Modifier.weight(1f)) { onKey(code) } }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Key("0", theme, Modifier.weight(2f)) { onKey("0") }
            Key(".", theme, Modifier.weight(1f)) { onKey(".") }
            Key("=", theme, Modifier.weight(1f)) { onKey("=") }
        }
    }
}

@Composable
private fun Key(code: String, theme: CalculatorTheme, modifier: Modifier, onClick: () -> Unit) {
    val isOperator = code == "=" || code in OPERATOR_KEYS
    val fill = when {
        code == "=" -> Color(theme.equalsKey)
        code in OPERATOR_KEYS -> Color(theme.operatorKey)
        code in FUNCTION_KEYS -> Color(theme.functionKey)
        else -> Color(theme.key)
    }
    val brush: Brush = when {
        theme.glass -> Brush.verticalGradient(listOf(fill.copy(alpha = 0.55f), fill.copy(alpha = 0.22f)))
        isOperator -> Brush.verticalGradient(listOf(lerp(fill, Color.White, 0.18f), fill))
        else -> SolidColor(fill)
    }
    val ink = if (isOperator) onColor(fill) else Color(theme.text)
    // Decorative fonts draw ÷ and × as other shapes, so operators always use the system font.
    val family = if (isOperator) FontFamily.Default else fontFamilyFor(theme.keyFontId)
    val shape = when (theme.shape) {
        KeyShape.ROUNDED -> RoundedCornerShape(18.dp)
        KeyShape.PILL -> RoundedCornerShape(50)
        KeyShape.SQUARE -> RoundedCornerShape(4.dp)
    }
    Box(
        modifier = modifier.height(theme.keyHeightDp.dp).clip(shape).background(brush)
            .then(if (theme.glass) Modifier.border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.06f))), shape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = when (code) { "AC" -> "C"; "±" -> "+/-"; else -> code },
            color = ink,
            fontFamily = family,
            fontSize = theme.keyFontSp.sp,
        )
    }
}

@Composable
private fun HistoryPage(history: List<HistoryItem>, theme: CalculatorTheme, onReuse: (HistoryItem) -> Unit, onClear: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.tab_history),
                modifier = Modifier.weight(1f),
                color = Color(theme.text),
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (history.isNotEmpty()) {
                TextButton(onClick = onClear) { Text(stringResource(R.string.history_clear), color = Color(theme.equalsKey)) }
            }
        }
        if (history.isEmpty()) {
            Text(stringResource(R.string.history_empty), color = Color(theme.text).copy(alpha = 0.6f), modifier = Modifier.padding(top = 16.dp))
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(history) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(theme.display))
                            .clickable { onReuse(item) }
                            .padding(16.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Text(spaced(item.expression), color = Color(theme.text).copy(alpha = 0.6f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(groupDigits(item.result), color = Color(theme.text), fontSize = 26.sp, fontWeight = FontWeight.Light, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryPage(memory: BigDecimal, theme: CalculatorTheme, onAction: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(stringResource(R.string.tab_memory), color = Color(theme.text), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(theme.display)).padding(24.dp),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                CalcEngine.format(memory),
                color = Color(theme.text),
                fontSize = 52.sp,
                fontWeight = FontWeight.Light,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("MC", "MR", "M+", "M−").forEach { label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(theme.keyHeightDp.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(theme.functionKey))
                        .clickable { onAction(label) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = Color(theme.text), fontSize = 18.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun BottomNav(tab: CalcTab, theme: CalculatorTheme, onTab: (CalcTab) -> Unit, onSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(theme.display))
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        NavItem(stringResource(R.string.tab_calculator), tab == CalcTab.CALCULATOR, theme) { onTab(CalcTab.CALCULATOR) }
        NavItem(stringResource(R.string.tab_history), tab == CalcTab.HISTORY, theme) { onTab(CalcTab.HISTORY) }
        NavItem(stringResource(R.string.tab_memory), tab == CalcTab.MEMORY, theme) { onTab(CalcTab.MEMORY) }
        NavItem(stringResource(R.string.tab_ai), tab == CalcTab.AI, theme) { onTab(CalcTab.AI) }
        NavItem(stringResource(R.string.tab_settings), false, theme, onSettings)
    }
}

@Composable
private fun NavItem(label: String, selected: Boolean, theme: CalculatorTheme, onClick: () -> Unit) {
    val color = if (selected) Color(theme.equalsKey) else Color(theme.text).copy(alpha = 0.6f)
    Column(
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(width = 22.dp, height = 3.dp).clip(CircleShape).background(if (selected) color else Color.Transparent))
        Spacer(Modifier.height(6.dp))
        Text(label, color = color, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomiseSheet(
    theme: CalculatorTheme,
    onChange: (CalculatorTheme) -> Unit,
    language: AppLanguage,
    onLanguage: (AppLanguage) -> Unit,
    background: Wallpaper?,
    onBuiltInWallpaper: (Int) -> Unit,
    onPickBackground: () -> Unit,
    onRemoveBackground: () -> Unit,
    sound: SoundSettings,
    onSound: (SoundSettings) -> Unit,
    onPreview: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = Color(theme.equalsKey)
    MaterialTheme(
        colorScheme = darkColorScheme(primary = accent, onPrimary = onColor(accent), background = Color.Black, surface = SettingsCardColor),
    ) {
        ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.Black) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.customize), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                LivePreview(theme)
                SettingsCard(stringResource(R.string.section_theme)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CalculatorThemes.all.filter { availableTheme(it) }.forEach { t ->
                            ThemeTile(t, selected = t.id == theme.id) { onChange(t) }
                        }
                    }
                }
                SettingsCard(stringResource(R.string.background_title)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        wallpaperOptions().forEach { w ->
                            WallpaperThumb(w, selected = (background as? Wallpaper.BuiltIn)?.resId == w.resId, theme = theme) {
                                onBuiltInWallpaper(w.resId)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = background is Wallpaper.Picked, onClick = onPickBackground, label = { Text(stringResource(R.string.background_choose)) })
                        if (background != null) {
                            FilterChip(selected = false, onClick = onRemoveBackground, label = { Text(stringResource(R.string.background_remove)) })
                        }
                    }
                }
                SettingsCard(stringResource(R.string.section_buttons)) {
                    SettingRow(stringResource(R.string.glass_buttons), theme.glass) { onChange(theme.copy(glass = it)) }
                    Section(stringResource(R.string.section_button_shape)) {
                        KeyShape.entries.forEach { s ->
                            FilterChip(selected = theme.shape == s, onClick = { onChange(theme.copy(shape = s)) }, label = { Text(shapeLabel(s)) })
                        }
                    }
                    Section(stringResource(R.string.section_button_font)) {
                        fontOptions().forEach { f ->
                            FilterChip(selected = theme.keyFontId == f.id, onClick = { onChange(theme.copy(keyFontId = f.id)) }, label = { Text(fontLabel(f)) })
                        }
                    }
                    SwatchRow(stringResource(R.string.section_operator_color), theme.operatorKey) { onChange(theme.copy(operatorKey = it)) }
                    SwatchRow(stringResource(R.string.section_equals_color), theme.equalsKey) { onChange(theme.copy(equalsKey = it)) }
                    Text(stringResource(R.string.button_height, theme.keyHeightDp), color = Color.White)
                    Slider(value = theme.keyHeightDp.toFloat(), onValueChange = { onChange(theme.copy(keyHeightDp = it.toInt())) }, valueRange = 40f..96f)
                    Text(stringResource(R.string.button_text_size, theme.keyFontSp), color = Color.White)
                    Slider(value = theme.keyFontSp.toFloat(), onValueChange = { onChange(theme.copy(keyFontSp = it.toInt())) }, valueRange = 12f..40f)
                }
                SettingsCard(stringResource(R.string.sound_title)) {
                    SettingRow(stringResource(R.string.sound_key), sound.keySound) { onSound(sound.copy(keySound = it)) }
                    SettingRow(stringResource(R.string.sound_result), sound.resultSound) { onSound(sound.copy(resultSound = it)) }
                    SettingRow(stringResource(R.string.sound_vibration), sound.vibration) { onSound(sound.copy(vibration = it)) }
                    Section(stringResource(R.string.sound_style)) {
                        KeySound.entries.forEach { k ->
                            FilterChip(selected = sound.keyStyle == k, onClick = { onSound(sound.copy(keyStyle = k)) }, label = { Text(k.label) })
                        }
                        FilterChip(selected = false, onClick = onPreview, label = { Text(stringResource(R.string.sound_preview)) })
                    }
                    Text(stringResource(R.string.sound_volume, sound.volume), color = Color.White)
                    Slider(value = sound.volume.toFloat(), onValueChange = { onSound(sound.copy(volume = it.toInt())) }, valueRange = 0f..100f)
                }
                SettingsCard(stringResource(R.string.section_language)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppLanguage.entries.forEach { l ->
                            FilterChip(
                                selected = language == l,
                                onClick = { onLanguage(l) },
                                label = { Text(if (l.tag == null) stringResource(R.string.language_system) else l.label) },
                            )
                        }
                    }
                }
                Text(stringResource(R.string.copyright), style = MaterialTheme.typography.bodySmall, color = Color(0xFF9CA3AF))
            }
        }
    }
}

@Composable
private fun SwatchRow(title: String, selected: Long, onPick: (Long) -> Unit) {
    Section(title) {
        CalculatorThemes.accents.forEach { c ->
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(c)).clickable { onPick(c) },
                contentAlignment = Alignment.Center,
            ) {
                if (c == selected) Text("✓", color = onColor(Color(c)))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Text(title, style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
    }
}

/** Loads the chosen wallpaper off the main thread, scaled down so large photos don't run out of memory. */
@Composable
private fun rememberWallpaper(source: Wallpaper?): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(initialValue = null, source) {
        value = when (source) {
            null -> null
            is Wallpaper.Picked -> withContext(Dispatchers.IO) { decodeWallpaper(context, source.uri) }
            is Wallpaper.BuiltIn -> withContext(Dispatchers.IO) { decodeResource(context, source.resId, 1) }
        }
    }
    return image
}

/** Built-in pictures are already sized for the phone. A sample size above 1 makes smaller thumbnails. */
private fun decodeResource(context: Context, resId: Int, sample: Int): ImageBitmap? = try {
    BitmapFactory.decodeResource(context.resources, resId, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
} catch (e: Exception) {
    null
}

@Composable
private fun WallpaperThumb(option: WallpaperOption, selected: Boolean, theme: CalculatorTheme, onClick: () -> Unit) {
    val context = LocalContext.current
    val thumb by produceState<ImageBitmap?>(initialValue = null, option.resId) {
        value = withContext(Dispatchers.IO) { decodeResource(context, option.resId, 8) }
    }
    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 96.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .then(if (selected) Modifier.border(2.dp, Color(theme.equalsKey), RoundedCornerShape(12.dp)) else Modifier),
    ) {
        thumb?.let { Image(bitmap = it, contentDescription = option.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}

private fun decodeWallpaper(context: Context, uri: Uri): ImageBitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / sample > 1080 || bounds.outHeight / sample > 1920) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
} catch (e: Exception) {
    null
}

@Composable
private fun shapeLabel(shape: KeyShape): String = stringResource(
    when (shape) {
        KeyShape.ROUNDED -> R.string.shape_rounded
        KeyShape.PILL -> R.string.shape_pill
        KeyShape.SQUARE -> R.string.shape_square
    }
)

@Composable
private fun fontLabel(option: FontOption): String = when (option.id) {
    "system" -> stringResource(R.string.font_system)
    "mono" -> stringResource(R.string.font_mono)
    "serif" -> stringResource(R.string.font_serif)
    else -> option.label
}

@Composable
internal fun errorText(error: CalcError): String = stringResource(
    when (error) {
        CalcError.EMPTY -> R.string.error_empty
        CalcError.TOO_LONG -> R.string.error_too_long
        CalcError.SYNTAX -> R.string.error_syntax
        CalcError.DIVIDE_BY_ZERO -> R.string.error_divide_by_zero
        CalcError.DOMAIN -> R.string.error_domain
        CalcError.OVERFLOW -> R.string.error_overflow
    }
)

/** Display only: "(125×8)+42" becomes "(125 × 8) + 42". */
private fun spaced(expression: String): String =
    Regex("\\s*([+−×÷])\\s*").replace(expression) { " ${it.groupValues[1]} " }.trim()

/** Display only: "1042" becomes "1,042". The stored result is never changed. */
private fun groupDigits(value: String): String {
    val sign = if (value.startsWith("-")) "-" else ""
    val body = value.removePrefix("-")
    val whole = body.substringBefore('.')
    val fraction = if ('.' in body) "." + body.substringAfter('.') else ""
    return sign + whole.reversed().chunked(3).joinToString(",").reversed() + fraction
}

private fun onColor(background: Color): Color = if (background.luminance() > 0.5f) Color.Black else Color.White

private val SettingsCardColor = Color(0xFF111113)

private fun availableTheme(t: CalculatorTheme): Boolean =
    t.wallpaperId == null || wallpaperOptions().any { it.id == t.wallpaperId }

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SettingsCardColor).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title.uppercase(), color = Color(0xFF9CA3AF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun SettingRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.White, fontSize = 15.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ThemeTile(t: CalculatorTheme, selected: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val option = wallpaperOptions().firstOrNull { it.id == t.wallpaperId }
    val picture by produceState<ImageBitmap?>(initialValue = null, option) {
        value = if (option == null) null else withContext(Dispatchers.IO) { decodeResource(context, option.resId, 4) }
    }
    Box(
        modifier = Modifier
            .size(width = 104.dp, height = 68.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(t.background), Color(t.backgroundBottom))))
            .clickable(onClick = onClick)
            .then(if (selected) Modifier.border(2.dp, Color(t.equalsKey), RoundedCornerShape(14.dp)) else Modifier),
        contentAlignment = Alignment.BottomStart,
    ) {
        picture?.let { Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
        Text(t.name, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
    }
}

/** Shows the keys as they will look, so every change can be seen before leaving the sheet. */
@Composable
private fun LivePreview(theme: CalculatorTheme) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(Color(theme.background), Color(theme.backgroundBottom))))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Text(stringResource(R.string.preview_title), color = Color(theme.text).copy(alpha = 0.5f), fontSize = 12.sp)
        Text("(9×8)+5", color = Color(theme.text).copy(alpha = 0.55f), fontSize = 16.sp)
        Text("77", color = Color(theme.text), fontSize = 40.sp, fontWeight = FontWeight.Light)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Key("7", theme, Modifier.weight(1f)) {}
            Key("×", theme, Modifier.weight(1f)) {}
            Key("=", theme, Modifier.weight(1f)) {}
        }
    }
}
