package com.mealplanner.app.domain.usecase

import com.mealplanner.app.domain.model.ChefBadge
import com.mealplanner.app.domain.model.ChefProfile
import com.mealplanner.app.domain.model.ChefProgressionSnapshot
import com.mealplanner.app.domain.model.ChefStage

class ChefProgressionUseCase {

    fun calculateLevel(xp: Int): Int {
        val safeXp = xp.coerceAtLeast(0)
        return 1 + (safeXp / XP_PER_LEVEL)
    }

    fun resolveStage(level: Int): ChefStage {
        val safeLevel = level.coerceAtLeast(1)
        return when {
            safeLevel <= 2 -> ChefStage.STAGE_1
            safeLevel <= 5 -> ChefStage.STAGE_2
            safeLevel <= 9 -> ChefStage.STAGE_3
            safeLevel <= 14 -> ChefStage.STAGE_4
            safeLevel <= 20 -> ChefStage.STAGE_5
            else -> ChefStage.STAGE_6
        }
    }

    fun evaluate(
        profile: ChefProfile,
        partnerProfile: ChefProfile? = null
    ): ChefProgressionSnapshot {
        val safeXp = profile.xp.coerceAtLeast(0)
        val level = calculateLevel(safeXp)
        val stage = resolveStage(level)
        val xpIntoCurrentLevel = safeXp % XP_PER_LEVEL
        val xpToNextLevel = XP_PER_LEVEL - xpIntoCurrentLevel
        val levelProgress = (xpIntoCurrentLevel.toFloat() / XP_PER_LEVEL.toFloat()).coerceIn(0f, 1f)

        val nextStage = ChefStage.entries.firstOrNull { it.stageNumber == stage.stageNumber + 1 }
        val levelsUntilNextStage = nextStage?.let { (it.minLevel - level).coerceAtLeast(0) }

        val partnerLevel = partnerProfile?.let { calculateLevel(it.xp.coerceAtLeast(0)) } ?: 0
        val duoProgress = if (partnerProfile != null) minOf(level, partnerLevel).coerceAtLeast(0) else 0
        val duoUnlocked = (partnerProfile != null && level >= 3 && partnerLevel >= 3) ||
            BADGE_DUO_TEAM in profile.unlockedBadgeIds

        val badges = listOf(
            buildBadge(
                id = BADGE_MATCH_MAKER,
                title = "Match-Maker",
                description = "10 gemeinsame Matches",
                rawCurrent = profile.matchesCount,
                target = 10,
                persistedUnlocked = profile.unlockedBadgeIds
            ),
            buildBadge(
                id = BADGE_LEFTOVER_HERO,
                title = "Reste-Held",
                description = "5 Reste-Slots eingeplant",
                rawCurrent = profile.leftoversSavedCount,
                target = 5,
                persistedUnlocked = profile.unlockedBadgeIds
            ),
            buildBadge(
                id = BADGE_WEEK_PLANNER,
                title = "Wochenplaner",
                description = "25 geplante Mahlzeiten",
                rawCurrent = profile.mealsPlannedCount,
                target = 25,
                persistedUnlocked = profile.unlockedBadgeIds
            ),
            ChefBadge(
                id = BADGE_DUO_TEAM,
                title = "Duo-Team",
                description = "Beide Partner mind. Lvl 3",
                progressCurrent = duoProgress.coerceIn(0, 3),
                progressTarget = 3,
                isUnlocked = duoUnlocked
            ),
            buildBadge(
                id = BADGE_PANTRY_PRO,
                title = "Vorrats-Profi",
                description = "10 Vorrats-/Einkaufs-Abgleiche",
                rawCurrent = profile.shoppingItemsCheckedCount,
                target = 10,
                persistedUnlocked = profile.unlockedBadgeIds
            ),
            buildBadge(
                id = BADGE_KITCHEN_PRO,
                title = "Koch-Profi",
                description = "5 abgeschlossene Kochmodus-Sessions",
                rawCurrent = profile.cookingSessionsCompletedCount,
                target = 5,
                persistedUnlocked = profile.unlockedBadgeIds
            ),
            buildBadge(
                id = BADGE_RECIPE_COLLECTOR,
                title = "Rezept-Sammler",
                description = "15 erstellte Rezepte",
                rawCurrent = profile.recipesCreatedCount,
                target = 15,
                persistedUnlocked = profile.unlockedBadgeIds
            ),
            buildBadge(
                id = BADGE_STAR_CHEF,
                title = "Sternekoch",
                description = "Level 21 erreichen",
                rawCurrent = level,
                target = 21,
                persistedUnlocked = profile.unlockedBadgeIds
            )
        )

        return ChefProgressionSnapshot(
            level = level,
            stage = stage,
            xpIntoCurrentLevel = xpIntoCurrentLevel,
            xpPerLevel = XP_PER_LEVEL,
            xpToNextLevel = xpToNextLevel,
            levelProgress = levelProgress,
            nextStage = nextStage,
            levelsUntilNextStage = levelsUntilNextStage,
            badges = badges
        )
    }

    private fun buildBadge(
        id: String,
        title: String,
        description: String,
        rawCurrent: Int,
        target: Int,
        persistedUnlocked: List<String>
    ): ChefBadge {
        val safeCurrent = rawCurrent.coerceAtLeast(0)
        val clamped = safeCurrent.coerceIn(0, target)
        return ChefBadge(
            id = id,
            title = title,
            description = description,
            progressCurrent = clamped,
            progressTarget = target,
            isUnlocked = safeCurrent >= target || id in persistedUnlocked
        )
    }

    companion object {
        const val XP_PER_LEVEL = 150

        const val BADGE_MATCH_MAKER = "MATCH_MAKER"
        const val BADGE_LEFTOVER_HERO = "LEFTOVER_HERO"
        const val BADGE_WEEK_PLANNER = "WEEK_PLANNER"
        const val BADGE_DUO_TEAM = "DUO_TEAM"
        const val BADGE_PANTRY_PRO = "PANTRY_PRO"
        const val BADGE_KITCHEN_PRO = "KITCHEN_PRO"
        const val BADGE_RECIPE_COLLECTOR = "RECIPE_COLLECTOR"
        const val BADGE_STAR_CHEF = "STAR_CHEF"
    }
}
