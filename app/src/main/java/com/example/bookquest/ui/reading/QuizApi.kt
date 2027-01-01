package com.example.bookquest.ui.reading

import com.example.bookquest.BuildConfig
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject

internal object QuizApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS) // a question takes about 2 minutes
        .followRedirects(false)
        .retryOnConnectionFailure(false)
        .build()

    // Set by tests only, so they do not depend on the live quiz server
    @Volatile
    var fake: (suspend (String) -> GeneratedQuiz)? = null

    suspend fun generate(passage: String): GeneratedQuiz = fake?.invoke(passage) ?: request(passage)

    private suspend fun request(passage: String): GeneratedQuiz = suspendCancellableCoroutine { continuation ->
        val body = JSONObject().put("passage", passage).toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(BuildConfig.QUIZ_BASE_URL + "/generate").post(body).build()
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    try {
                        check(it.code == 200) { "Quiz service returned HTTP ${it.code}" }
                        continuation.resume(decode(checkNotNull(it.body).string()))
                    } catch (error: Exception) {
                        continuation.resumeWithException(error)
                    }
                }
            }
        })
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
