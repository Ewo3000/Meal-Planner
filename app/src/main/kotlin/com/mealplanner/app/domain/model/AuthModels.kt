package com.mealplanner.app.domain.model

data class AuthUser(
    val uid: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?
) {
    fun initials(): String {
        val source = displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: email?.substringBefore('@')?.trim()?.takeIf { it.isNotEmpty() }
            ?: return "?"
        val parts = source.split(Regex("[\\s._-]+")).filter { it.isNotEmpty() }
        return when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 && parts[0].length >= 2 -> parts[0].take(2).uppercase()
            else -> parts[0].take(1).uppercase()
        }
    }
}

enum class SyncAccessStatus {
    ACTIVE,
    PERMISSION_DENIED,
    ERROR
}

data class SyncStatus(
    val accessStatus: SyncAccessStatus = SyncAccessStatus.ACTIVE,
    val errorMessage: String? = null
)
