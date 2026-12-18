package com.mealplanner.app.domain.model

enum class AppThemeMode(
    val labelDe: String,
    val descriptionDe: String
) {
    SYSTEM("Systemstandard", "Folgt den Android-Systemeinstellungen"),
    LIGHT("Hell", "Helles Material You Design"),
    DARK_OLED("Dunkel (OLED)", "Echtes OLED-Schwarz & Tiefgrau für Pixel")
}

data class AppPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true,
    val hidePantryItems: Boolean = true,
    val shoppingFromTodayOnly: Boolean = true,
    val categoryOrder: List<IngredientCategory> = IngredientCategory.entries.sortedBy { it.sortOrder },
    val remindersEnabled: Boolean = false,
    val dailyReminderHour: Int = 16,
    val dailyReminderMinute: Int = 30,
    val weeklyPlanningReminderEnabled: Boolean = false,
    val weeklyPlanningReminderHour: Int = 9,
    val weeklyPlanningReminderMinute: Int = 30,
    val ambientGlowEnabled: Boolean = true,
    val showMacros: Boolean = true,
    val customQuickAddChips: List<QuickAddChipItem>? = null
)

data class QuickAddChipItem(
    val name: String,
    val emoji: String = ""
)
