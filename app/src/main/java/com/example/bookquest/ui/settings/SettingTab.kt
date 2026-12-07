package com.example.bookquest.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import data.AppDatabase

@Composable
fun SettingTab(
    userId: Long,
    onEditPreferences: () -> Unit,
    onSignOut: () -> Unit,
    pendingNotice: String?,
    onNoticeConsumed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val userDao = remember { AppDatabase.get(context).userDao() }
    val actions = remember(userId) { RoomAccountActions(userDao, userId) }
    val user by remember(userId) { userDao.observeUserById(userId) }
        .collectAsState(initial = null)

    val currentUser = user
    if (currentUser == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    } else {
        SettingRoute(
            userId = userId,
            account = AccountState(
                coinBalance = currentUser.coinBalance,
                username = currentUser.username,
                email = currentUser.email
            ),
            actions = actions,
            onEditPreferences = onEditPreferences,
            onSignOut = onSignOut,
            pendingNotice = pendingNotice,
            onNoticeConsumed = onNoticeConsumed,
            modifier = modifier
        )
    }
}