package com.example.customcalculator.feature.calculator

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.customcalculator.R
import com.example.customcalculator.core.design.CalculatorTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface AiOutcome {
    data object Idle : AiOutcome
    data object Busy : AiOutcome
    data class Local(val result: AiResult) : AiOutcome
    data class Remote(val answer: String, val steps: List<String>, val topic: String, val check: FactCheck?) : AiOutcome
    data class RemoteError(val code: String) : AiOutcome
}

sealed interface DailyState {
    data object NeedToken : DailyState
    data object Loading : DailyState
    data object Failed : DailyState
    data class Ready(val question: DailyQuestion, val picked: Int?) : DailyState
}

/** The AI reply language follows the app language. English and the device default let the AI answer in the language the student writes. */
fun aiLang(language: AppLanguage): String =
    if (language == AppLanguage.SYSTEM || language == AppLanguage.ENGLISH_US) "auto" else (language.tag ?: "auto").substringBefore('-')

private val PERSONALITY_IDS = listOf("friendly", "professional", "casual")
private const val MAX_IMAGE_SIDE = 1280
private const val MAX_IMAGE_CHARS = 1_400_000

class AiMathViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AppStore(application)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _question = MutableStateFlow(store.aiQuestion())
    val question: StateFlow<String> = _question.asStateFlow()

    private val _outcome = MutableStateFlow(restoreOutcome())
    val outcome: StateFlow<AiOutcome> = _outcome.asStateFlow()

    private val _hasToken = MutableStateFlow(store.serverToken().isNotBlank())
    val hasToken: StateFlow<Boolean> = _hasToken.asStateFlow()

    private val _personality = MutableStateFlow(store.personality().takeIf { it in PERSONALITY_IDS } ?: "casual")
    val personality: StateFlow<String> = _personality.asStateFlow()

    private val _factCheck = MutableStateFlow(store.factCheck())
    val factCheck: StateFlow<Boolean> = _factCheck.asStateFlow()

    private val _weak = MutableStateFlow(store.weakTopics())
    val weak: StateFlow<List<String>> = _weak.asStateFlow()

    private val _wrongSaved = MutableStateFlow(false)
    val wrongSaved: StateFlow<Boolean> = _wrongSaved.asStateFlow()

    private val _daily = MutableStateFlow<DailyState>(DailyState.NeedToken)
    val daily: StateFlow<DailyState> = _daily.asStateFlow()

    private fun restoreOutcome(): AiOutcome {
        val o = store.aiAnswer() ?: return AiOutcome.Idle
        val answer = o.optString("answer", "")
        if (answer.isEmpty()) return AiOutcome.Idle
        val arr = o.optJSONArray("steps")
        val steps = if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it) }
        return if (o.optBoolean("remote")) {
            AiOutcome.Remote(answer, steps, o.optString("topic", ""), null)
        } else {
            AiOutcome.Local(AiResult.Solved(steps, answer))
        }
    }

    private fun show(outcome: AiOutcome) {
        _outcome.value = outcome
        _wrongSaved.value = false
        val json = when (outcome) {
            is AiOutcome.Local -> (outcome.result as? AiResult.Solved)?.let {
                JSONObject().put("answer", it.answer).put("steps", JSONArray(it.steps)).put("remote", false)
            }
            is AiOutcome.Remote ->
                JSONObject().put("answer", outcome.answer).put("steps", JSONArray(outcome.steps))
                    .put("topic", outcome.topic).put("remote", true)
            else -> null
        }
        if (outcome !is AiOutcome.Busy) store.saveAi(_question.value, json)
    }

    private fun options(lang: String) = SolveOptions(_personality.value, lang, _weak.value, _factCheck.value)

    fun onQuestion(text: String) {
        _question.value = text
        store.saveAiQuestion(text)
    }

    fun solve(lang: String) {
        val q = _question.value
        val local = MathAssistant.solve(q)
        // Exact on-device answers come first, so the server is only used when the phone can't solve it.
        if (local is AiResult.Solved || q.isBlank()) {
            show(AiOutcome.Local(local))
            return
        }
        val token = store.serverToken()
        if (token.isBlank()) {
            show(AiOutcome.Local(local))
            return
        }
        _outcome.value = AiOutcome.Busy
        scope.launch { show(fromServer(AiClient.solve(token, q, options(lang)))) }
    }

    /** Reads a photo of a question: shrinks it, then lets the server read and solve it. */
    fun solvePhoto(uri: Uri, lang: String) {
        val token = store.serverToken()
        if (token.isBlank()) {
            show(AiOutcome.RemoteError("no_token"))
            return
        }
        _outcome.value = AiOutcome.Busy
        scope.launch {
            val image = encodePhoto(uri)
            if (image == null) {
                show(AiOutcome.RemoteError("bad_image"))
                return@launch
            }
            show(fromServer(AiClient.solve(token, _question.value, options(lang), image)))
        }
    }

    private fun fromServer(r: ServerResult): AiOutcome = when (r) {
        is ServerResult.Ok -> AiOutcome.Remote(r.answer, r.steps, r.topic, r.check)
        is ServerResult.Error -> AiOutcome.RemoteError(r.code)
    }

    private fun encodePhoto(uri: Uri): String? = try {
        val resolver = getApplication<Application>().contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_IMAGE_SIDE * 2) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        if (bitmap == null) {
            null
        } else {
            val scale = MAX_IMAGE_SIDE.toFloat() / maxOf(bitmap.width, bitmap.height)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true)
            } else {
                bitmap
            }
            var result: String? = null
            for (quality in intArrayOf(80, 60, 40)) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val text = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (text.length <= MAX_IMAGE_CHARS) {
                    result = text
                    break
                }
            }
            result
        }
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }

    fun useExample(example: String, lang: String) {
        onQuestion(example)
        solve(lang)
    }

    /** Asks for a short lesson on a topic the student got wrong before. */
    fun practice(topic: String, lang: String) {
        onQuestion("Explain $topic simply and give me two practice questions.")
        solve(lang)
    }

    fun setPersonality(id: String) {
        if (id !in PERSONALITY_IDS) return
        _personality.value = id
        store.savePersonality(id)
    }

    fun setFactCheck(on: Boolean) {
        _factCheck.value = on
        store.saveFactCheck(on)
    }

    /** The student says the last answer was wrong, so its topic is explained more carefully from now on. */
    fun markWrong() {
        val o = _outcome.value
        val topic = (o as? AiOutcome.Remote)?.topic?.takeIf { it.isNotBlank() } ?: _question.value.take(40)
        addWeak(topic)
        _wrongSaved.value = true
    }

    fun forget(topic: String) {
        _weak.value = _weak.value.filterNot { it == topic }
        store.saveWeakTopics(_weak.value)
    }

    private fun addWeak(topic: String) {
        val clean = topic.replace('\n', ' ').trim().take(40)
        if (clean.isEmpty()) return
        _weak.value = (listOf(clean) + _weak.value.filterNot { it.equals(clean, ignoreCase = true) }).take(8)
        store.saveWeakTopics(_weak.value)
    }

    fun loadDaily(lang: String) {
        val token = store.serverToken()
        if (token.isBlank()) {
            _daily.value = DailyState.NeedToken
            return
        }
        val key = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + "|" + lang
        val cached = store.dailyCache()
        if (cached != null && cached.optString("key") == key) {
            val q = cached.optJSONObject("q")?.let { DailyQuestion.fromJson(it) }
            if (q != null) {
                _daily.value = DailyState.Ready(q, cached.optInt("picked", -1).takeIf { it in 0..3 })
                return
            }
        }
        if (_daily.value is DailyState.Loading) return
        _daily.value = DailyState.Loading
        scope.launch {
            when (val r = AiClient.daily(token, lang, _personality.value)) {
                is DailyResult.Ok -> {
                    store.saveDailyCache(JSONObject().put("key", key).put("q", r.question.toJson()).put("picked", -1))
                    _daily.value = DailyState.Ready(r.question, null)
                }
                is DailyResult.Error -> _daily.value = DailyState.Failed
            }
        }
    }

    fun pickDaily(index: Int) {
        val state = _daily.value as? DailyState.Ready ?: return
        if (state.picked != null) return
        _daily.value = state.copy(picked = index)
        store.dailyCache()?.let { store.saveDailyCache(it.put("picked", index)) }
        if (index != state.question.answerIndex) addWeak(state.question.topic)
    }

    fun saveToken(token: String) {
        val clean = token.trim()
        store.saveServerToken(clean)
        _hasToken.value = clean.isNotBlank()
    }

    override fun onCleared() {
        scope.cancel()
        super.onCleared()
    }
}

