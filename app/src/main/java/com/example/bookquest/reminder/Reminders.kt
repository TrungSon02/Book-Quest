package com.example.bookquest.reminder

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import com.example.bookquest.MainActivity
import com.example.bookquest.R
import data.AppDatabase
import data.StreakRules
import java.time.*
import java.util.concurrent.TimeUnit

const val EXTRA_OPEN_HOME = "open_home"
private const val WORK = "reading-reminder"
private const val CHANNEL = "reading-reminders"

// Login isn't saved across app restarts, so remember who to remind
object ReminderUser {
    private fun prefs(c: Context) = c.getSharedPreferences("reminder", Context.MODE_PRIVATE)
    fun save(c: Context, id: Long) = prefs(c).edit().putLong("user_id", id).apply()
    fun clear(c: Context) = prefs(c).edit().remove("user_id").apply()
    fun get(c: Context): Long? = prefs(c).getLong("user_id", -1L).takeIf { it != -1L }
}

// Set by tests only: pretends notifications are allowed or blocked
@Volatile
internal var notificationsOverride: Boolean? = null

// Saves the time only if it is a real time of day
suspend fun saveReminderTime(userDao: data.dao.UserDao, userId: Long, time: String): Boolean {
    if (runCatching { java.time.LocalTime.parse(time) }.isFailure) return false
    userDao.setReminderTime(userId, time)
    return true
}

object ReminderScheduler {
    fun delayMillis(time: String, now: ZonedDateTime): Long {
        var next = now.with(LocalTime.parse(time))
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next).toMillis()
    }

    fun schedule(c: Context, time: String, timezone: String, policy: ExistingWorkPolicy) {
        val zone = runCatching { ZoneId.of(timezone) }.getOrDefault(ZoneId.systemDefault())
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMillis(time, ZonedDateTime.now(zone)), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(c).enqueueUniqueWork(WORK, policy, request)
    }

    fun cancel(c: Context) {
        WorkManager.getInstance(c).cancelUniqueWork(WORK)
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val c = applicationContext
        val userId = ReminderUser.get(c) ?: return Result.success()
        val user = AppDatabase.get(c).userDao().getUserById(userId) ?: return Result.success()
        val today = StreakRules.today(user.timezone)
        val last = StreakRules.parseDay(user.lastDayStreakClaimed)

        if (last == null || last.isBefore(today)) {
            // The stored streak can be stale until the app is opened
            val active = user.currentReadingStreak > 0 && !StreakRules.isBroken(last, today)
            val messages = if (active) listOf(
                "Keep your ${user.currentReadingStreak}-day streak alive!",
                "Your streak is waiting. Read a few pages today."
            ) else listOf(
                "Start a new reading quest today!",
                "Two minutes is enough to begin. Open a book."
            )
            show(c, messages.random())
        }
        ReminderScheduler.schedule(c, user.reminderTime, user.timezone,
            ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    @SuppressLint("MissingPermission") // checked by areNotificationsEnabled()
    private fun show(c: Context, message: String) {
        val manager = NotificationManagerCompat.from(c)
        if (!(notificationsOverride ?: manager.areNotificationsEnabled())) return
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL, "Reading reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(c, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_OPEN_HOME, true)
        val tap = PendingIntent.getActivity(c, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.notify(1, NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.home)
            .setContentTitle("Book Quest")
            .setContentText(message)
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build())
    }
}