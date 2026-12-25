package com.mealplanner.app.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mealplanner.app.data.local.LocalMealCache
import java.time.LocalDate

class MidnightWidgetUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        // Re-aggregate shopping list & day snapshot locally for the new date/week (works offline)
        runCatching {
            LocalMealCache.from(applicationContext).reaggregateForToday(LocalDate.now())
        }
        WidgetSyncHelper.updateAllWidgets(applicationContext)
        WidgetUpdateScheduler.scheduleNextMidnightRefresh(applicationContext)
        return Result.success()
    }
}
