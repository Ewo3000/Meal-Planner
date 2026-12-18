package com.mealplanner.app.domain.repository

import android.content.Context
import com.mealplanner.app.domain.model.AuthUser
import kotlinx.coroutines.flow.Flow

sealed interface GoogleSignInResult {
    data class Success(val user: AuthUser) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data class Error(val message: String) : GoogleSignInResult
}

interface AuthRepository {
    val currentUser: Flow<AuthUser?>
    fun getCurrentUserSnapshot(): AuthUser?
    suspend fun signInWithGoogle(activityContext: Context): GoogleSignInResult
    suspend fun signOut(context: Context)
}
