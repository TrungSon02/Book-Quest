package data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate

class HabitDayStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences("habit_mode", Context.MODE_PRIVATE)
    private val version = MutableStateFlow(0)

    val changes: StateFlow<Int> = version.asStateFlow()

    fun anchor(userId: Long): LocalDate? =
        preferences.getString(anchorKey(userId), null)?.let { text ->
            try {
                LocalDate.parse(text)
            } catch (error: Exception) {
                null
            }
        }

    fun setAnchor(userId: Long, day: LocalDate) {
        preferences.edit().putString(anchorKey(userId), day.toString()).apply()
        version.update { it + 1 }
    }

    fun addWords(userId: Long, day: LocalDate, words: Int): Int {
        val saved = preferences.getString(wordsKey(userId), null)?.split("|")
        val before = if (saved != null && saved.size == 2 && saved[0] == day.toString()) {
            saved[1].toIntOrNull() ?: 0
        } else {
            0
        }
        val total = before + words.coerceAtLeast(0)
        preferences.edit().putString(wordsKey(userId), "$day|$total").apply()
        return total
    }

    fun clear(userId: Long) {
        preferences.edit().remove(anchorKey(userId)).remove(wordsKey(userId)).apply()
        version.update { it + 1 }
    }

    private fun anchorKey(userId: Long) = "anchor_$userId"

    private fun wordsKey(userId: Long) = "words_$userId"
}