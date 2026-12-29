package com.example.bookquest.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.example.bookquest.ui.theme.BookQuestTheme

@Composable
fun SettingPage(
    coinBalance: Int,
    onAccountInfoClick: () -> Unit,
    onPreferencesClick: () -> Unit,
    onStatisticsClick: () -> Unit,
    onShopClick: () -> Unit,
    onCoinHistoryClick: () -> Unit,
    onRemindersClick: () -> Unit,
    onSignOutClick: () -> Unit,
    challengeSection: @Composable () -> Unit = {},
    habitSection: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CoinBadge(coinBalance = coinBalance)

        challengeSection()

        habitSection()

        Spacer(Modifier.height(8.dp))

        SettingItem(
            icon = Icons.Filled.Person,
            title = "Account information",
            onClick = onAccountInfoClick
        )
        SettingItem(
            icon = Icons.Filled.Settings,
            title = "Reading preferences",
            onClick = onPreferencesClick
        )
        SettingItem(
            icon = Icons.AutoMirrored.Filled.List,
            title = "Reading statistics",
            onClick = onStatisticsClick
        )
        SettingItem(
            icon = Icons.Filled.ShoppingCart,
            title = "Shop",
            onClick = onShopClick
        )
        SettingItem(
            icon = Icons.Filled.DateRange,
            title = "Coin transaction history",
            onClick = onCoinHistoryClick
        )
        SettingItem(
            icon = Icons.Filled.Notifications,
            title = "Reading reminder settings",
            onClick = onRemindersClick
        )

        Spacer(Modifier.height(8.dp))

        OutlinedButton(
            onClick = onSignOutClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(text = "Sign out", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun CoinBadge(coinBalance: Int) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CoinIcon()
            Text(
                text = coinBalance.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun CoinIcon() {
    Surface(
        modifier = Modifier.size(28.dp),
        shape = CircleShape,
        color = Color(0xFFFFC107),
        border = BorderStroke(2.dp, Color(0xFFB8860B))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "$",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF7A5200)
            )
        }
    }
}

@Composable
private fun SettingItem(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingPagePreview() {
    BookQuestTheme {
        SettingPage(
            coinBalance = 5000,
            onAccountInfoClick = {},
            onPreferencesClick = {},
            onStatisticsClick = {},
            onShopClick = {},
            onCoinHistoryClick = {},
            onRemindersClick = {},
            onSignOutClick = {}
        )
    }
}
