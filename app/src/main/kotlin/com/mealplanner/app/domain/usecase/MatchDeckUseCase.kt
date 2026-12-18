package com.mealplanner.app.domain.usecase

import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.SwipeSession
import com.mealplanner.app.domain.model.SwipeVote
import com.mealplanner.app.domain.model.startOfWeekMonday
import java.time.LocalDate
import java.util.Locale

data class MatchDeckResult(
    val matchedDishes: List<Dish>,
    val waitingForPartnerDishes: List<Dish>,
    val swipeDeck: List<Dish>
)

class MatchDeckUseCase {

    operator fun invoke(
        dishes: List<Dish>,
        dayPlans: Map<LocalDate, DayPlan>,
        swipeSession: SwipeSession,
        currentUserId: String?,
        selectedTag: String? = null,
        hideScheduledDishes: Boolean = false,
        today: LocalDate = LocalDate.now()
    ): MatchDeckResult {
        val dishComparator = compareBy<Dish>(
            { it.lastEatenDate != null },
            { it.lastEatenDate ?: LocalDate.MIN },
            { it.name.lowercase(Locale.GERMAN) }
        )

        val matchedDishes = dishes
            .filter { dish ->
                val likeCount = swipeSession.votes.count { (_, votes) ->
                    votes[dish.id] == SwipeVote.LIKE
                }
                likeCount >= 2
            }
            .sortedWith(dishComparator)

        val myVotes = if (currentUserId != null) {
            swipeSession.votes[currentUserId].orEmpty()
        } else {
            emptyMap()
        }

        val waitingForPartnerDishes = if (currentUserId == null) {
            emptyList()
        } else {
            dishes
                .filter { dish ->
                    val myVote = myVotes[dish.id]
                    val partnerHasVoted = swipeSession.votes.any { (uid, votes) ->
                        uid != currentUserId && votes.containsKey(dish.id)
                    }
                    myVote == SwipeVote.LIKE && !partnerHasVoted
                }
                .sortedWith(dishComparator)
        }

        val scheduledDishIds = if (hideScheduledDishes) {
            val currentWeekStart = today.startOfWeekMonday()
            val windowEnd = currentWeekStart.plusDays(13)
            dayPlans.values
                .asSequence()
                .filter { plan -> !plan.date.isBefore(currentWeekStart) && !plan.date.isAfter(windowEnd) }
                .flatMap { plan -> plan.slots.values.asSequence() }
                .map { slot -> slot.dishId }
                .toSet()
        } else {
            emptySet()
        }

        val unvotedDishes = dishes.filter { dish ->
            if (myVotes.containsKey(dish.id)) return@filter false
            if (!selectedTag.isNullOrBlank()) {
                val hasTag = dish.tags.any { it.equals(selectedTag, ignoreCase = true) }
                if (!hasTag) return@filter false
            }
            if (hideScheduledDishes && dish.id in scheduledDishIds) return@filter false
            true
        }

        val (partnerLiked, others) = unvotedDishes.partition { dish ->
            isPartnerLiked(swipeSession, dish.id, currentUserId)
        }

        val orderedDeck = partnerLiked.sortedWith(dishComparator) + others.sortedWith(dishComparator)
        val (withPhoto, withoutPhoto) = orderedDeck.partition { !it.imageBase64.isNullOrBlank() }
        val swipeDeck = withPhoto + withoutPhoto

        return MatchDeckResult(
            matchedDishes = matchedDishes,
            waitingForPartnerDishes = waitingForPartnerDishes,
            swipeDeck = swipeDeck
        )
    }

    fun isPartnerLiked(
        swipeSession: SwipeSession,
        dishId: String,
        currentUserId: String?
    ): Boolean {
        if (currentUserId == null) return false
        return swipeSession.votes.any { (uid, votes) ->
            uid != currentUserId && votes[dishId] == SwipeVote.LIKE
        }
    }
}
