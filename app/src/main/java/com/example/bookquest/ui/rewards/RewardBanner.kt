package com.example.bookquest.ui.rewards

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

private const val NOTICE_MILLIS = 5_000L

// Connects the banner to the RewardViewModel. Put it on top of the whole app.
@Composable
fun RewardBannerHost() {
    // Same instance as the one in BookQuestApp, because both belong to the Activity
    val viewModel: RewardViewModel = viewModel()
    val notices by viewModel.notices.collectAsState()

    val notice = notices.firstOrNull()
    if (notice != null && notice.isError) {
        // A dialog opens above the question dialog and stays until the user has seen it.
        // The banner would time out hidden behind it.
        AlertDialog(
            onDismissRequest = { viewModel.dismiss(notice.id) },
            title = { Text("Something went wrong") },
            text = { Text(notice.message) },
            confirmButton = {
                TextButton(onClick = { viewModel.dismiss(notice.id) }) { Text("OK") }
            }
        )
    } else {
        RewardBanner(
            notice = notice,
            onDismiss = { noticeId -> viewModel.dismiss(noticeId) }
        )
    }
}

@Composable
private fun RewardBanner(
    notice: RewardNotice?,
    onDismiss: (Long) -> Unit
) {
    // After a few seconds, remove this message. Then the next one in the queue appears.
    LaunchedEffect(notice?.id) {
        if (notice != null) {
            delay(NOTICE_MILLIS)
            onDismiss(notice.id)
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        AnimatedContent(
            targetState = notice,
            contentKey = { shownNotice -> shownNotice?.id },
            transitionSpec = {
                (slideInVertically { fullHeight -> -fullHeight } + fadeIn()) togetherWith
                        (slideOutVertically { fullHeight -> -fullHeight } + fadeOut())
            },
            label = "reward-banner"
        ) { shownNotice ->

            if (shownNotice != null) {
                val background = MaterialTheme.colorScheme.primaryContainer
                val textColor = MaterialTheme.colorScheme.onPrimaryContainer

                Surface(
                    onClick = { onDismiss(shownNotice.id) },
                    shape = RoundedCornerShape(16.dp),
                    color = background,
                    contentColor = textColor,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    Text(
                        text = shownNotice.message,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}