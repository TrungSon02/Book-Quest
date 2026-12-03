package com.example.bookquest.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.room.withTransaction
import data.AppDatabase
import data.entity.UserEntity
import data.entity.UserGenreCrossRef
import data.entity.UserLibraryEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal const val PHASE3_DEMO_ENABLED = true

/** DEBUG BUILD ONLY: explicitly create synthetic local accounts, never sign in as an existing user. */
@Composable
internal fun Phase3AccountPanel(modifier: Modifier, selectedDemoUserId: Long?, onSelectDemoUser: (Long?) -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    Column(modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Phase 3 · local debug profiles")
        Text("These buttons create synthetic users in this device's Room database. They do not authenticate or modify real users.")
        Text("Selected demo user ID: ${selectedDemoUserId ?: "None"}")
        listOf("a" to "A — Genre and English level, no history", "b" to "B — Different genre and English level", "history" to "C — Same preferences as A, with reading history").forEach { (kind, label) ->
            Button(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        val result = createOrGetDemo(AppDatabase.get(context), kind)
                        onSelectDemoUser(result.first)
                        message = result.second + " · tap Home to see ranking."
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        message = "Could not create demo profile: ${e.message ?: "database error"}"
                    } finally { busy = false }
                }
            }) { Text(label) }
        }
        Button(enabled = !busy, onClick = { onSelectDemoUser(null); message = "Guest selected." }) { Text("Use guest (A–Z)") }
        if (message.isNotEmpty()) Text(message)
    }
}

private suspend fun createOrGetDemo(db: AppDatabase, kind: String): Pair<Long, String> {
    require(kind in setOf("a", "b", "history"))
    val catalog = db.bookDao().searchBooks("", null, null).first()
    val genres = catalog.flatMap { it.genres }.filter { it.id != null }.distinctBy { it.id }.sortedBy { it.name }
    require(genres.size >= 2) { "At least two catalog genres are needed" }
    val genreA = genres.first()
    val genreB = genres.firstOrNull { candidate -> candidate.id != genreA.id && catalog.any { row -> row.genres.any { g -> g.id == candidate.id } && row.genres.none { g -> g.id == genreA.id } } } ?: genres[1]
    val selected = if (kind == "b") genreB else genreA
    val level = if (kind == "b") "C1" else "A2"
    val historyBook = catalog.firstOrNull { row -> row.book.id != null && row.genres.any { it.id == genreB.id } && row.genres.none { it.id == genreA.id } }
        ?: catalog.firstOrNull { row -> row.book.id != null && row.genres.any { it.id == genreB.id } }
    val email = "bookquest-phase3-$kind@example.invalid"
    val marker = "Phase3Demo-$kind"
    return db.withTransaction {
        val users = db.userDao()
        val existing = users.getUserByEmail(email)
        if (existing != null) {
            require(existing.username == marker && existing.passwordHash == "DEBUG_ONLY_NO_LOGIN") { "Demo email is already occupied" }
            val id = requireNotNull(existing.id)
            val savedGenres = users.getUserGenreIds(id).map { gid -> genres.firstOrNull { it.id == gid }?.name ?: "#$gid" }
            return@withTransaction id to "Existing demo: ${savedGenres.joinToString()}, ${existing.englishLevel}"
        }
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
        val id = users.insertUser(UserEntity(username = marker, email = email,
            passwordHash = "DEBUG_ONLY_NO_LOGIN", englishLevel = level, createdAt = now))
        users.insertUserGenres(listOf(UserGenreCrossRef(id, requireNotNull(selected.id))))
        if (kind == "history") {
            val book = requireNotNull(historyBook) { "No history book available" }.book
            db.readingDao().insertLibraryEntry(UserLibraryEntity(userId = id, bookId = requireNotNull(book.id), status = "COMPLETED", addedAt = now))
        }
        id to ("Created demo: ${selected.name}, $level" + if (kind == "history") ", completed ${historyBook?.book?.title}" else "")
    }
}
