package com.example.bookquest.ui.settings

import com.example.bookquest.reminder.saveReminderTime
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.work.ExistingWorkPolicy
import com.example.bookquest.reminder.ReminderScheduler
import data.AppDatabase
import data.entity.UserEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Locale

@Composable
fun ReminderPage(
    userId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val userDao = remember { AppDatabase.get(context).userDao() }
    val user by remember(userId) { userDao.observeUserById(userId) }
        .collectAsState(initial = null)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                "Reading reminder settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        val currentUser = user
        if (currentUser == null) {
            CircularProgressIndicator()
        } else {
            ReminderPicker(currentUser)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderPicker(user: UserEntity) {
    val context = LocalContext.current
    val userDao = remember { AppDatabase.get(context).userDao() }
    val scope = rememberCoroutineScope()

    val savedTime = remember {
        runCatching { LocalTime.parse(user.reminderTime) }.getOrDefault(LocalTime.of(17, 0))
    }
    val state = rememberTimePickerState(
        initialHour = savedTime.hour,
        initialMinute = savedTime.minute,
        is24Hour = true
    )
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    Text("Current reminder: ${user.reminderTime}")
    TimePicker(state = state)

    Button(
        enabled = !saving,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            scope.launch {
                saving = true
                message = null
                try {
                    val time = "%02d:%02d".format(Locale.US, state.hour, state.minute)
                    require(saveReminderTime(userDao, user.id!!, time))
                    ReminderScheduler.schedule(
                        context, time, user.timezone, ExistingWorkPolicy.REPLACE
                    )
                    message = "Reminder time saved"
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    message = "Could not save the reminder time. Please try again."
                }
                saving = false
            }
        }
    ) {
        Text("Save")
    }

    message?.let { Text(it) }
}