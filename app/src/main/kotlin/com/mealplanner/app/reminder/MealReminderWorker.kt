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
import com.mealplanner.app.data.local.LocalMealCache
import com.mealplanner.app.data.settings.DataStoreSettingsRepository
import com.mealplanner.app.widget.WidgetSyncHelper
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate

class MealReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = DataStoreSettingsRepository(applicationContext).preferences.first()
        if (!prefs.remindersEnabled) {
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
            val snapshot = runCatching {
                LocalMealCache(applicationContext).widgetSnapshotFlow.first()
            }.getOrNull()

            if (snapshot != null) {
                val today = LocalDate.now()
                val todayPlan = snapshot.days[today.toString()]
                val dinnerTitle = WidgetSyncHelper.formatMealTitle(
                    todayPlan?.dinnerName,
                    todayPlan?.dinnerIsLeftover ?: false
                )

                if (dinnerTitle != null) {
                    val details = buildList {
                        todayPlan?.dinnerPrepTimeMinutes?.let { add("⏱ ${it} Min.") }
                        if (!todayPlan?.dinnerTopIngredients.isNullOrEmpty()) {
                            add(todayPlan!!.dinnerTopIngredients.joinToString(", "))
                        }
                    }.joinToString(" · ")

                    postNotification(
                        notificationId = 1001,
                        title = "Heute Abend: $dinnerTitle",
                        body = details.ifEmpty { "Guten Appetit!" }
                    )
                }

                if (today.dayOfWeek == DayOfWeek.SUNDAY) {
                    val nextMonday = today.plusDays(1)
                    val unplannedWeekdays = (0L..4L).count { offset ->
                        val dateIso = nextMonday.plusDays(offset).toString()
                        snapshot.days[dateIso]?.dinnerName.isNullOrBlank()
                    }
                    if (unplannedWeekdays >= 3) {
                        postNotification(
                            notificationId = 1002,
                            title = "Wochenplan für nächste Woche",
                            body = "Noch $unplannedWeekdays Tage unter der Woche offen – jetzt planen!"
                        )
                    }
                }
            }
        }

        MealReminderScheduler.scheduleNext(
            context = applicationContext,
            hour = prefs.dailyReminderHour,
            minute = prefs.dailyReminderMinute
        )
        return Result.success()
    }

    private fun ensureChannel() {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Essensplan & Einkauf",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Tägliche Erinnerung ans heutige Abendessen und Wochenplanung"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun postNotification(notificationId: Int, title: String, body: String) {
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "meal_planner_reminders"
    }
}
