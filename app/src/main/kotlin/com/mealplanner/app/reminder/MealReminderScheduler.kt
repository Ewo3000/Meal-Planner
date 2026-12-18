package com.mealplanner.app.reminder

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object MealReminderScheduler {

    const val REMINDER_WORK_NAME = "meal_planner_daily_reminder"

    fun calculateDelayUntil(
        hour: Int,
        minute: Int,
        now: LocalDateTime = LocalDateTime.now()
    ): Duration {
        var target = now.toLocalDate().atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        if (!target.isAfter(now.plusMinutes(1))) {
            target = target.plusDays(1)
        }
        return Duration.between(now, target).coerceAtLeast(Duration.ofMinutes(1))
    }

    fun scheduleNext(context: Context, hour: Int, minute: Int) {
        val delay = calculateDelayUntil(hour, minute)
        val request = OneTimeWorkRequestBuilder<MealReminderWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            REMINDER_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(REMINDER_WORK_NAME)
    }
}
