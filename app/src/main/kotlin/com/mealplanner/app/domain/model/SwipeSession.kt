package com.mealplanner.app.domain.model

import androidx.annotation.Keep

@Keep
enum class SwipeVote {
    LIKE,
    PASS
}

@Keep
data class SwipeSession(
    val sessionId: String = "",
    val startedAt: Long = 0L,
    val votes: Map<String, Map<String, SwipeVote>> = emptyMap(),
    val updatedAt: Long = 0L,
    val updatedBy: String = "",
    val participantInitials: Map<String, String> = emptyMap()
)
