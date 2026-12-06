package com.example.bookquest.ui.reading

import com.example.bookquest.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal object QuizApi {
    suspend fun generate(passage: String): GeneratedQuiz = withContext(Dispatchers.IO) {
        val connection = URL(BuildConfig.QUIZ_BASE_URL + "/generate").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 255_000
            connection.instanceFollowRedirects = false
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            val bytes = JSONObject().put("passage", passage).toString().toByteArray(Charsets.UTF_8)
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.outputStream.use { it.write(bytes) }
            check(connection.responseCode == 200) { "Quiz service returned HTTP ${connection.responseCode}" }
            decode(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    fun decode(text: String): GeneratedQuiz {
        val json = JSONObject(text)
        fun field(key: String) = (json.get(key) as String).trim().also { require(it.isNotEmpty()) }
        val choices = json.getJSONArray("options")
        require(choices.length() == 4)
        val options = (0..3).map { (choices.get(it) as String).trim() }
        require(options.all { it.isNotEmpty() } && options.distinctBy { it.lowercase().replace(Regex("\\s+"), " ") }.size == 4)
        val index = json.get("correctIndex") as Int
        require(index in options.indices)
        return GeneratedQuiz(field("questionId"), ReadingQuestion(field("question"), options, index, field("explanation")))
    }
}
