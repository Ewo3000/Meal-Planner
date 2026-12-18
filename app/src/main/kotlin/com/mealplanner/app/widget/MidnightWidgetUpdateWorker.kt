package com.mealplanner.app.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class MidnightWidgetUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        WidgetSyncHelper.updateAllWidgets(applicationContext)
        WidgetUpdateScheduler.scheduleNextMidnightRefresh(applicationContext)
        return Result.success()
    }
}
