package com.mealplanner.app

import android.app.Application
import com.mealplanner.app.data.update.AppUpdateManager
import com.mealplanner.app.di.AppContainer
import com.mealplanner.app.reminder.MealReminderScheduler
import com.mealplanner.app.reminder.WeeklyPlanningReminderScheduler
import com.mealplanner.app.widget.WidgetUpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MealPlannerApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val startupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        WidgetUpdateScheduler.scheduleNextMidnightRefresh(this)
        WidgetUpdateScheduler.schedulePeriodicSync(this)
        startupScope.launch {
            AppUpdateManager.cleanupOldUpdateFiles(this@MealPlannerApplication)
            val prefs = runCatching { container.settingsRepository.preferences.first() }.getOrNull()
            if (prefs?.remindersEnabled == true) {
                MealReminderScheduler.scheduleNext(
                    context = this@MealPlannerApplication,
                    hour = prefs.dailyReminderHour,
                    minute = prefs.dailyReminderMinute
                )
            }
            if (prefs?.weeklyPlanningReminderEnabled == true) {
                WeeklyPlanningReminderScheduler.scheduleNext(
                    context = this@MealPlannerApplication,
                    hour = prefs.weeklyPlanningReminderHour,
                    minute = prefs.weeklyPlanningReminderMinute
                )
            }
        }
    }
}
