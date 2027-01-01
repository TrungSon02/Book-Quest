package com.example.bookquest.ui.reading

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// A made-up server reply stands in for the live quiz service
class QuizReplyTest {
    private fun reply(vararg options: String, correct: Int = 1) = JSONObject()
        .put("questionId", "q1").put("question", "Why?")
        .put("options", JSONArray(options.toList()))
        .put("correctIndex", correct).put("explanation", "Because.").toString()

    // AC: UC-007/AC-5
    @Test fun aReplyBecomesAQuestionWithFourOptionsAndOneAnswer() {
        val question = QuizApi.decode(reply("a", "b", "c", "d")).question
        assertEquals("Why?", question.question)
        assertEquals(4, question.options.size)
        assertEquals(1, question.correctIndex)
        assertTrue(runCatching { QuizApi.decode(reply("a", "b", "c")) }.isFailure)
        assertTrue(runCatching { QuizApi.decode(reply("a", "b", "c", "d", correct = 4)) }.isFailure)
    }
}
