package com.mealplanner.app

import com.mealplanner.app.data.firestore.FirestoreMappers
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.SwipeSession
import com.mealplanner.app.domain.model.SwipeVote
import com.mealplanner.app.domain.usecase.MatchDeckUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MatchDeckUseCaseTest {

    private val useCase = MatchDeckUseCase()

    private fun sampleDish(
        id: String,
        name: String = id,
        tags: List<String> = emptyList(),
        lastEatenDate: LocalDate? = null,
        imageBase64: String? = null
    ) = Dish(
        id = id,
        name = name,
        ingredients = emptyList(),
        tags = tags,
        lastEatenDate = lastEatenDate,
        imageBase64 = imageBase64
    )

    @Test
    fun `matches require at least two distinct uids with LIKE`() {
        val dishes = listOf(
            sampleDish("d1", "Pasta"),
            sampleDish("d2", "Curry"),
            sampleDish("d3", "Salat")
        )
        val session = SwipeSession(
            sessionId = "s1",
            votes = mapOf(
                "u1" to mapOf("d1" to SwipeVote.LIKE, "d2" to SwipeVote.LIKE, "d3" to SwipeVote.LIKE),
                "u2" to mapOf("d1" to SwipeVote.LIKE, "d2" to SwipeVote.PASS)
            )
        )

        val result = useCase(
            dishes = dishes,
            dayPlans = emptyMap(),
            swipeSession = session,
            currentUserId = "u1"
        )

        assertEquals(listOf("d1"), result.matchedDishes.map { it.id })
        assertEquals(listOf("d3"), result.waitingForPartnerDishes.map { it.id })
    }

    @Test
    fun `swipeDeck hides already voted dishes and prioritizes partner likes`() {
        val today = LocalDate.of(2026, 12, 1)
        val dishes = listOf(
            sampleDish("voted-like", "Voted Like"),
            sampleDish("voted-pass", "Voted Pass"),
            sampleDish("recent", "Recent", lastEatenDate = today.minusDays(1)),
            sampleDish("never-eaten", "Never Eaten", lastEatenDate = null),
            sampleDish("partner-liked", "Partner Liked", lastEatenDate = today)
        )
        val session = SwipeSession(
            sessionId = "s1",
            votes = mapOf(
                "u1" to mapOf("voted-like" to SwipeVote.LIKE, "voted-pass" to SwipeVote.PASS),
                "u2" to mapOf("partner-liked" to SwipeVote.LIKE)
            )
        )

        val result = useCase(
            dishes = dishes,
            dayPlans = emptyMap(),
            swipeSession = session,
            currentUserId = "u1",
            today = today
        )

        assertEquals(
            listOf("partner-liked", "never-eaten", "recent"),
            result.swipeDeck.map { it.id }
        )
        assertTrue(useCase.isPartnerLiked(session, "partner-liked", "u1"))
        assertFalse(useCase.isPartnerLiked(session, "never-eaten", "u1"))
    }

    @Test
    fun `tag filter and hideScheduledDishes filter swipeDeck accurately`() {
        val today = LocalDate.of(2026, 12, 1) // Tuesday
        val dishes = listOf(
            sampleDish("d1", "Schnell & Geplant", tags = listOf("Schnell")),
            sampleDish("d2", "Schnell & Frei", tags = listOf("Schnell")),
            sampleDish("d3", "Wochenende", tags = listOf("Wochenende"))
        )
        val dayPlans = mapOf(
            today.plusDays(1) to DayPlan(
                date = today.plusDays(1),
                slots = mapOf(MealSlotType.DINNER to MealSlot(dishId = "d1"))
            )
        )

        val result = useCase(
            dishes = dishes,
            dayPlans = dayPlans,
            swipeSession = SwipeSession(),
            currentUserId = "u1",
            selectedTag = "Schnell",
            hideScheduledDishes = true,
            today = today
        )

        assertEquals(listOf("d2"), result.swipeDeck.map { it.id })
    }

    @Test
    fun `swipeDeck places dishes with photo before photo-less dishes while preserving group order`() {
        val today = LocalDate.of(2026, 12, 1)
        val dishes = listOf(
            sampleDish("no-photo-partner", "Partner ohne Foto", lastEatenDate = today, imageBase64 = null),
            sampleDish("no-photo-never", "Nie gegessen ohne Foto", lastEatenDate = null, imageBase64 = "   "),
            sampleDish("photo-recent", "Foto kürzlich", lastEatenDate = today.minusDays(1), imageBase64 = "img1"),
            sampleDish("photo-never", "Foto nie gegessen", lastEatenDate = null, imageBase64 = "img2"),
            sampleDish("photo-partner", "Partner mit Foto", lastEatenDate = today, imageBase64 = "img3")
        )
        val session = SwipeSession(
            sessionId = "s1",
            votes = mapOf(
                "u2" to mapOf(
                    "no-photo-partner" to SwipeVote.LIKE,
                    "photo-partner" to SwipeVote.LIKE
                )
            )
        )

        val result = useCase(
            dishes = dishes,
            dayPlans = emptyMap(),
            swipeSession = session,
            currentUserId = "u1",
            today = today
        )

        assertEquals(
            listOf(
                "photo-partner",
                "photo-never",
                "photo-recent",
                "no-photo-partner",
                "no-photo-never"
            ),
            result.swipeDeck.map { it.id }
        )
    }

    @Test
    fun `swipeSession firestore round-trip preserves votes and initials`() {
        val original = SwipeSession(
            sessionId = "session-42",
            startedAt = 1000L,
            votes = mapOf(
                "u1" to mapOf("d1" to SwipeVote.LIKE, "d2" to SwipeVote.PASS),
                "u2" to mapOf("d1" to SwipeVote.LIKE)
            ),
            updatedAt = 2000L,
            updatedBy = "u1@example.com",
            participantInitials = mapOf("u1" to "AB", "u2" to "CD")
        )

        val map = FirestoreMappers.swipeSessionToFirestoreMap(original)
        val parsed = FirestoreMappers.swipeSessionFromFirestoreMap(map)

        assertEquals(original, parsed)
    }
}
