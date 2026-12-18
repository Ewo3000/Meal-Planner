package com.mealplanner.app.domain.repository

import com.mealplanner.app.domain.model.AppPreferences
import com.mealplanner.app.domain.model.AppThemeMode
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.QuickAddChipItem
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val preferences: Flow<AppPreferences>

    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setUseDynamicColor(enabled: Boolean)
    suspend fun setHidePantryItems(hide: Boolean)
    suspend fun setShoppingFromTodayOnly(fromTodayOnly: Boolean)
    suspend fun setCategoryOrder(order: List<IngredientCategory>)
    suspend fun setRemindersEnabled(enabled: Boolean)
    suspend fun setDailyReminderTime(hour: Int, minute: Int)
    suspend fun setWeeklyPlanningReminderEnabled(enabled: Boolean)
    suspend fun setWeeklyPlanningReminderTime(hour: Int, minute: Int)
    suspend fun setAmbientGlowEnabled(enabled: Boolean)
    suspend fun setShowMacros(enabled: Boolean)
    suspend fun setCustomQuickAddChips(chips: List<QuickAddChipItem>)
}
