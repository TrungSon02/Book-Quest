package com.example.bookquest.reminder

import android.app.ActivityOptions
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.bookquest.MainActivity
import data.AppDatabase
import data.entity.UserEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// The scheduled time is simulated with WorkManager's test driver
@RunWith(AndroidJUnit4::class)
class ReminderDeliveryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val users = AppDatabase.get(context).userDao()
    private var id = 0L

    @Before fun setUp() {
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation
                .grantRuntimePermission(context.packageName, "android.permission.POST_NOTIFICATIONS")
        }
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        manager.cancelAll()
        val name = "d${System.nanoTime()}"
        id = runBlocking {
            users.insertUser(UserEntity(username = name, email = "$name@test.com",
                passwordHash = "x", englishLevel = "B1", timezone = "UTC"))
        }
        ReminderUser.save(context, id)
        SystemClock.sleep(500)
    }

    @After fun tearDown() {
        notificationsOverride = null
        manager.cancelAll()
        ReminderUser.clear(context)
        ReminderScheduler.cancel(context)
    }

    private fun scheduled() = WorkManager.getInstance(context)
        .getWorkInfosForUniqueWork("reading-reminder").get()
        .filter { it.state == WorkInfo.State.ENQUEUED }

    private fun timeArrives() {
        ReminderScheduler.schedule(context, "17:00", "UTC", ExistingWorkPolicy.REPLACE)
        WorkManagerTestInitHelper.getTestDriver(context)!!.setInitialDelayMet(scheduled().single().id)
        SystemClock.sleep(3_000)
    }

    private fun savedTime() = runBlocking { users.getUserById(id)!!.reminderTime }

    // AC: UC-011/AC-2
    @Test fun aNewTimeIsSavedAndScheduled() = runBlocking {
        assertTrue(saveReminderTime(users, id, "06:30"))
        assertEquals("06:30", savedTime())
        ReminderScheduler.schedule(context, savedTime(), "UTC", ExistingWorkPolicy.REPLACE)
        assertEquals(1, scheduled().size)
    }

    // AC: UC-011/AC-3
    @Test fun anInvalidTimeIsNotSaved() = runBlocking {
        val before = savedTime()
        assertFalse(saveReminderTime(users, id, "24:00"))
        assertFalse(saveReminderTime(users, id, "12:60"))
        assertEquals(before, savedTime())
    }

    // AC: UC-011/AC-4
    @Test fun oneNotificationIsSentWhenTheTimeArrives() {
        timeArrives()
        assertEquals(1, manager.activeNotifications.size)
    }

    // AC: UC-011/AC-7, UC-011/AC-8
    @Test fun remindersStopWithoutPermissionAndResumeWithIt() {
        val time = savedTime()
        notificationsOverride = false
        timeArrives()
        assertEquals(0, manager.activeNotifications.size)
        notificationsOverride = true
        timeArrives()
        assertEquals(1, manager.activeNotifications.size)
        assertEquals(time, savedTime())
    }

    // AC: UC-011/AC-9
    @Test fun tappingTheNotificationOpensTheApp() {
        timeArrives()
        val tap = manager.activeNotifications.single().notification.contentIntent
        val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
        val options = if (Build.VERSION.SDK_INT >= 34) {
            ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle()
        } else null
        tap.send(context, 0, null, null, null, null, options)
        val activity = instrumentation.waitForMonitorWithTimeout(monitor, 10_000)
        assertNotNull(activity)
        activity!!.finish()
    }
}
