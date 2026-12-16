package com.example.bookquest.ui.challenge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import data.ChallengeRules
import data.ChallengeType
import data.dao.TodayChallenge

@Composable
fun ChallengeCard(
    userId: Long,
    modifier: Modifier = Modifier
) {
    // The same instance as the one in MainActivity, because both belong to the Activity
    val viewModel: ChallengeViewModel = viewModel()
    val state by remember(viewModel, userId) { viewModel.observe(userId) }
        .collectAsState(initial = ChallengeUiState.Loading)

    // Opening the Account page re-checks the date, so the challenge is never stale after midnight
    LaunchedEffect(userId) {
        viewModel.refresh(userId)
    }

    ChallengeCardContent(
        state = state,
        onRetry = { viewModel.refresh(userId) },
        modifier = modifier
    )
}

@Composable
fun ChallengeCardContent(
    state: ChallengeUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state == ChallengeUiState.Loading) return

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Daily challenge",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (state) {
                ChallengeUiState.Loading -> Unit

                ChallengeUiState.NoChallenge -> Text(
                    text = "No challenge is available today.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ChallengeUiState.Error -> {
                    Text(
                        text = "Could not load today's challenge.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(onClick = onRetry) {
                        Text("Retry")
                    }
                }

                is ChallengeUiState.Ready -> ChallengeBody(state.today)
            }
        }
    }
}

@Composable
private fun ChallengeBody(today: TodayChallenge) {
    val challenge = today.challenge
    val assignment = today.assignment
    val type = ChallengeType.fromId(challenge.id ?: 0L)

    Text(
        text = challenge.name,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )
    Text(
        text = challenge.description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    LinearProgressIndicator(
        progress = {
            if (assignment.isCompleted) {
                1f
            } else {
                ChallengeRules.fraction(assignment.progress, challenge.requirement)
            }
        },
        modifier = Modifier.fillMaxWidth()
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = ChallengeRules.progressLabel(type, assignment.progress, challenge.requirement),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = if (assignment.isCompleted) {
                "Completed · +${challenge.rewardCoins} coins"
            } else {
                "+${challenge.rewardCoins} coins"
            },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}