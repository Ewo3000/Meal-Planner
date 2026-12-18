package com.mealplanner.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mealplanner.app.domain.model.AppPreferences
import com.mealplanner.app.domain.model.AppThemeMode
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.QuickAddChipItem
import com.mealplanner.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "meal_planner_settings"
)

class DataStoreSettingsRepository(
    private val context: Context
) : SettingsRepository {

    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val dynamicColorKey = booleanPreferencesKey("use_dynamic_color")
    private val hidePantryKey = booleanPreferencesKey("hide_pantry_items")
    private val shoppingFromTodayKey = booleanPreferencesKey("shopping_from_today_only")
    private val categoryOrderKey = stringPreferencesKey("shopping_category_order")
    private val remindersEnabledKey = booleanPreferencesKey("reminders_enabled")
    private val reminderHourKey = intPreferencesKey("daily_reminder_hour")
    private val reminderMinuteKey = intPreferencesKey("daily_reminder_minute")
    private val weeklyPlanningReminderEnabledKey = booleanPreferencesKey("weekly_planning_reminder_enabled")
    private val weeklyPlanningReminderHourKey = intPreferencesKey("weekly_planning_reminder_hour")
    private val weeklyPlanningReminderMinuteKey = intPreferencesKey("weekly_planning_reminder_minute")
    private val ambientGlowKey = booleanPreferencesKey("ambient_glow_enabled")
    private val showMacrosKey = booleanPreferencesKey("show_macros")
    private val customQuickAddChipsKey = stringPreferencesKey("custom_quick_add_chips")

    private val defaultCategoryOrder = IngredientCategory.entries.sortedBy { it.sortOrder }

    override val preferences: Flow<AppPreferences> = context.settingsDataStore.data.map { prefs ->
        val themeMode = prefs[themeModeKey]?.let { raw ->
            runCatching { AppThemeMode.valueOf(raw) }.getOrNull()
        } ?: AppThemeMode.SYSTEM

        val parsedOrder = prefs[categoryOrderKey]
            ?.split(",")
            ?.mapNotNull { token ->
                val trimmed = token.trim()
                IngredientCategory.entries.firstOrNull { it.name == trimmed }
            }
            ?.distinct()
            .orEmpty()
        val fullOrder = (parsedOrder + defaultCategoryOrder.filterNot { it in parsedOrder })

        val parsedQuickChips: List<QuickAddChipItem>? = prefs[customQuickAddChipsKey]?.let { raw ->
            if (raw == EMPTY_CHIPS_SENTINEL) {
                emptyList()
            } else {
                raw.split(CHIP_SEPARATOR)
                    .mapNotNull { entry ->
                        val parts = entry.split(CHIP_FIELD_SEPARATOR)
                        val name = parts.getOrNull(0)?.trim().orEmpty()
                        if (name.isEmpty()) null else QuickAddChipItem(
                            name = name,
                            emoji = parts.getOrNull(1)?.trim().orEmpty()
                        )
                    }
            }
        }

        AppPreferences(
            themeMode = themeMode,
            useDynamicColor = prefs[dynamicColorKey] ?: true,
            hidePantryItems = prefs[hidePantryKey] ?: true,
            shoppingFromTodayOnly = prefs[shoppingFromTodayKey] ?: true,
            categoryOrder = fullOrder,
            remindersEnabled = prefs[remindersEnabledKey] ?: false,
            dailyReminderHour = (prefs[reminderHourKey] ?: 16).coerceIn(0, 23),
            dailyReminderMinute = (prefs[reminderMinuteKey] ?: 30).coerceIn(0, 59),
            weeklyPlanningReminderEnabled = prefs[weeklyPlanningReminderEnabledKey] ?: false,
            weeklyPlanningReminderHour = (prefs[weeklyPlanningReminderHourKey] ?: 9).coerceIn(0, 23),
            weeklyPlanningReminderMinute = (prefs[weeklyPlanningReminderMinuteKey] ?: 30).coerceIn(0, 59),
            ambientGlowEnabled = prefs[ambientGlowKey] ?: true,
            showMacros = prefs[showMacrosKey] ?: true,
            customQuickAddChips = parsedQuickChips
        )
    }

    override suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    override suspend fun setUseDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[dynamicColorKey] = enabled
        }
    }

    override suspend fun setHidePantryItems(hide: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[hidePantryKey] = hide
        }
    }

    override suspend fun setShoppingFromTodayOnly(fromTodayOnly: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[shoppingFromTodayKey] = fromTodayOnly
        }
    }

    override suspend fun setCategoryOrder(order: List<IngredientCategory>) {
        val fullOrder = (order.distinct() + defaultCategoryOrder.filterNot { it in order })
        context.settingsDataStore.edit { prefs ->
            prefs[categoryOrderKey] = fullOrder.joinToString(",") { it.name }
        }
    }

    override suspend fun setRemindersEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[remindersEnabledKey] = enabled
        }
    }

    override suspend fun setDailyReminderTime(hour: Int, minute: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[reminderHourKey] = hour.coerceIn(0, 23)
            prefs[reminderMinuteKey] = minute.coerceIn(0, 59)
        }
    }

    override suspend fun setWeeklyPlanningReminderEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[weeklyPlanningReminderEnabledKey] = enabled
        }
    }

    override suspend fun setWeeklyPlanningReminderTime(hour: Int, minute: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[weeklyPlanningReminderHourKey] = hour.coerceIn(0, 23)
            prefs[weeklyPlanningReminderMinuteKey] = minute.coerceIn(0, 59)
        }
    }

    override suspend fun setAmbientGlowEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[ambientGlowKey] = enabled
        }
    }

    override suspend fun setShowMacros(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[showMacrosKey] = enabled
        }
    }

    override suspend fun setCustomQuickAddChips(chips: List<QuickAddChipItem>) {
        val cleaned = chips
            .mapNotNull { chip ->
                val cleanName = chip.name
                    .replace(CHIP_SEPARATOR, " ")
                    .replace(CHIP_FIELD_SEPARATOR, " ")
                    .trim()
                if (cleanName.isEmpty()) null else QuickAddChipItem(
                    name = cleanName,
                    emoji = chip.emoji
                        .replace(CHIP_SEPARATOR, "")
                        .replace(CHIP_FIELD_SEPARATOR, "")
                        .trim()
                )
            }
            .distinctBy { it.name.lowercase() }
        context.settingsDataStore.edit { prefs ->
            prefs[customQuickAddChipsKey] = if (cleaned.isEmpty()) {
                EMPTY_CHIPS_SENTINEL
            } else {
                cleaned.joinToString(CHIP_SEPARATOR) { "${it.name}$CHIP_FIELD_SEPARATOR${it.emoji}" }
            }
        }
    }

    companion object {
        private const val CHIP_SEPARATOR = "\u001E"
        private const val CHIP_FIELD_SEPARATOR = "\u001F"
        private const val EMPTY_CHIPS_SENTINEL = "__EMPTY__"
    }
}
