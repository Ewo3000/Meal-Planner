package com.mealplanner.app.reminder

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit

object WeeklyPlanningReminderScheduler {

    const val WEEKLY_PLANNING_WORK_NAME = "meal_planner_weekly_planning_reminder"

    fun calculateDelayUntilNextSaturday(
        hour: Int,
        minute: Int,
        now: LocalDateTime = LocalDateTime.now()
    ): Duration {
        val clampedHour = hour.coerceIn(0, 23)
        val clampedMinute = minute.coerceIn(0, 59)
        val nextOrSameSaturday = now.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
        var target = nextOrSameSaturday.atTime(clampedHour, clampedMinute)
        if (!target.isAfter(now.plusMinutes(1))) {
            target = nextOrSameSaturday.plusWeeks(1).atTime(clampedHour, clampedMinute)
        }
        return Duration.between(now, target).coerceAtLeast(Duration.ofMinutes(1))
    }

    fun scheduleNext(context: Context, hour: Int, minute: Int) {
        val delay = calculateDelayUntilNextSaturday(hour, minute)
        val request = OneTimeWorkRequestBuilder<WeeklyPlanningReminderWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            WEEKLY_PLANNING_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext)
            .cancelUniqueWork(WEEKLY_PLANNING_WORK_NAME)
    }
}
