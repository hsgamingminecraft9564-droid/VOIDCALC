package com.example.customcalculator.feature.calculator

import android.content.Context
import android.net.Uri
import com.example.customcalculator.core.design.CalculatorTheme
import com.example.customcalculator.core.design.CalculatorThemes
import com.example.customcalculator.core.design.KeyShape
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

/** Everything the user chooses, kept on the device so it survives leaving or restarting the app. */
data class SavedState(
    val theme: CalculatorTheme,
    val language: AppLanguage,
    val sound: SoundSettings,
    val background: Wallpaper?,
    val history: List<HistoryItem>,
    val memory: BigDecimal,
    val expression: String,
    val result: String = "",
    val justEvaluated: Boolean = false,
    val tab: String = "CALCULATOR",
)

/** Saves one JSON document in private SharedPreferences. Works on API 21. */
class AppStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("voidcalc", Context.MODE_PRIVATE)

    fun save(state: SavedState) {
        prefs.edit().putString(KEY, toJson(state).toString()).apply()
    }

    /** A damaged or missing part falls back to its default, so one bad value never resets everything. */
    fun load(): SavedState {
        val root = try {
            JSONObject(prefs.getString(KEY, "{}") ?: "{}")
        } catch (e: Exception) {
            JSONObject()
        }
        return SavedState(
            theme = runCatching { themeFromJson(root.getJSONObject("theme")) }.getOrDefault(CalculatorThemes.all.first()),
            language = runCatching { AppLanguage.valueOf(root.getString("language")) }.getOrDefault(AppLanguage.SYSTEM),
            sound = runCatching { soundFromJson(root.getJSONObject("sound")) }.getOrDefault(SoundSettings()),
            background = runCatching { backgroundFromJson(root.optJSONObject("background")) }.getOrNull(),
            history = runCatching { historyFromJson(root.getJSONArray("history")) }.getOrDefault(emptyList()),
            memory = runCatching { BigDecimal(root.getString("memory")) }.getOrDefault(BigDecimal.ZERO),
            expression = root.optString("expression", ""),
            result = root.optString("result", ""),
            justEvaluated = root.optBoolean("justEvaluated", false),
            tab = root.optString("tab", "CALCULATOR"),
        )
    }

    private fun toJson(s: SavedState): JSONObject {
        val history = JSONArray()
        s.history.forEach { history.put(JSONObject().put("expression", it.expression).put("result", it.result)) }
        return JSONObject()
            .put("theme", themeToJson(s.theme))
            .put("language", s.language.name)
            .put(
                "sound", JSONObject()
                    .put("keySound", s.sound.keySound)
                    .put("keyStyle", s.sound.keyStyle.name)
                    .put("resultSound", s.sound.resultSound)
                    .put("vibration", s.sound.vibration)
                    .put("volume", s.sound.volume)
            )
            .put("background", backgroundToJson(s.background))
            .put("history", history)
            .put("memory", s.memory.toPlainString())
            .put("expression", s.expression)
            .put("result", s.result)
            .put("justEvaluated", s.justEvaluated)
            .put("tab", s.tab)
    }

    private fun themeToJson(t: CalculatorTheme): JSONObject = JSONObject()
        .put("id", t.id).put("name", t.name)
        .put("background", t.background).put("backgroundBottom", t.backgroundBottom)
        .put("display", t.display).put("key", t.key).put("functionKey", t.functionKey)
        .put("operatorKey", t.operatorKey).put("equalsKey", t.equalsKey).put("text", t.text)
        .put("shape", t.shape.name).put("keyFontId", t.keyFontId)
        .put("keyFontSp", t.keyFontSp).put("keyHeightDp", t.keyHeightDp)
        .put("glass", t.glass).put("wallpaperId", t.wallpaperId ?: JSONObject.NULL)

    private fun themeFromJson(o: JSONObject): CalculatorTheme {
        val t = CalculatorTheme(
            id = o.getString("id"),
            name = o.getString("name"),
            background = o.getLong("background"),
            backgroundBottom = o.getLong("backgroundBottom"),
            display = o.getLong("display"),
            key = o.getLong("key"),
            functionKey = o.getLong("functionKey"),
            operatorKey = o.getLong("operatorKey"),
            equalsKey = o.getLong("equalsKey"),
            text = o.getLong("text"),
            shape = KeyShape.valueOf(o.getString("shape")),
            keyFontId = o.getString("keyFontId"),
            keyFontSp = o.getInt("keyFontSp"),
            keyHeightDp = o.getInt("keyHeightDp"),
            glass = o.getBoolean("glass"),
            wallpaperId = if (o.isNull("wallpaperId")) null else o.getString("wallpaperId"),
        )
        require(t.validationErrors().isEmpty()) { "invalid saved theme" }
        return t
    }

    private fun soundFromJson(o: JSONObject) = SoundSettings(
        keySound = o.getBoolean("keySound"),
        keyStyle = KeySound.valueOf(o.getString("keyStyle")),
        resultSound = o.getBoolean("resultSound"),
        vibration = o.getBoolean("vibration"),
        volume = o.getInt("volume").coerceIn(0, 100),
    )

    private fun backgroundToJson(w: Wallpaper?): JSONObject? = when (w) {
        null -> null
        is Wallpaper.Picked -> JSONObject().put("type", "picked").put("uri", w.uri.toString())
        is Wallpaper.BuiltIn -> JSONObject().put("type", "builtin")
            .put("id", wallpaperOptions().firstOrNull { it.resId == w.resId }?.id ?: "")
    }

    private fun backgroundFromJson(o: JSONObject?): Wallpaper? {
        if (o == null) return null
        return when (o.getString("type")) {
            "picked" -> Wallpaper.Picked(Uri.parse(o.getString("uri")))
            "builtin" -> wallpaperOptions().firstOrNull { it.id == o.getString("id") }?.let { Wallpaper.BuiltIn(it.resId) }
            else -> null
        }
    }

    private fun historyFromJson(a: JSONArray): List<HistoryItem> =
        (0 until a.length())
            .map { i -> a.getJSONObject(i).let { HistoryItem(it.getString("expression"), it.getString("result")) } }
            .take(50)

    /** The server token the user pastes in the AI tab. Stored in private app storage on this phone only. */
    fun serverToken(): String = prefs.getString("server_token", "") ?: ""

    fun saveServerToken(token: String) {
        prefs.edit().putString("server_token", token).apply()
    }

    /** The AI tab's last question and answer, so leaving the app does not wipe them. */
    fun aiQuestion(): String = prefs.getString("ai_question", "") ?: ""

    fun aiAnswer(): JSONObject? = runCatching { JSONObject(prefs.getString("ai_answer", "") ?: "") }.getOrNull()

    fun saveAiQuestion(question: String) {
        prefs.edit().putString("ai_question", question).apply()
    }

    fun saveAi(question: String, answer: JSONObject?) {
        prefs.edit().putString("ai_question", question).putString("ai_answer", answer?.toString() ?: "").apply()
    }

    fun personality(): String = prefs.getString("personality", "casual") ?: "casual"

    fun savePersonality(value: String) {
        prefs.edit().putString("personality", value).apply()
    }

    fun factCheck(): Boolean = prefs.getBoolean("factcheck", true)

    fun saveFactCheck(value: Boolean) {
        prefs.edit().putBoolean("factcheck", value).apply()
    }

    /** Topics the student got wrong, newest first. Stays on this phone and is sent with questions so explanations adapt. */
    fun weakTopics(): List<String> =
        (prefs.getString("weak_topics", "") ?: "").split("\n").filter { it.isNotBlank() }

    fun saveWeakTopics(topics: List<String>) {
        prefs.edit().putString("weak_topics", topics.joinToString("\n")).apply()
    }

    /** Today's question, with the student's pick, kept until the date or language changes. */
    fun dailyCache(): JSONObject? = runCatching { JSONObject(prefs.getString("daily", "") ?: "") }.getOrNull()

    fun saveDailyCache(value: JSONObject) {
        prefs.edit().putString("daily", value.toString()).apply()
    }

    private companion object {
        const val KEY = "state"
    }
}
