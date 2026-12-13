package com.example.customcalculator.feature.calculator

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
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
import com.example.customcalculator.core.math.CalcError

private val ROWS = listOf(
    listOf("AC", "±", "%", "÷"),
    listOf("7", "8", "9", "×"),
    listOf("4", "5", "6", "−"),
    listOf("1", "2", "3", "+"),
)
private val OPERATOR_KEYS = setOf("÷", "×", "−", "+")

@Composable
fun CalculatorScreen(vm: CalculatorViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val theme by vm.theme.collectAsState()
    val language by vm.language.collectAsState()
    var showCustomise by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(theme.background), Color(theme.backgroundBottom))))
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Header(theme, onCustomise = { showCustomise = true })
        Display(state, theme, onUtility = vm::onKey)
        Keypad(theme, onKey = vm::onKey)
    }

    if (showCustomise) {
        CustomiseSheet(theme, onChange = vm::updateTheme, language = language, onLanguage = vm::setLanguage, onDismiss = { showCustomise = false })
    }
}

@Composable
private fun Header(theme: CalculatorTheme, onCustomise: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
            modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(theme.functionKey)).clickable(onClick = onCustomise),
            contentAlignment = Alignment.Center,
        ) {
            Text("⚙", color = Color(theme.text), fontSize = 18.sp)
        }
    }
}

@Composable
private fun Display(state: CalcUiState, theme: CalculatorTheme, onUtility: (String) -> Unit) {
    val ink = Color(theme.text)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(theme.display))
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UtilityChip("( )", theme) { onUtility("( )") }
            UtilityChip("⌫", theme) { onUtility("⌫") }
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { code -> Key(code, theme, Modifier.weight(1f)) { onKey(code) } }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Key("0", theme, Modifier.weight(2f)) { onKey("0") }
            Key(".", theme, Modifier.weight(1f)) { onKey(".") }
            Key("=", theme, Modifier.weight(1f)) { onKey("=") }
        }
    }
}

@Composable
private fun Key(code: String, theme: CalculatorTheme, modifier: Modifier, onClick: () -> Unit) {
    val fill: Color = when (code) {
        "=" -> Color(theme.equalsKey)
        in OPERATOR_KEYS -> Color(theme.operatorKey)
        "AC", "±", "%" -> Color(theme.functionKey)
        else -> Color(theme.key)
    }
    val ink = if (code == "=" || code in OPERATOR_KEYS) onColor(fill) else Color(theme.text)
    val shape = when (theme.shape) {
        KeyShape.ROUNDED -> RoundedCornerShape(18.dp)
        KeyShape.PILL -> RoundedCornerShape(50)
        KeyShape.SQUARE -> RoundedCornerShape(4.dp)
    }
    Box(
        modifier = modifier.height(theme.keyHeightDp.dp).clip(shape).background(fill).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = when (code) { "AC" -> "C"; "±" -> "+/-"; else -> code },
            color = ink,
            fontFamily = fontFamilyFor(theme.keyFontId),
            fontSize = theme.keyFontSp.sp,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomiseSheet(
    theme: CalculatorTheme,
    onChange: (CalculatorTheme) -> Unit,
    language: AppLanguage,
    onLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.customize), style = MaterialTheme.typography.titleLarge)
            Section(stringResource(R.string.section_theme)) {
                CalculatorThemes.all.forEach { t ->
                    FilterChip(selected = t.id == theme.id, onClick = { onChange(t) }, label = { Text(t.name) })
                }
            }
            SwatchRow(stringResource(R.string.section_operator_color), theme.operatorKey) { onChange(theme.copy(operatorKey = it)) }
            SwatchRow(stringResource(R.string.section_equals_color), theme.equalsKey) { onChange(theme.copy(equalsKey = it)) }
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
            Section(stringResource(R.string.section_language)) {
                AppLanguage.entries.forEach { l ->
                    FilterChip(
                        selected = language == l,
                        onClick = { onLanguage(l) },
                        label = { Text(if (l.tag == null) stringResource(R.string.language_system) else l.label) },
                    )
                }
            }
            Text(stringResource(R.string.button_height, theme.keyHeightDp))
            Slider(
                value = theme.keyHeightDp.toFloat(),
                onValueChange = { onChange(theme.copy(keyHeightDp = it.toInt())) },
                valueRange = 40f..96f,
            )
            Text(stringResource(R.string.button_text_size, theme.keyFontSp))
            Slider(
                value = theme.keyFontSp.toFloat(),
                onValueChange = { onChange(theme.copy(keyFontSp = it.toInt())) },
                valueRange = 12f..40f,
            )
            Text(
                stringResource(R.string.copyright),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
private fun errorText(error: CalcError): String = stringResource(
    when (error) {
        CalcError.EMPTY -> R.string.error_empty
        CalcError.TOO_LONG -> R.string.error_too_long
        CalcError.SYNTAX -> R.string.error_syntax
        CalcError.DIVIDE_BY_ZERO -> R.string.error_divide_by_zero
        CalcError.DOMAIN -> R.string.error_domain
        CalcError.OVERFLOW -> R.string.error_overflow
    }
)
