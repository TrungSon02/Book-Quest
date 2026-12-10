package com.example.bookquest.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bookquest.ui.theme.BookQuestTheme
import data.WeeklyActivityRules
import data.model.ReadingActivityDay
import data.model.ReadingDayStatus
import data.model.ReadingStatistics
import data.model.WeeklyReadingActivity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Account settings entry point. Each signed-in user has a separate ViewModel. */
@Composable
fun ReadingStatisticsPage(
    userId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val model: ReadingStatisticsViewModel = viewModel(
        key = "reading-statistics:$userId",
        factory = remember(context, userId) { ReadingStatisticsViewModel.factory(context, userId) }
    )
    val statistics by model.state.collectAsState()
    val weekly by model.weeklyState.collectAsState()
    ReadingStatisticsContent(statistics, weekly, onBack, model::retry, model::retryWeeklyActivity, modifier)
}

/** Stateless content so previews and UI tests never need a real user's database. */
@Composable
internal fun ReadingStatisticsContent(
    statisticsState: ReadingStatisticsState,
    weeklyState: WeeklyActivityState,
    onBack: () -> Unit,
    onRetryStatistics: () -> Unit,
    onRetryWeekly: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Reading statistics", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("All-time statistics", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            when (statisticsState) {
                ReadingStatisticsState.Loading -> LoadingSection("Loading reading statistics…", "statistics_loading")
                ReadingStatisticsState.Error -> ErrorSection("Could not load reading statistics.",
                    "Retry statistics", onRetryStatistics, "statistics_error")
                is ReadingStatisticsState.Success -> MetricsGrid(statisticsState.statistics)
            }
            Text("Daily Reading Activity", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            when (weeklyState) {
                WeeklyActivityState.Loading -> LoadingSection("Loading weekly activity…", "weekly_loading")
                WeeklyActivityState.Error -> ErrorSection("Could not load weekly reading activity.",
                    "Retry weekly activity", onRetryWeekly, "weekly_error")
                is WeeklyActivityState.Success -> WeeklyActivityCard(weeklyState.activity)
            }
        }
    }
}

@Composable
private fun MetricsGrid(statistics: ReadingStatistics) {
    val metrics = ReadingStatisticsFormatting.metrics(statistics)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // A single column on narrow screens or at large accessibility font sizes.
        val columns = if (maxWidth < 300.dp || LocalDensity.current.fontScale > 1.3f) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (group in metrics.chunked(columns)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (metric in group) {
                        MetricCard(metric, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(metric: StatisticMetric, modifier: Modifier = Modifier) {
    val isStreak = metric.id == "current_streak" || metric.id == "longest_streak"
    Card(
        modifier = modifier.testTag("metric_${metric.id}").semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isStreak) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (isStreak) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(metric.label, style = MaterialTheme.typography.labelLarge)
            Text(metric.value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun WeeklyActivityCard(activity: WeeklyReadingActivity) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(ReadingStatisticsFormatting.weekRange(activity.weekStart, activity.weekEnd),
                style = MaterialTheme.typography.bodyMedium)
            val qualified = activity.days.count { it.status == ReadingDayStatus.QUALIFIED }
            Text("$qualified of 7 days qualified", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 275.dp || LocalDensity.current.fontScale > 1.3f) {
                    // Readable at large font sizes; still shows the same seven days.
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        activity.days.forEach { day ->
                            DayCell(day, day.date == activity.today, compact = false, modifier = Modifier.fillMaxWidth())
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        activity.days.forEach { day ->
                            DayCell(day, day.date == activity.today, compact = true, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            // Text and symbols distinguish states even without color perception.
            Text("✓ Qualified   × Missed\n… Today pending   – Future",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("A qualified day means you fulfilled the daily streak requirement.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DayCell(day: ReadingActivityDay, isToday: Boolean, compact: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val (symbol, status) = when (day.status) {
        ReadingDayStatus.QUALIFIED -> "✓" to "Qualified"
        ReadingDayStatus.MISSED -> "×" to "Missed"
        ReadingDayStatus.TODAY_PENDING -> "…" to "Today pending"
        ReadingDayStatus.FUTURE -> "–" to "Future"
    }
    val (background, foreground) = when (day.status) {
        ReadingDayStatus.QUALIFIED -> scheme.primaryContainer to scheme.onPrimaryContainer
        ReadingDayStatus.TODAY_PENDING -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        ReadingDayStatus.MISSED -> scheme.surfaceVariant to scheme.onSurfaceVariant
        ReadingDayStatus.FUTURE -> scheme.surface to scheme.onSurface
    }
    val fullDate = day.date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault()))
    Surface(
        modifier = modifier.testTag("day_${day.date}").clearAndSetSemantics {
            contentDescription = "$fullDate: $status${if (isToday) ", today" else ""}"
        },
        color = background, contentColor = foreground, shape = RoundedCornerShape(8.dp),
        border = if (isToday) BorderStroke(1.dp, scheme.primary) else null
    ) {
        if (compact) {
            Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(day.date.format(DateTimeFormatter.ofPattern("EE", Locale.getDefault())),
                    style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.bodySmall)
                Text(symbol, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        } else {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(day.date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())),
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text("$symbol $status", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun LoadingSection(message: String, tag: String) {
    Row(Modifier.fillMaxWidth().testTag(tag).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        Text(message, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ErrorSection(message: String, retryLabel: String, onRetry: () -> Unit, tag: String) {
    Card(Modifier.fillMaxWidth().testTag(tag), colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onRetry) { Text(retryLabel) }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ReadingStatisticsPreview() {
    BookQuestTheme(dynamicColor = false) {
        ReadingStatisticsContent(
            ReadingStatisticsState.Success(ReadingStatistics(12, 5, 66720, 48, 42850, 7, 12, 4500)),
            WeeklyActivityState.Success(WeeklyActivityRules.build(LocalDate.of(2026, 12, 9),
                listOf("2026-12-07"))), {}, {}, {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun EmptyReadingStatisticsPreview() {
    BookQuestTheme(darkTheme = true, dynamicColor = false) {
        ReadingStatisticsContent(ReadingStatisticsState.Success(ReadingStatistics()),
            WeeklyActivityState.Success(WeeklyActivityRules.build(LocalDate.of(2026, 12, 9), emptyList())),
            {}, {}, {})
    }
}
