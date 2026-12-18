package com.mealplanner.app.domain.model

data class HouseholdSyncState(
    val householdId: String = "shared_household",
    val firestorePath: String = "households/shared_household",
    val modeLabel: String = "Cloud Firestore Echtzeit-Sync (Offline-Cache aktiv)",
    val currentUser: AuthUser? = null,
    val syncStatus: SyncStatus = SyncStatus()
)
