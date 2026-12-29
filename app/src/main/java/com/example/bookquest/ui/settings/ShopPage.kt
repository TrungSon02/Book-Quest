package com.example.bookquest.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import data.AppDatabase
import data.CoinRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ShopPage(
    userId: Long,
    onSkins: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    database: AppDatabase = AppDatabase.get(LocalContext.current)
) {
    val user by remember(userId, database) { database.userDao().observeUserById(userId) }
        .collectAsState(initial = null)
    val activeSkin by remember(userId, database) { database.skinDao().observeActive(userId) }
        .collectAsState(initial = null)
    val scope = rememberCoroutineScope()

    var showConfirm by rememberSaveable { mutableStateOf(false) }
    var buying by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val price = CoinRules.STREAK_SAVER_PRICE

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                "Shop",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        val currentUser = user
        if (currentUser == null) {
            CircularProgressIndicator()
        } else {
            Text("Your coins: ${currentUser.coinBalance}")
            SkinShopCard(activeSkin, onSkins)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Streak Saver",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Protects your streak for one missed day in Normal Mode.")
                    Text("You own: ${currentUser.streakSavers}")
                    Text("Price: $price coins")
                    Button(
                        onClick = {
                            message = null
                            showConfirm = true
                        },
                        enabled = !buying,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Buy")
                    }
                }
            }

            message?.let { Text(it) }

            if (showConfirm) {
                val enoughCoins = currentUser.coinBalance >= price

                AlertDialog(
                    onDismissRequest = { if (!buying) showConfirm = false },
                    title = { Text("Buy Streak Saver?") },
                    text = {
                        Column {
                            Text("Price: $price coins")
                            Text("Your balance: ${currentUser.coinBalance} coins")
                            if (!enoughCoins) {
                                Text("Not enough coins", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = enoughCoins && !buying,
                            onClick = {
                                buying = true
                                scope.launch {
                                    message = try {
                                        if (database.rewardDao().buySaver(userId, price)) {
                                            "Streak Saver purchased"
                                        } else {
                                            "Not enough coins"
                                        }
                                    } catch (error: CancellationException) {
                                        throw error
                                    } catch (error: Exception) {
                                        "Purchase failed. Your coins were not taken. Try again."
                                    }
                                    buying = false
                                    showConfirm = false
                                }
                            }
                        ) {
                            Text("Confirm")
                        }
                    },
                    dismissButton = {
                        TextButton(
                            enabled = !buying,
                            onClick = { showConfirm = false }
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}
