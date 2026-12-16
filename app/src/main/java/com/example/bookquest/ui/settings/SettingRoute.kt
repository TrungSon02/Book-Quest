package com.example.bookquest.ui.settings

import com.example.bookquest.ui.habit.HabitProgressCard
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bookquest.ui.challenge.ChallengeCard
import kotlinx.coroutines.delay

private const val NOTICE_DURATION_MS = 2500L

private enum class SettingDestination {
    Main,
    AccountInfo,
    Statistics,
    Shop,
    CoinHistory,
    Reminders
}

@Composable
fun SettingRoute(
    userId: Long,
    account: AccountState,
    actions: AccountActions,
    onEditPreferences: () -> Unit,
    onSignOut: () -> Unit,
    pendingNotice: String?,
    onNoticeConsumed: () -> Unit,
    modifier: Modifier = Modifier
) {
    var destination by rememberSaveable { mutableStateOf(SettingDestination.Main) }
    var showPasswordGate by rememberSaveable { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = destination != SettingDestination.Main) {
        destination = SettingDestination.Main
    }

    LaunchedEffect(pendingNotice) {
        if (pendingNotice != null) {
            notice = pendingNotice
            onNoticeConsumed()
        }
    }

    LaunchedEffect(notice) {
        if (notice != null) {
            delay(NOTICE_DURATION_MS)
            notice = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (destination) {
            SettingDestination.Main -> SettingPage(
                coinBalance = account.coinBalance,
                onAccountInfoClick = { showPasswordGate = true },
                onPreferencesClick = onEditPreferences,
                onStatisticsClick = { destination = SettingDestination.Statistics },
                onShopClick = { destination = SettingDestination.Shop },
                onCoinHistoryClick = { destination = SettingDestination.CoinHistory },
                onRemindersClick = { destination = SettingDestination.Reminders },
                onSignOutClick = onSignOut,
                challengeSection = { ChallengeCard(userId = userId) },
                habitSection = { HabitProgressCard(userId = userId) }
            )
            SettingDestination.AccountInfo -> AccountInfoPage(
                account = account,
                onSave = actions::saveAccount,
                onSaved = {
                    destination = SettingDestination.Main
                    notice = "Account information updated"
                },
                onBack = { destination = SettingDestination.Main }
            )
            SettingDestination.Statistics -> ReadingStatisticsPage(
                userId = userId,
                onBack = { destination = SettingDestination.Main }
            )
            SettingDestination.Shop -> PlaceholderPage(
                title = "Shop",
                onBack = { destination = SettingDestination.Main }
            )
            SettingDestination.CoinHistory -> CoinHistoryPage(
                userId = userId,
                onBack = { destination = SettingDestination.Main }
            )
            SettingDestination.Reminders -> PlaceholderPage(
                title = "Reading reminder settings",
                onBack = { destination = SettingDestination.Main }
            )
        }

        notice?.let { message ->
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 6.dp
            ) {
                Text(
                    text = message,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        if (showPasswordGate) {
            PasswordGateDialog(
                onVerify = actions::verifyPassword,
                onVerified = {
                    showPasswordGate = false
                    destination = SettingDestination.AccountInfo
                },
                onDismiss = { showPasswordGate = false }
            )
        }
    }
}

@Composable
private fun PlaceholderPage(
    title: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = "This screen is not available yet.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}