package com.mealplanner.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.mealplanner.app.data.local.WidgetCacheDiff
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

object WidgetUpdateScheduler {

    const val MIDNIGHT_WORK_NAME = "meal_planner_midnight_widget_refresh"
    const val PERIODIC_SYNC_WORK_NAME = "meal_planner_periodic_widget_sync"

    /**
     * Computes delay until 00:05 of the next day so the widget refreshes reliably after midnight.
     */
    fun calculateDelayUntilNextMidnight(now: LocalDateTime = LocalDateTime.now()): Duration {
        val nextRefresh = now.toLocalDate().plusDays(1).atTime(0, 5)
        return Duration.between(now, nextRefresh).coerceAtLeast(Duration.ofMinutes(1))
    }

    suspend fun updateAllWidgets(context: Context) {
        WidgetSyncHelper.updateAllWidgets(context)
    }

    suspend fun updateWidgetsForDiff(context: Context, diff: WidgetCacheDiff) {
        if (!diff.hasChanges) return
        val appContext = context.applicationContext
        if (diff.mealsChanged) {
            runCatching { MealPlannerWidget().updateAll(appContext) }
            runCatching { WeeklyOverviewWidget().updateAll(appContext) }
        }
        if (diff.shoppingChanged) {
            runCatching { ShoppingListWidget().updateAll(appContext) }
        }
    }

    fun scheduleNextMidnightRefresh(context: Context) {
        val delay = calculateDelayUntilNextMidnight()
        val request = OneTimeWorkRequestBuilder<MidnightWidgetUpdateWorker>()
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            MIDNIGHT_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun schedulePeriodicSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<PeriodicWidgetSyncWorker>(
            30,
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_SYNC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
