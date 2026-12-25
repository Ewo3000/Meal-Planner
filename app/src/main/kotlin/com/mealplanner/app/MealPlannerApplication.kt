package com.mealplanner.app

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.mealplanner.app.data.media.DishImageProcessor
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
import java.util.concurrent.atomic.AtomicInteger

class MealPlannerApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val startupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val startedActivityCount = AtomicInteger(0)

    val isAppInForeground: Boolean
        get() = startedActivityCount.get() > 0

    fun shouldSkipBackgroundWidgetSync(): Boolean =
        ::container.isInitialized && isAppInForeground && container.hasActiveRealtimeSync()

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount.incrementAndGet()
            }

            override fun onActivityStopped(activity: Activity) {
                startedActivityCount.updateAndGet { current -> (current - 1).coerceAtLeast(0) }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        container = AppContainer(this)
        WidgetUpdateScheduler.scheduleNextMidnightRefresh(this)
        WidgetUpdateScheduler.schedulePeriodicSync(this)
        startupScope.launch {
            AppUpdateManager.cleanupOldUpdateFiles(this@MealPlannerApplication)
            DishImageProcessor.cleanupOldCameraFiles(this@MealPlannerApplication)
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
