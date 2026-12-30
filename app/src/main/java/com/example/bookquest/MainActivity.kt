package com.example.bookquest

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.work.ExistingWorkPolicy
import com.example.bookquest.reminder.EXTRA_OPEN_HOME
import com.example.bookquest.reminder.ReminderScheduler
import com.example.bookquest.reminder.ReminderUser
import com.example.bookquest.ui.PreferencePage
import com.example.bookquest.ui.auth.AuthRoute
import com.example.bookquest.ui.challenge.ChallengeIntroDialog
import com.example.bookquest.ui.challenge.ChallengeViewModel
import com.example.bookquest.ui.home.HomePage
import com.example.bookquest.ui.reading.ReadingBookRoute
import com.example.bookquest.ui.rewards.RewardBannerHost
import com.example.bookquest.ui.rewards.RewardViewModel
import com.example.bookquest.ui.settings.SettingTab
import com.example.bookquest.ui.theme.BookQuestTheme
import data.AppDatabase
import kotlinx.coroutines.CancellationException
import com.example.bookquest.ui.habit.HabitViewModel
import data.ChallengeEvent
import data.ChallengeEvents

@Composable
fun BookQuestApp(openHome: Int = 0) {
    val session = rememberSaveable { mutableStateOf<Long?>(null) }
    val context = LocalContext.current
    val skin = session.value?.let { id ->
        key(id) {
            val dao = remember { AppDatabase.get(context).skinDao() }
            LaunchedEffect(id) {
                try {
                    dao.ensureDefault(id)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    Log.e("BookQuestApp", "Could not initialize default skin", error)
                }
            }
            remember(dao, id) { dao.observeActive(id) }.collectAsState(initial = null).value
        }
    }
    BookQuestTheme(skin = skin) {
        Box(modifier = Modifier.fillMaxSize()) {
            BookQuestContent(openHome, session)
            RewardBannerHost()
        }
    }
}

