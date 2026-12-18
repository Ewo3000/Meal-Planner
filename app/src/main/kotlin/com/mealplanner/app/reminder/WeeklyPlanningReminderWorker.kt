package com.mealplanner.app.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mealplanner.app.MainActivity
import com.mealplanner.app.R
import com.mealplanner.app.data.settings.DataStoreSettingsRepository
import com.mealplanner.app.ui.navigation.AppDestination
import kotlinx.coroutines.flow.first

class WeeklyPlanningReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = DataStoreSettingsRepository(applicationContext).preferences.first()
        if (!prefs.weeklyPlanningReminderEnabled) {
            return Result.success()
        }

        val canNotify = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        if (canNotify) {
            ensureChannel()
            postNotification()
        }

        WeeklyPlanningReminderScheduler.scheduleNext(
            context = applicationContext,
            hour = prefs.weeklyPlanningReminderHour,
            minute = prefs.weeklyPlanningReminderMinute
        )
        return Result.success()
    }

    private fun ensureChannel() {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Wochenplanung (Samstag)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Wöchentliche Erinnerung am Samstag für das gemeinsame Wochen-Match"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun postNotification() {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_START_TAB, AppDestination.MATCH.name)
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "Zeit fürs Wochen-Match!"
        val body = "Wocheneinkauf steht an – Lust auf 60 Sekunden Food-Tinder?"

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "meal_planner_weekly_planning"
        const val NOTIFICATION_ID = 1003
    }
}