@Composable
fun AiMathPage(theme: CalculatorTheme, language: AppLanguage, vm: AiMathViewModel = viewModel()) {
    val lang = aiLang(language)
    val question by vm.question.collectAsState()
    val outcome by vm.outcome.collectAsState()
    val hasToken by vm.hasToken.collectAsState()
    val personality by vm.personality.collectAsState()
    val factCheck by vm.factCheck.collectAsState()
    val weak by vm.weak.collectAsState()
    val wrongSaved by vm.wrongSaved.collectAsState()
    val daily by vm.daily.collectAsState()
    var tokenText by remember { mutableStateOf("") }
    val accent = Color(theme.equalsKey)
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) vm.solvePhoto(uri, lang)
    }
    LaunchedEffect(hasToken, lang) { vm.loadDaily(lang) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(R.string.tab_ai), color = Color(theme.text), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        DailyCard(daily, theme, onPick = vm::pickDaily)
        SectionLabel(stringResource(R.string.ai_personality), theme)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PERSONALITY_IDS.forEach { id ->
                Pill(personalityLabel(id), selected = personality == id, theme = theme, onClick = { vm.setPersonality(id) })
            }
        }
        OutlinedTextField(
            value = question,
            onValueChange = vm::onQuestion,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.ai_hint), color = Color(theme.text).copy(alpha = 0.4f)) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            textStyle = TextStyle(color = Color(theme.text), fontSize = 17.sp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                unfocusedBorderColor = Color(theme.text).copy(alpha = 0.25f),
                cursorColor = accent,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { vm.solve(lang) }),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MathAssistant.examples.forEach { example ->
                Pill(example, selected = false, theme = theme, onClick = { vm.useExample(example, lang) })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { vm.solve(lang) },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = contrastOn(accent)),
            ) { Text(stringResource(R.string.ai_solve), fontSize = 16.sp) }
            Button(
                onClick = { pickPhoto.launch("image/*") },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(theme.functionKey), contentColor = Color(theme.text)),
            ) { Text(stringResource(R.string.ai_photo), fontSize = 16.sp) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ai_factcheck), color = Color(theme.text), fontSize = 15.sp, modifier = Modifier.weight(1f))
            Switch(checked = factCheck, onCheckedChange = vm::setFactCheck)
        }
        when (val o = outcome) {
            AiOutcome.Idle -> Unit
            AiOutcome.Busy -> MessageCard(stringResource(R.string.ai_busy), theme)
            is AiOutcome.Local -> when (val r = o.result) {
                is AiResult.Solved -> SolvedCard(stringResource(R.string.ai_source_local), r.answer, r.steps, theme)
                is AiResult.Failed -> {
                    MessageCard(failureText(r), theme)
                    if (!hasToken && r.problem == AiProblem.UNKNOWN) {
                        MessageCard(stringResource(R.string.ai_token_hint), theme)
                    }
                }
            }
            is AiOutcome.Remote -> {
                SolvedCard(stringResource(R.string.ai_source_remote), o.answer, o.steps, theme)
                o.check?.let { CheckCard(it, theme) }
                MessageCard(stringResource(R.string.ai_warning_remote), theme)
                if (wrongSaved) {
                    MessageCard(stringResource(R.string.ai_wrong_saved), theme)
                } else {
                    TextButton(onClick = vm::markWrong) { Text(stringResource(R.string.ai_wrong), color = accent) }
                }
            }
            is AiOutcome.RemoteError -> MessageCard(serverErrorText(o.code), theme)
        }
        if (weak.isNotEmpty()) {
            SectionLabel(stringResource(R.string.weak_title), theme)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                weak.forEach { topic ->
                    Pill(topic, selected = false, theme = theme, onClick = { vm.practice(topic, lang) })
                }
            }
        }
        TokenSection(
            theme = theme,
            hasToken = hasToken,
            value = tokenText,
            onValue = { tokenText = it },
            onSave = {
                vm.saveToken(tokenText)
                tokenText = ""
            },
        )
        Text(
            stringResource(R.string.ai_note),
            color = Color(theme.text).copy(alpha = 0.5f),
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun SectionLabel(text: String, theme: CalculatorTheme) {
    Text(text, color = Color(theme.text).copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
}

@Composable
private fun Pill(label: String, selected: Boolean, theme: CalculatorTheme, onClick: () -> Unit) {
    val accent = Color(theme.equalsKey)
    Text(
        label,
        color = if (selected) contrastOn(accent) else Color(theme.text),
        fontSize = 14.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) accent else Color(theme.functionKey))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

@Composable
private fun personalityLabel(id: String): String = stringResource(
    when (id) {
        "friendly" -> R.string.personality_friendly
        "professional" -> R.string.personality_professional
        else -> R.string.personality_casual
    }
)

@Composable
private fun DailyCard(state: DailyState, theme: CalculatorTheme, onPick: (Int) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(theme.display)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.daily_title), color = Color(theme.text).copy(alpha = 0.6f), fontSize = 13.sp)
        when (state) {
            DailyState.NeedToken -> Text(stringResource(R.string.daily_need_token), color = Color(theme.text), fontSize = 15.sp)
            DailyState.Loading -> Text(stringResource(R.string.daily_loading), color = Color(theme.text), fontSize = 15.sp)
            DailyState.Failed -> Text(stringResource(R.string.daily_failed), color = Color(theme.text), fontSize = 15.sp)
            is DailyState.Ready -> {
                val q = state.question
                Text(q.question, color = Color(theme.text), fontSize = 18.sp, fontWeight = FontWeight.Medium)
                q.choices.forEachIndexed { i, choice ->
                    val picked = state.picked
                    val bg = when {
                        picked == null -> Color(theme.functionKey)
                        i == q.answerIndex -> Color(0xFF22C55E).copy(alpha = 0.35f)
                        i == picked -> Color(0xFFEF4444).copy(alpha = 0.35f)
                        else -> Color(theme.functionKey)
                    }
                    Text(
                        choice,
                        color = Color(theme.text),
                        fontSize = 16.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .clickable(enabled = picked == null) { onPick(i) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
                state.picked?.let { picked ->
                    val right = picked == q.answerIndex
                    Text(
                        if (right) stringResource(R.string.daily_correct) else stringResource(R.string.daily_wrong, q.choices[q.answerIndex]),
                        color = Color(theme.text),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (q.explanation.isNotBlank()) Text(q.explanation, color = Color(theme.text).copy(alpha = 0.8f), fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun CheckCard(check: FactCheck, theme: CalculatorTheme) {
    val uriHandler = LocalUriHandler.current
    val headline = stringResource(
        when (check.verdict) {
            "supported" -> R.string.check_supported
            "contradicted" -> R.string.check_contradicted
            "not_found" -> R.string.check_not_found
            else -> R.string.check_unclear
        }
    )
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(theme.display)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(headline, color = Color(theme.text), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        if (check.note.isNotBlank()) Text(check.note, color = Color(theme.text).copy(alpha = 0.8f), fontSize = 14.sp)
        check.sources.forEach { (title, url) ->
            Text(
                title,
                color = Color(theme.equalsKey),
                fontSize = 14.sp,
                modifier = Modifier.clickable { runCatching { uriHandler.openUri(url) } },
            )
        }
    }
}

@Composable
private fun TokenSection(
    theme: CalculatorTheme,
    hasToken: Boolean,
    value: String,
    onValue: (String) -> Unit,
    onSave: () -> Unit,
) {
    val accent = Color(theme.equalsKey)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(theme.display)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.ai_token_title), color = Color(theme.text).copy(alpha = 0.7f), fontSize = 13.sp)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValue,
                modifier = Modifier.weight(1f),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                placeholder = { Text(stringResource(R.string.ai_token_field)) },
                textStyle = TextStyle(color = Color(theme.text), fontSize = 15.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Color(theme.text).copy(alpha = 0.25f),
                    cursorColor = accent,
                ),
            )
            Button(
                onClick = onSave,
                enabled = value.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = contrastOn(accent)),
            ) {
                Text(stringResource(R.string.ai_token_save))
            }
        }
        if (hasToken) {
            Text(stringResource(R.string.ai_token_saved), color = Color(theme.text).copy(alpha = 0.6f), fontSize = 12.sp)
        }
    }
}

@Composable
private fun SolvedCard(source: String, answer: String, steps: List<String>, theme: CalculatorTheme) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(theme.display)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(source, color = Color(theme.text).copy(alpha = 0.6f), fontSize = 13.sp)
        Text(stringResource(R.string.ai_result), color = Color(theme.text).copy(alpha = 0.6f), fontSize = 13.sp)
        Text(answer, color = Color(theme.text), fontSize = 26.sp, fontWeight = FontWeight.Light)
        if (steps.isNotEmpty()) {
            Text(stringResource(R.string.ai_steps), color = Color(theme.text).copy(alpha = 0.6f), fontSize = 13.sp)
            steps.forEachIndexed { i, step ->
                Text("${i + 1}. $step", color = Color(theme.text), fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun MessageCard(message: String, theme: CalculatorTheme) {
    Text(
        message,
        color = Color(theme.operatorKey),
        fontSize = 15.sp,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(theme.display)).padding(16.dp),
    )
}

@Composable
private fun serverErrorText(code: String): String = when (code) {
    "no_token" -> stringResource(R.string.ai_token_hint)
    "bad_image" -> stringResource(R.string.ai_photo_failed)
    else -> stringResource(R.string.ai_server_failed, code)
}

@Composable
private fun failureText(r: AiResult.Failed): String = r.engineError?.let { errorText(it) } ?: when (r.problem) {
    AiProblem.EMPTY -> stringResource(R.string.ai_empty)
    AiProblem.UNKNOWN -> stringResource(R.string.ai_unknown)
    AiProblem.NO_SOLUTION -> stringResource(R.string.ai_no_solution)
}

private fun contrastOn(c: Color): Color = if (c.luminance() > 0.5f) Color.Black else Color.White
