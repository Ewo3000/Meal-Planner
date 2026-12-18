package com.mealplanner.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mealplanner.app.data.local.LocalMealCache
import com.mealplanner.app.di.AppContainer
import com.mealplanner.app.domain.model.AppPreferences
import com.mealplanner.app.domain.model.AppThemeMode
import com.mealplanner.app.domain.model.HouseholdSyncState
import com.mealplanner.app.domain.model.SyncAccessStatus
import com.mealplanner.app.domain.repository.AuthRepository
import com.mealplanner.app.domain.repository.MealRepository
import com.mealplanner.app.domain.repository.SettingsRepository
import com.mealplanner.app.reminder.MealReminderScheduler
import com.mealplanner.app.reminder.WeeklyPlanningReminderScheduler
import com.mealplanner.app.widget.WidgetUpdateScheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val preferences: AppPreferences = AppPreferences(),
    val syncState: HouseholdSyncState = HouseholdSyncState(),
    val dishCount: Int = 0,
    val isImportingSamples: Boolean = false
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val mealRepository: MealRepository,
    private val authRepository: AuthRepository,
    private val localMealCache: LocalMealCache
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val isImportingSamples = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.preferences,
        authRepository.currentUser,
        mealRepository.syncStatus,
        mealRepository.dishes,
        isImportingSamples
    ) { prefs, user, syncStatus, dishes, importing ->
        val modeLabel = when (syncStatus.accessStatus) {
            SyncAccessStatus.ACTIVE -> "Verbunden · households/shared_household"
            SyncAccessStatus.PERMISSION_DENIED -> "Zugriff verweigert (Whitelist)"
            SyncAccessStatus.ERROR -> syncStatus.errorMessage ?: "Sync-Hinweis"
        }

        SettingsUiState(
            preferences = prefs,
            syncState = HouseholdSyncState(
                householdId = "shared_household",
                firestorePath = "households/shared_household",
                modeLabel = modeLabel,
                currentUser = user,
                syncStatus = syncStatus
            ),
            dishCount = dishes.size,
            isImportingSamples = importing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setUseDynamicColor(enabled)
        }
    }

    fun setAmbientGlowEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAmbientGlowEnabled(enabled)
        }
    }

    fun setShowMacros(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setShowMacros(enabled)
        }
    }

    fun setRemindersEnabled(context: Context, enabled: Boolean) {
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            settingsRepository.setRemindersEnabled(enabled)
            if (enabled) {
                MealReminderScheduler.scheduleNext(
                    context = context,
                    hour = prefs.dailyReminderHour,
                    minute = prefs.dailyReminderMinute
                )
            } else {
                MealReminderScheduler.cancel(context)
            }
        }
    }

    fun setDailyReminderTime(context: Context, hour: Int, minute: Int) {
        val enabled = uiState.value.preferences.remindersEnabled
        viewModelScope.launch {
            settingsRepository.setDailyReminderTime(hour, minute)
            if (enabled) {
                MealReminderScheduler.scheduleNext(context, hour, minute)
            }
        }
    }

    fun setWeeklyPlanningReminderEnabled(context: Context, enabled: Boolean) {
        val prefs = uiState.value.preferences
        viewModelScope.launch {
            settingsRepository.setWeeklyPlanningReminderEnabled(enabled)
            if (enabled) {
                WeeklyPlanningReminderScheduler.scheduleNext(
                    context = context,
                    hour = prefs.weeklyPlanningReminderHour,
                    minute = prefs.weeklyPlanningReminderMinute
                )
            } else {
                WeeklyPlanningReminderScheduler.cancel(context)
            }
        }
    }

    fun setWeeklyPlanningReminderTime(context: Context, hour: Int, minute: Int) {
        val enabled = uiState.value.preferences.weeklyPlanningReminderEnabled
        viewModelScope.launch {
            settingsRepository.setWeeklyPlanningReminderTime(hour, minute)
            if (enabled) {
                WeeklyPlanningReminderScheduler.scheduleNext(context, hour, minute)
            }
        }
    }

    fun importSampleDishes() {
        if (isImportingSamples.value) return
        isImportingSamples.value = true
        viewModelScope.launch {
            try {
                val importedCount = mealRepository.importSampleDishes()
                if (importedCount > 0) {
                    _messages.emit("$importedCount Beispielgerichte in Firestore importiert")
                } else {
                    _messages.emit("Alle Beispielgerichte sind bereits vorhanden")
                }
            } catch (e: Exception) {
                _messages.emit(e.localizedMessage ?: "Import fehlgeschlagen")
            } finally {
                isImportingSamples.value = false
            }
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            authRepository.signOut(context)
            localMealCache.clearCache()
            WidgetUpdateScheduler.updateAllWidgets(context)
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(
                        settingsRepository = container.settingsRepository,
                        mealRepository = container.mealRepository,
                        authRepository = container.authRepository,
                        localMealCache = container.localMealCache
                    ) as T
                }
            }
    }
}
