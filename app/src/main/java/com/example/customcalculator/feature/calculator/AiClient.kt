package com.example.customcalculator.feature.calculator

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** What the app sends along with a question: tone, language, topics the student finds hard, and whether to check online. */
data class SolveOptions(
    val personality: String,
    val lang: String,
    val weak: List<String>,
    val factCheck: Boolean,
)

data class FactCheck(val verdict: String, val note: String, val sources: List<Pair<String, String>>)

data class DailyQuestion(
    val question: String,
    val choices: List<String>,
    val answerIndex: Int,
    val explanation: String,
    val topic: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("question", question)
        .put("choices", JSONArray(choices))
        .put("answerIndex", answerIndex)
        .put("explanation", explanation)
        .put("topic", topic)

    companion object {
        fun fromJson(o: JSONObject): DailyQuestion? {
            val arr = o.optJSONArray("choices") ?: return null
            val choices = (0 until arr.length()).map { arr.optString(it) }
            val index = o.optInt("answerIndex", -1)
            val question = o.optString("question", "")
            if (question.isBlank() || choices.size != 4 || index !in 0..3) return null
            return DailyQuestion(question, choices, index, o.optString("explanation", ""), o.optString("topic", ""))
        }
    }
}

sealed interface ServerResult {
    data class Ok(val answer: String, val steps: List<String>, val topic: String, val check: FactCheck?) : ServerResult
    data class Error(val code: String) : ServerResult
}

sealed interface DailyResult {
    data class Ok(val question: DailyQuestion) : DailyResult
    data class Error(val code: String) : DailyResult
}

/** Calls the VOIDCALC Cloudflare Worker over HTTPS. The token goes in a header and is never logged. */
object AiClient {
    private const val BASE_URL = "https://voidcalc-api.void95h.workers.dev"

    fun solve(appToken: String, question: String, options: SolveOptions, imageBase64: String? = null): ServerResult = try {
        val body = JSONObject()
            .put("question", question)
            .put("personality", options.personality)
            .put("lang", options.lang)
            .put("weak", JSONArray(options.weak))
            .put("factcheck", options.factCheck)
        if (imageBase64 != null) body.put("image", imageBase64)
        val (code, json) = call("POST", "/v1/solve", appToken, body)
        if (code !in 200..299 || json.has("error")) {
            ServerResult.Error(json.optString("error", "http_$code"))
        } else {
            ServerResult.Ok(
                answer = json.optString("answer", ""),
                steps = stepsOf(json.optJSONArray("steps")),
                topic = json.optString("topic", ""),
                check = checkOf(json.optJSONObject("check")),
            )
        }
    } catch (e: IOException) {
        ServerResult.Error("network")
    } catch (e: JSONException) {
        ServerResult.Error("bad_response")
    }

    fun daily(appToken: String, lang: String, personality: String): DailyResult = try {
        val (code, json) = call("GET", "/v1/daily?lang=" + lang + "&personality=" + personality, appToken, null)
        val q = if (code in 200..299 && !json.has("error")) DailyQuestion.fromJson(json) else null
        if (q != null) DailyResult.Ok(q) else DailyResult.Error(json.optString("error", "http_$code"))
    } catch (e: IOException) {
        DailyResult.Error("network")
    } catch (e: JSONException) {
        DailyResult.Error("bad_response")
    }

    private fun call(method: String, path: String, token: String, body: JSONObject?): Pair<Int, JSONObject> {
        val conn = URL(BASE_URL + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 10_000
            conn.readTimeout = 60_000
            conn.setRequestProperty("X-App-Token", token)
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return code to JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun stepsOf(a: JSONArray?): List<String> =
        if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }

    private fun checkOf(o: JSONObject?): FactCheck? {
        if (o == null) return null
        val arr = o.optJSONArray("sources")
        val sources = if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { s -> s.optString("title", "") to s.optString("url", "") }
        }.filter { it.first.isNotBlank() && it.second.startsWith("https://") }
        return FactCheck(o.optString("verdict", "unclear"), o.optString("note", ""), sources)
    }
}
