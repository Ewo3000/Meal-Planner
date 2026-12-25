package com.mealplanner.app

import com.mealplanner.app.data.firestore.FirestoreMappers
import com.mealplanner.app.data.firestore.FirestoreMealRepository
import com.mealplanner.app.domain.model.ChefProfile
import com.mealplanner.app.domain.model.ChefStage
import com.mealplanner.app.domain.model.ChefStatFields
import com.mealplanner.app.domain.model.ChefXpRewards
import com.mealplanner.app.domain.usecase.ChefProgressionUseCase
import com.mealplanner.app.ui.profile.resolveChefAvatarRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChefProgressionAndAvatarTest {

    private val useCase = ChefProgressionUseCase()

    @Test
    fun `calculateLevel computes 150 XP per level starting at level 1`() {
        assertEquals(1, useCase.calculateLevel(-50))
        assertEquals(1, useCase.calculateLevel(0))
        assertEquals(1, useCase.calculateLevel(149))
        assertEquals(2, useCase.calculateLevel(150))
        assertEquals(3, useCase.calculateLevel(300))
        assertEquals(21, useCase.calculateLevel(3000))
    }

    @Test
    fun `resolveStage maps all 6 evolution stages across level boundaries`() {
        assertEquals(ChefStage.STAGE_1, useCase.resolveStage(1))
        assertEquals(ChefStage.STAGE_1, useCase.resolveStage(2))
        assertEquals(ChefStage.STAGE_2, useCase.resolveStage(3))
        assertEquals(ChefStage.STAGE_2, useCase.resolveStage(5))
        assertEquals(ChefStage.STAGE_3, useCase.resolveStage(6))
        assertEquals(ChefStage.STAGE_3, useCase.resolveStage(9))
        assertEquals(ChefStage.STAGE_4, useCase.resolveStage(10))
        assertEquals(ChefStage.STAGE_4, useCase.resolveStage(14))
        assertEquals(ChefStage.STAGE_5, useCase.resolveStage(15))
        assertEquals(ChefStage.STAGE_5, useCase.resolveStage(20))
        assertEquals(ChefStage.STAGE_6, useCase.resolveStage(21))
        assertEquals(ChefStage.STAGE_6, useCase.resolveStage(42))
    }

    @Test
    fun `evaluate computes progression, nextStage, and all 8 badges including DUO_TEAM`() {
        val myProfile = ChefProfile(
            uid = "ewald",
            displayName = "Ewald",
            xp = 320, // Lvl 3 (20 / 150 XP) -> Stage 2
            mealsPlannedCount = 25,
            leftoversSavedCount = 3,
            matchesCount = 10,
            recipesCreatedCount = 15,
            shoppingItemsCheckedCount = 10,
            cookingSessionsCompletedCount = 5
        )
        val partner = ChefProfile(
            uid = "julia",
            displayName = "Julia",
            xp = 350 // Lvl 3
        )

        val snapshot = useCase.evaluate(myProfile, partner)
        assertEquals(3, snapshot.level)
        assertEquals(ChefStage.STAGE_2, snapshot.stage)
        assertEquals(20, snapshot.xpIntoCurrentLevel)
        assertEquals(130, snapshot.xpToNextLevel)
        assertEquals(ChefStage.STAGE_3, snapshot.nextStage)
        assertEquals(3, snapshot.levelsUntilNextStage)
        assertEquals(8, snapshot.badges.size)

        val byId = snapshot.badges.associateBy { it.id }
        assertTrue(byId.getValue(ChefProgressionUseCase.BADGE_MATCH_MAKER).isUnlocked)
        assertFalse(byId.getValue(ChefProgressionUseCase.BADGE_LEFTOVER_HERO).isUnlocked)
        assertEquals(3, byId.getValue(ChefProgressionUseCase.BADGE_LEFTOVER_HERO).progressCurrent)
        assertEquals(5, byId.getValue(ChefProgressionUseCase.BADGE_LEFTOVER_HERO).progressTarget)
        assertTrue(byId.getValue(ChefProgressionUseCase.BADGE_WEEK_PLANNER).isUnlocked)
        assertTrue(byId.getValue(ChefProgressionUseCase.BADGE_DUO_TEAM).isUnlocked)
        assertTrue(byId.getValue(ChefProgressionUseCase.BADGE_PANTRY_PRO).isUnlocked)
        assertTrue(byId.getValue(ChefProgressionUseCase.BADGE_KITCHEN_PRO).isUnlocked)
        assertTrue(byId.getValue(ChefProgressionUseCase.BADGE_RECIPE_COLLECTOR).isUnlocked)
        assertFalse(byId.getValue(ChefProgressionUseCase.BADGE_STAR_CHEF).isUnlocked)

        val maxSnapshot = useCase.evaluate(myProfile.copy(xp = 3000), partner)
        assertEquals(ChefStage.STAGE_6, maxSnapshot.stage)
        assertNull(maxSnapshot.nextStage)
        assertTrue(maxSnapshot.badges.first { it.id == ChefProgressionUseCase.BADGE_STAR_CHEF }.isUnlocked)
    }

    @Test
    fun `resolveChefAvatarRes maps Julia vs Ewald case-insensitively and clamps stages`() {
        assertEquals(R.drawable.avatar_julia_stage_1, resolveChefAvatarRes("Julia", null, 0))
        assertEquals(R.drawable.avatar_julia_stage_3, resolveChefAvatarRes(null, "JULIA@example.com", 3))
        assertEquals(R.drawable.avatar_julia_stage_6, resolveChefAvatarRes("julia", "x@y.de", 99))

        assertEquals(R.drawable.avatar_ewald_stage_1, resolveChefAvatarRes("Ewald", null, -2))
        assertEquals(R.drawable.avatar_ewald_stage_4, resolveChefAvatarRes(null, "ewald@example.com", 4))
        assertEquals(R.drawable.avatar_ewald_stage_6, resolveChefAvatarRes(null, null, 10))
    }

    @Test
    fun `chefProfile firestore mapper round-trip preserves all fields`() {
        val original = ChefProfile(
            uid = "u1",
            displayName = "Julia",
            email = "julia@example.com",
            xp = 450,
            mealsPlannedCount = 12,
            leftoversSavedCount = 4,
            matchesCount = 7,
            recipesCreatedCount = 3,
            shoppingItemsCheckedCount = 19,
            cookingSessionsCompletedCount = 2,
            unlockedBadgeIds = listOf("PANTRY_PRO"),
            updatedAt = 999999L
        )
        val map = FirestoreMappers.chefProfileToFirestoreMap(original)
        val parsed = FirestoreMappers.chefProfileFromFirestoreMap("u1", map)
        assertEquals(original, parsed)
    }

    @Test
    fun `computeSafeReversalDelta reverses XP and stat without going negative`() {
        val profile = ChefProfile(
            uid = "u1",
            xp = 120,
            mealsPlannedCount = 3,
            leftoversSavedCount = 2,
            matchesCount = 4,
            shoppingItemsCheckedCount = 5
        )

        // Normal shopping uncheck reversal
        val shoppingReversal = FirestoreMealRepository.computeSafeReversalDelta(
            currentProfile = profile,
            requestedXpDeduction = ChefXpRewards.SHOPPING_ITEM_CHECKED,
            statField = ChefStatFields.SHOPPING_ITEMS_CHECKED
        )
        assertEquals(-5, shoppingReversal.xpDelta)
        assertEquals(ChefStatFields.SHOPPING_ITEMS_CHECKED, shoppingReversal.statField)
        assertEquals(-1, shoppingReversal.statDelta)

        // Normal match undo reversal
        val matchReversal = FirestoreMealRepository.computeSafeReversalDelta(
            currentProfile = profile,
            requestedXpDeduction = ChefXpRewards.SWIPE_MATCH,
            statField = ChefStatFields.MATCHES
        )
        assertEquals(-20, matchReversal.xpDelta)
        assertEquals(ChefStatFields.MATCHES, matchReversal.statField)
        assertEquals(-1, matchReversal.statDelta)

        // Partial clamp when current XP < deduction and stat is already 0 (e.g. partner-planned slot)
        val lowProfile = ChefProfile(uid = "u1", xp = 10, mealsPlannedCount = 0)
        val clamped = FirestoreMealRepository.computeSafeReversalDelta(
            currentProfile = lowProfile,
            requestedXpDeduction = ChefXpRewards.MEAL_PLANNED,
            statField = ChefStatFields.MEALS_PLANNED
        )
        assertEquals(-10, clamped.xpDelta)
        assertNull(clamped.statField)
        assertEquals(0, clamped.statDelta)

        // At zero or null profile -> no further deduction (prevents double-deduction below 0)
        val zeroProfile = ChefProfile(uid = "u1", xp = 0, shoppingItemsCheckedCount = 0)
        val atZero = FirestoreMealRepository.computeSafeReversalDelta(
            currentProfile = zeroProfile,
            requestedXpDeduction = ChefXpRewards.SHOPPING_ITEM_CHECKED,
            statField = ChefStatFields.SHOPPING_ITEMS_CHECKED
        )
        assertEquals(0, atZero.xpDelta)
        assertNull(atZero.statField)
        assertEquals(0, atZero.statDelta)

        val missingProfile = FirestoreMealRepository.computeSafeReversalDelta(
            currentProfile = null,
            requestedXpDeduction = ChefXpRewards.SHOPPING_ITEM_CHECKED,
            statField = ChefStatFields.SHOPPING_ITEMS_CHECKED
        )
        assertEquals(0, missingProfile.xpDelta)
        assertNull(missingProfile.statField)
        assertEquals(0, missingProfile.statDelta)
    }

    @Test
    fun `negative Firestore counters are defensively clamped to zero in mapper and progression`() {
        val corruptedFirestoreData = mapOf<String, Any?>(
            "uid" to "u1",
            "displayName" to "Ewald",
            "xp" to -45L,
            "mealsPlannedCount" to -3L,
            "leftoversSavedCount" to -1L,
            "matchesCount" to -2L,
            "recipesCreatedCount" to -4L,
            "shoppingItemsCheckedCount" to -10L,
            "cookingSessionsCompletedCount" to -2L
        )
        val parsed = FirestoreMappers.chefProfileFromFirestoreMap("u1", corruptedFirestoreData)
        assertEquals(0, parsed.xp)
        assertEquals(0, parsed.mealsPlannedCount)
        assertEquals(0, parsed.leftoversSavedCount)
        assertEquals(0, parsed.matchesCount)
        assertEquals(0, parsed.recipesCreatedCount)
        assertEquals(0, parsed.shoppingItemsCheckedCount)
        assertEquals(0, parsed.cookingSessionsCompletedCount)

        // Even if constructed directly with negative values in memory, ChefProgressionUseCase clamps all outputs
        val negativeInMemory = ChefProfile(
            uid = "u1",
            xp = -100,
            mealsPlannedCount = -5,
            leftoversSavedCount = -2,
            matchesCount = -3,
            recipesCreatedCount = -1,
            shoppingItemsCheckedCount = -8,
            cookingSessionsCompletedCount = -4
        )
        val snapshot = useCase.evaluate(negativeInMemory, partnerProfile = negativeInMemory.copy(uid = "u2"))
        assertEquals(1, snapshot.level)
        assertEquals(ChefStage.STAGE_1, snapshot.stage)
        assertEquals(0, snapshot.xpIntoCurrentLevel)
        assertEquals(0f, snapshot.levelProgress, 0.0001f)
        assertTrue(snapshot.badges.all { it.progressCurrent >= 0 })
    }
}
