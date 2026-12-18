package com.mealplanner.app.domain.model

data class ChefProfile(
    val uid: String,
    val displayName: String = "",
    val email: String = "",
    val xp: Int = 0,
    val mealsPlannedCount: Int = 0,
    val leftoversSavedCount: Int = 0,
    val matchesCount: Int = 0,
    val recipesCreatedCount: Int = 0,
    val shoppingItemsCheckedCount: Int = 0,
    val cookingSessionsCompletedCount: Int = 0,
    val unlockedBadgeIds: List<String> = emptyList(),
    val updatedAt: Long = 0L
)

object ChefStatFields {
    const val MEALS_PLANNED = "mealsPlannedCount"
    const val LEFTOVERS_SAVED = "leftoversSavedCount"
    const val MATCHES = "matchesCount"
    const val RECIPES_CREATED = "recipesCreatedCount"
    const val SHOPPING_ITEMS_CHECKED = "shoppingItemsCheckedCount"
    const val COOKING_SESSIONS_COMPLETED = "cookingSessionsCompletedCount"
}

object ChefXpRewards {
    const val MEAL_PLANNED = 15
    const val LEFTOVER_PLANNED = 25
    const val SWIPE_MATCH = 20
    const val RECIPE_CREATED = 30
    const val COOKING_SESSION_COMPLETED = 25
    const val SHOPPING_ITEM_CHECKED = 5
}

enum class ChefStage(
    val stageNumber: Int,
    val minLevel: Int,
    val maxLevel: Int?,
    val title: String
) {
    STAGE_1(1, 1, 2, "Küchentalent"),
    STAGE_2(2, 3, 5, "Pfannen-Profi"),
    STAGE_3(3, 6, 9, "Meal-Prep-Meister"),
    STAGE_4(4, 10, 14, "Sous-Chef"),
    STAGE_5(5, 15, 20, "Küchenchef"),
    STAGE_6(6, 21, null, "Sternekoch");

    companion object {
        fun fromStageNumber(stage: Int): ChefStage {
            val clamped = stage.coerceIn(1, 6)
            return entries.first { it.stageNumber == clamped }
        }
    }
}

data class ChefBadge(
    val id: String,
    val title: String,
    val description: String,
    val progressCurrent: Int,
    val progressTarget: Int,
    val isUnlocked: Boolean
)

data class ChefProgressionSnapshot(
    val level: Int,
    val stage: ChefStage,
    val xpIntoCurrentLevel: Int,
    val xpPerLevel: Int,
    val xpToNextLevel: Int,
    val levelProgress: Float,
    val nextStage: ChefStage?,
    val levelsUntilNextStage: Int?,
    val badges: List<ChefBadge>
)
