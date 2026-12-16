package com.example.bookquest.ui.habit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bookquest.ui.theme.BookQuestTheme
import data.HabitRules
import data.HabitStage
import data.HabitUiState

@Composable
fun HabitProgressCard(
    userId: Long,
    modifier: Modifier = Modifier
) {
    val viewModel: HabitViewModel = viewModel()
    val state by remember(viewModel, userId) { viewModel.observe(userId) }
        .collectAsState(initial = HabitUiState.Loading)

    HabitProgressContent(state = state, modifier = modifier)
}

@Composable
fun HabitProgressContent(
    state: HabitUiState,
    modifier: Modifier = Modifier
) {
    if (state == HabitUiState.Loading) return

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "21-Day Habit Formation",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            when (state) {
                HabitUiState.Loading -> Unit
                HabitUiState.Off -> Text(
                    text = "Off. Turn it on in Reading preferences.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HabitUiState.Completed -> ProgressBody(
                    stage = HabitStage.NORMAL,
                    day = HabitRules.DAYS_PER_STAGE,
                    done = true,
                    footer = "Program completed. Great work!"
                )
                is HabitUiState.Active -> ProgressBody(
                    stage = state.stage,
                    day = state.day,
                    done = state.doneToday,
                    footer = footerFor(state)
                )
            }
        }
    }
}

private fun footerFor(state: HabitUiState.Active): String = when {
    !state.doneToday -> "Today: ${state.stage.task}"
    state.nextStage == state.stage -> "Tomorrow: ${state.stage.task}"
    else -> "Tomorrow: ${state.nextStage.label} · ${state.nextStage.task}"
}

@Composable
private fun ProgressBody(
    stage: HabitStage,
    day: Int,
    done: Boolean,
    footer: String
) {
    val completedDays = if (done) day else day - 1

    Text(
        text = "Stage ${stage.ordinal + 1} of ${HabitStage.entries.size} · ${stage.label}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    LinearProgressIndicator(
        progress = { completedDays / HabitRules.DAYS_PER_STAGE.toFloat() },
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        text = "Day $day of ${HabitRules.DAYS_PER_STAGE}",
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold
    )
    if (done) {
        Text(
            text = "Completed",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
    Text(
        text = footer,
        style = MaterialTheme.typography.bodyMedium
    )
}

@Preview(showBackground = true)
@Composable
private fun HabitProgressActivePreview() {
    BookQuestTheme {
        HabitProgressContent(HabitUiState.Active(HabitStage.READING, 3, false, HabitStage.READING))
    }
}

@Preview(showBackground = true)
@Composable
private fun HabitProgressStageEndPreview() {
    BookQuestTheme {
        HabitProgressContent(HabitUiState.Active(HabitStage.INITIAL, 7, true, HabitStage.READING))
    }
}

@Preview(showBackground = true)
@Composable
private fun HabitProgressCompletedPreview() {
    BookQuestTheme {
        HabitProgressContent(HabitUiState.Completed)
    }
}

@Preview(showBackground = true)
@Composable
private fun HabitProgressOffPreview() {
    BookQuestTheme {
        HabitProgressContent(HabitUiState.Off)
    }
}