package com.example.bookquest.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import data.AppDatabase
import data.HabitDayStore
import data.entity.EnglishLevel
import kotlinx.coroutines.launch

@Composable
fun PreferencePage(
    userId: Long,
    modifier: Modifier = Modifier,
    onFinished: (saved: Boolean) -> Unit = {}
){
    var level by rememberSaveable { mutableStateOf<EnglishLevel?>(null) }
    var habitMode by rememberSaveable { mutableStateOf(true) } //on by default for new users
    var selectedGenreIds by rememberSaveable { mutableStateOf<Set<Long>>(emptySet()) }
    var loaded by rememberSaveable { mutableStateOf(false) }

    // What the database held when the page opened (nothing yet for a first-time user)
    var savedLevel by rememberSaveable { mutableStateOf<EnglishLevel?>(null) }
    var savedHabitMode by rememberSaveable { mutableStateOf(true) }
    var savedGenres by rememberSaveable { mutableStateOf<Set<Long>>(emptySet()) }

    var levelError by remember { mutableStateOf<String?>(null) }
    var genreError by remember { mutableStateOf<String?>(null) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    //Get a Context so we can open the database
    val context = LocalContext.current

    //Open the database once, and get the DAO from it
    val database = remember {
        AppDatabase.get(context)
    }
    val preferenceDao = remember {
        database.preferenceDao()
    }
    val scope = rememberCoroutineScope()

    // Genres for the chips, read from the database
    val genresFlow = remember {
        preferenceDao.getGenres()
    }
    val genres by genresFlow.collectAsState(initial = emptyList())

    // If the user already saved preferences, show them again (editing from Account Settings)
    // Saving requires at least one genre, so "has saved genres" means "preferences were saved".
    LaunchedEffect(userId) {
        if (!loaded) {
            val savedGenreIds = preferenceDao.getUserGenreIds(userId)

            if (savedGenreIds.isNotEmpty()) {
                val user = preferenceDao.getUser(userId)
                level = EnglishLevel.entries.firstOrNull { it.name == user?.englishLevel }
                habitMode = user?.habit21dEnabled ?: true
                selectedGenreIds = savedGenreIds.toSet()

                savedLevel = level
                savedHabitMode = habitMode
                savedGenres = selectedGenreIds
            }

            loaded = true
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = modifier.fillMaxSize().systemBarsPadding().padding(16.dp)
    ) {
        //Title
        Text("Reading preferences", fontWeight = FontWeight.Bold, fontSize = 30.sp)

        Column(
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
        ) {
            //Preferred genres
            PreferenceSection("Pick your favorite genres", hint = "Choose at least one", error = genreError) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    genres.forEach { genre ->
                        val genreId = genre.id ?: return@forEach
                        FilterChip(
                            selected = genreId in selectedGenreIds,
                            onClick = {
                                selectedGenreIds = if (genreId in selectedGenreIds) {
                                    selectedGenreIds - genreId
                                } else {
                                    selectedGenreIds + genreId
                                }
                                genreError = null
                            },
                            label = { Text(genre.name) }
                        )
                    }
                }
            }

            //English level
            PreferenceSection("What is your English level?", error = levelError) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EnglishLevel.entries.forEach { option ->
                        FilterChip(
                            selected = level == option,
                            onClick = {
                                level = option
                                levelError = null
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
            }

            //21-Day Habit Formation Mode
            PreferenceSection("Reading habit") {
                HabitModeCard(
                    enabled = habitMode,
                    onToggle = { habitMode = it }
                )
            }
        }

        saveError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        //Continue button
        Button(
            onClick = {
                //Validate first, show an error under the section that is missing
                val chosenLevel = level
                levelError = if (chosenLevel == null) "Please select an English level" else null
                genreError = if (selectedGenreIds.isEmpty()) "Please select at least one preferred genre" else null

                val hasChanges = chosenLevel != savedLevel ||
                        habitMode != savedHabitMode ||
                        selectedGenreIds != savedGenres

                if (chosenLevel != null && selectedGenreIds.isNotEmpty() && !hasChanges) {
                    // Nothing changed: leave the database alone
                    onFinished(false)
                } else if (chosenLevel != null && selectedGenreIds.isNotEmpty()) {
                    scope.launch {
                        isSaving = true
                        saveError = null
                        try {
                            val habitChanged = preferenceDao.savePreferences(
                                userId = userId,
                                level = chosenLevel.name,
                                habitMode = habitMode,
                                genreIds = selectedGenreIds.toList()
                            )
                            // Forget the old program's last completed day and word count
                            if (habitChanged) HabitDayStore(context).clear(userId)
                            onFinished(true)
                        } catch (e: Exception) {
                            saveError = "Preferences could not be saved. Please try again."
                        }
                        isSaving = false
                    }
                }
            },
            enabled = loaded && !isSaving,
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            if (isSaving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text("Continue")
        }
    }
}

@Composable
private fun PreferenceSection(
    title: String,
    hint: String? = null,
    error: String? = null,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        hint?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        content()
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun HabitModeCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Card(
        onClick = { onToggle(!enabled) },
        // Tells screen readers and tests whether the mode is on
        modifier = Modifier.fillMaxWidth().semantics { toggleableState = ToggleableState(enabled) },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (enabled) 2.dp else 1.dp,
            color = if (enabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "21-Day Habit Formation Mode",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Start with tiny daily goals and build up to a real reading habit",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = enabled, onCheckedChange = null)
        }
    }
}