@Composable
private fun BookQuestContent(openHome: Int, session: MutableState<Long?>) {
    var authenticatedUserId by session
    // null = not checked yet for the logged-in user
    var needsPreferences by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedBookId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingPreferences by rememberSaveable { mutableStateOf(false) }
    var pendingNotice by rememberSaveable { mutableStateOf<String?>(null) }

    val currentUserId = authenticatedUserId
    // One shared instance: it pays the rewards, and the banner shows their messages
    val rewardViewModel: RewardViewModel = viewModel()
    val challengeViewModel: ChallengeViewModel = viewModel()
    val habitViewModel: HabitViewModel = viewModel()
    LaunchedEffect(openHome) {
        if (openHome > 0) { selectedTab = 0; selectedBookId = null; editingPreferences = false }
    }
    if (currentUserId == null) {
        AuthRoute(
            onAuthenticated = { user, _ ->
                needsPreferences = null
                authenticatedUserId = user.id
                selectedTab = 0
                selectedBookId = null
            }
        )
        return
    }
    val context = LocalContext.current

    // When the user logs in, a missed day ends their streak
    // When the user logs in, a missed day ends their streak, unless Streak Savers protect it
    LaunchedEffect(currentUserId) {
        try {
            val used = AppDatabase.get(context).rewardDao().refreshStreak(currentUserId)
            if (used > 0) {
                rewardViewModel.addNotice("Used $used Streak Saver(s). Your streak is protected.")
            }

            ReminderUser.save(context, currentUserId)
            AppDatabase.get(context).userDao().getUserById(currentUserId)?.let {
                ReminderScheduler.schedule(context, it.reminderTime, it.timezone, ExistingWorkPolicy.KEEP)
            }
        } catch (error: Exception) {
            if (error is CancellationException) throw error

            Log.e("BookQuestApp", "Could not refresh the reading streak", error)
        }
    }

    // UC-001: where to go depends on whether preferences were completed, not on new vs existing.
    // Saving preferences requires a genre, so "has genres" means "completed".
    LaunchedEffect(currentUserId) {
        if (needsPreferences != null) return@LaunchedEffect

        needsPreferences = try {
            AppDatabase.get(context).userDao().getUserGenreIds(currentUserId).isEmpty()
        } catch (error: Exception) {
            if (error is CancellationException) throw error

            Log.e("BookQuestApp", "Could not check the reading preferences", error)
            true
        }
    }

    if (needsPreferences == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (needsPreferences == true) {
        PreferencePage(
            userId = currentUserId,
            onFinished = {
                needsPreferences = false
                selectedTab = 0
            }
        )
        return
    }

    if (editingPreferences) {
        BackHandler { editingPreferences = false }
        PreferencePage(
            userId = currentUserId,
            onFinished = { saved ->
                editingPreferences = false
                if (saved) pendingNotice = "Reading preferences updated"
            }
        )
        return
    }

    LaunchedEffect(currentUserId) {
        challengeViewModel.refresh(currentUserId)
    }

    // "Open the app" also means coming back to it, for example the next morning
    val lifecycle = (LocalActivity.current as? ComponentActivity)?.lifecycle
    LaunchedEffect(currentUserId, lifecycle) {
        lifecycle?.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            habitViewModel.onAppOpened(currentUserId) { message, isError ->
                rewardViewModel.addNotice(message, isError)
            }
        }
    }

    // Challenge results that come from the reading session tracker (it lives outside any screen)
    LaunchedEffect(Unit) {
        ChallengeEvents.events.collect { event ->
            when (event) {
                is ChallengeEvent.Completed -> rewardViewModel.addNotice(
                    "Challenge complete: ${event.challengeName} · +${event.coins} coins"
                )
                ChallengeEvent.Failed -> rewardViewModel.addNotice(
                    "Could not update your daily challenge. Your coins were not changed.",
                    isError = true
                )
            }
        }
    }

    val activeBookId = selectedBookId
    if (activeBookId != null) {
        ReadingBookRoute(
            bookId = activeBookId,
            userId = currentUserId,
            onBackClick = { selectedBookId = null },
            onQuizAnswered = { _, correct ->
                rewardViewModel.onQuestionAnswered(currentUserId, correct)
                habitViewModel.onQuestionAnswered(currentUserId, correct) { message, isError ->
                    rewardViewModel.addNotice(message, isError)
                }
                challengeViewModel.onQuestionAnswered(currentUserId, correct) { message, isError ->
                    rewardViewModel.addNotice(message, isError)
                }
            },
            onWordsRead = { words ->
                habitViewModel.onWordsRead(currentUserId, words) { message, isError ->
                    rewardViewModel.addNotice(message, isError)
                }
                challengeViewModel.onWordsRead(currentUserId, words) { message, isError ->
                    rewardViewModel.addNotice(message, isError)
                }
            }
        )
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(painter = painterResource(R.drawable.home), contentDescription = null) },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(painter = painterResource(R.drawable.account), contentDescription = null) },
                )
            }
        }
    ) { innerPadding ->
        when (selectedTab) {
            0 -> HomePage(
                modifier = Modifier.padding(innerPadding),
                userId = currentUserId,
                onBookClick = { bookId -> selectedBookId = bookId },
                onPurchaseNotice = { message, isError ->
                    rewardViewModel.addNotice(message, isError)
                }
            )
            1 -> SettingTab(
                userId = currentUserId,
                onEditPreferences = { editingPreferences = true },
                onSignOut = {
                    challengeViewModel.dismissNewChallenge()
                    rewardViewModel.clear()
                    authenticatedUserId = null
                    needsPreferences = null
                    editingPreferences = false
                    pendingNotice = null
                    selectedBookId = null
                    selectedTab = 0
                    ReminderUser.clear(context)
                    ReminderScheduler.cancel(context)
                },
                pendingNotice = pendingNotice,
                onNoticeConsumed = { pendingNotice = null },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }

    // When today's challenge has just been assigned, show it once in a dialog
    val newChallenge by challengeViewModel.newChallenge.collectAsState()
    newChallenge?.let { challenge ->
        ChallengeIntroDialog(
            challenge = challenge,
            onDismiss = { challengeViewModel.dismissNewChallenge() }
        )
    }
}

class MainActivity : ComponentActivity() {
    private var openHome by mutableIntStateOf(0)
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_HOME, false)) openHome++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && savedInstanceState == null) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        enableEdgeToEdge()
        setContent {
            BookQuestApp(openHome)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    BookQuestTheme {
        HomePage()
    }
}
