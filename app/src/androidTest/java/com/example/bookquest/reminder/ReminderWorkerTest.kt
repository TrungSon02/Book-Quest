package com.example.bookquest.reminder

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.testing.TestListenableWorkerBuilder
import data.AppDatabase
import data.StreakRules
import data.entity.UserEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReminderWorkerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(NotificationManager::class.java)

    @Before fun setUp() {
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, "android.permission.POST_NOTIFICATIONS")
        }
        manager.cancelAll()
        SystemClock.sleep(500)
    }

    @After fun tearDown() {
        manager.cancelAll()
        ReminderUser.clear(context)
        ReminderScheduler.cancel(context)
    }

    // Runs the reminder job for a new user and returns the notification text, if any
    private fun remind(streak: Int, claimedDaysAgo: Long, habit: Boolean = false): String? = runBlocking {
        val name = "r${System.nanoTime()}"
        val id = AppDatabase.get(context).userDao().insertUser(
            UserEntity(username = name, email = "$name@test.com", passwordHash = "x",
                englishLevel = "B1", timezone = "UTC", currentReadingStreak = streak,
                lastDayStreakClaimed = StreakRules.today("UTC").minusDays(claimedDaysAgo).toString(),
                habit21dEnabled = habit)
        )
        ReminderUser.save(context, id)
        TestListenableWorkerBuilder<ReminderWorker>(context).build().doWork()
        SystemClock.sleep(1_000)
        manager.activeNotifications.firstOrNull()?.notification?.extras
            ?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
    }

    // AC: UC-011/AC-5
    @Test fun noReminderAfterTodaysStreakIsClaimed() = assertEquals(null, remind(3, 0))

    // AC: UC-011/AC-6
    @Test fun theMessageDependsOnTheStreak() {
        assertTrue(remind(3, 1)!!.contains("streak", ignoreCase = true))
        manager.cancelAll()
        SystemClock.sleep(500)
        val fresh = remind(0, 1)
        assertTrue(fresh in listOf("Start a new reading quest today!",
            "Two minutes is enough to begin. Open a book."))
    }

    // AC: UC-011/AC-10
    @Test fun habitModeUsersAreRemindedToo() = assertTrue(remind(3, 1, habit = true) != null)
}
