package com.mealplanner.app

import com.mealplanner.app.data.media.DishImageProcessor
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.ui.common.commitPendingDishInputs
import com.mealplanner.app.ui.cooking.computeTimerRemainingSeconds
import com.mealplanner.app.ui.cooking.createRunningCookingTimer
import com.mealplanner.app.ui.cooking.reconcileActiveTimers
import com.mealplanner.app.ui.cooking.resetCookingTimer
import com.mealplanner.app.ui.cooking.toggleCookingTimerRunning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class EditorTimerCameraHardeningTest {

    @Test
    fun `auto-commit merges unconfirmed smart-paste ingredient and custom tag without duplicates`() {
        val existingIngredients = listOf(IngredientItem(name = "Spaghetti", amount = "500", unit = "g"))
        val existingTags = setOf("Pasta", "Schnell")

        val (committedIngredients, committedTags) = commitPendingDishInputs(
            ingredients = existingIngredients,
            selectedTags = existingTags,
            ingredientInput = "250 g Kirschtomaten",
            amountInput = "",
            unitInput = "",
            isBasicInput = false,
            customTagInput = "  Sommer  "
        )

        assertEquals(2, committedIngredients.size)
        assertEquals("Kirschtomaten", committedIngredients[1].name)
        assertEquals("250", committedIngredients[1].amount)
        assertEquals("g", committedIngredients[1].unit)
        assertEquals(listOf("Pasta", "Schnell", "Sommer"), committedTags)

        // Case-insensitive duplicate tag must not be added twice
        val (_, dedupedTags) = commitPendingDishInputs(
            ingredients = existingIngredients,
            selectedTags = existingTags,
            ingredientInput = "",
            amountInput = "",
            unitInput = "",
            isBasicInput = false,
            customTagInput = "schnell"
        )
        assertEquals(listOf("Pasta", "Schnell"), dedupedTags)
    }

    @Test
    fun `auto-commit preserves explicit amount, unit, and basic flag on pending ingredient`() {
        val (committedIngredients, committedTags) = commitPendingDishInputs(
            ingredients = emptyList(),
            selectedTags = emptySet(),
            ingredientInput = "Olivenöl",
            amountInput = "2",
            unitInput = "EL",
            isBasicInput = true,
            customTagInput = "Mediterran"
        )

        assertEquals(1, committedIngredients.size)
        assertEquals("Olivenöl", committedIngredients[0].name)
        assertEquals("2", committedIngredients[0].amount)
        assertEquals("EL", committedIngredients[0].unit)
        assertTrue(committedIngredients[0].isBasic)
        assertEquals(listOf("Mediterran"), committedTags)
    }

    @Test
    fun `wall-clock cooking timer survives 10 minute background freeze, expiry, and pause-resume`() {
        val t0 = 1_700_000_000_000L
        val timer = createRunningCookingTimer(
            id = 1L,
            label = "15 Min.",
            totalSeconds = 15 * 60,
            nowMillis = t0
        )
        assertEquals(900, timer.remainingSeconds)
        assertEquals(t0 + 900_000L, timer.endEpochMillis)

        // 10 minutes pass while app is frozen in background
        val after10Min = t0 + 10 * 60 * 1_000L
        val (reconciledAfter10Min, finished10) = reconcileActiveTimers(listOf(timer), after10Min)
        assertFalse(finished10)
        assertEquals(300, reconciledAfter10Min[0].remainingSeconds)
        assertTrue(reconciledAfter10Min[0].isRunning)

        // Pause at 5:00 remaining, wait 5 minutes, then resume -> must still have 300s
        val paused = toggleCookingTimerRunning(reconciledAfter10Min[0], after10Min)
        assertFalse(paused.isRunning)
        assertNull(paused.endEpochMillis)
        assertEquals(300, paused.remainingSeconds)

        val after5MinPause = after10Min + 5 * 60 * 1_000L
        val (stillPaused, finishedWhilePaused) = reconcileActiveTimers(listOf(paused), after5MinPause)
        assertFalse(finishedWhilePaused)
        assertEquals(300, stillPaused[0].remainingSeconds)

        val resumed = toggleCookingTimerRunning(stillPaused[0], after5MinPause)
        assertTrue(resumed.isRunning)
        assertEquals(300, resumed.remainingSeconds)
        assertEquals(after5MinPause + 300_000L, resumed.endEpochMillis)

        // App frozen for another 10 minutes (5 min past expiry) -> clamps cleanly to 0, never negative
        val pastExpiry = after5MinPause + 10 * 60 * 1_000L
        assertEquals(
            0,
            computeTimerRemainingSeconds(
                endEpochMillis = resumed.endEpochMillis,
                pausedRemainingSeconds = resumed.remainingSeconds,
                isRunning = true,
                nowMillis = pastExpiry
            )
        )
        val (expiredList, finishedNow) = reconcileActiveTimers(listOf(resumed), pastExpiry)
        assertTrue(finishedNow)
        assertEquals(0, expiredList[0].remainingSeconds)
        assertFalse(expiredList[0].isRunning)
        assertNull(expiredList[0].endEpochMillis)

        // Reset restores total duration cleanly
        val reset = resetCookingTimer(expiredList[0])
        assertEquals(900, reset.remainingSeconds)
        assertFalse(reset.isRunning)
        assertNull(reset.endEpochMillis)
    }

    @Test
    fun `camera cache cleanup deletes files older than 1 hour and preserves fresh files`() {
        val tempDir = Files.createTempDirectory("mealplanner_camera_test").toFile()
        try {
            val now = 1_700_000_000_000L
            val oneHour = DishImageProcessor.DEFAULT_CAMERA_CLEANUP_MAX_AGE_MILLIS

            val oldJpg = File(tempDir, "dish_old.jpg").apply {
                writeText("old-jpg")
                setLastModified(now - oneHour - 60_000L) // 61 min old
            }
            val oldDraft = File(tempDir, "draft_old.b64").apply {
                writeText("old-draft")
                setLastModified(now - 3 * oneHour) // 3 h old
            }
            val freshPhoto = File(tempDir, "dish_fresh.jpg").apply {
                writeText("fresh-jpg")
                setLastModified(now - 30_000L) // 30 s old (e.g. during camera Process Death)
            }
            val recentDraft = File(tempDir, "draft_recent.b64").apply {
                writeText("recent-draft")
                setLastModified(now - 10 * 60 * 1_000L) // 10 min old
            }

            val deletedCount = DishImageProcessor.cleanupOldCameraFilesInDir(
                cameraDir = tempDir,
                maxAgeMillis = oneHour,
                nowMillis = now
            )

            assertEquals(2, deletedCount)
            assertFalse(oldJpg.exists())
            assertFalse(oldDraft.exists())
            assertTrue(freshPhoto.exists())
            assertTrue(recentDraft.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
