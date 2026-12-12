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
                HabitUiState.Completed -> Text(
                    text = "Program completed. Great work!",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                is HabitUiState.Active -> ActiveBody(state)
            }
        }
    }
}

@Composable
private fun ActiveBody(state: HabitUiState.Active) {
    Text(
        text = "Stage ${state.stage.ordinal + 1} of ${HabitStage.entries.size} · ${state.stage.label}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    LinearProgressIndicator(
        progress = { (state.day - 1) / HabitRules.DAYS_PER_STAGE.toFloat() },
        modifier = Modifier.fillMaxWidth()
    )
    if (state.doneToday) {
        Text(
            text = "Today's goal completed",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Tomorrow: ${state.stage.task}",
            style = MaterialTheme.typography.bodyMedium
        )
    } else {
        Text(
            text = "Day ${state.day} of ${HabitRules.DAYS_PER_STAGE}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Today: ${state.stage.task}",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HabitProgressActivePreview() {
    BookQuestTheme {
        HabitProgressContent(HabitUiState.Active(HabitStage.READING, 3, false))
    }
}

@Preview(showBackground = true)
@Composable
private fun HabitProgressDonePreview() {
    BookQuestTheme {
        HabitProgressContent(HabitUiState.Active(HabitStage.INITIAL, 4, true))
    }
}

@Preview(showBackground = true)
@Composable
private fun HabitProgressOffPreview() {
    BookQuestTheme {
        HabitProgressContent(HabitUiState.Off)
    }
}