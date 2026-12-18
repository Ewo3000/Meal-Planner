package com.mealplanner.app.ui.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mealplanner.app.data.local.LocalMealCache
import com.mealplanner.app.di.AppContainer
import com.mealplanner.app.domain.model.AuthUser
import com.mealplanner.app.domain.model.SyncAccessStatus
import com.mealplanner.app.domain.repository.AuthRepository
import com.mealplanner.app.domain.repository.GoogleSignInResult
import com.mealplanner.app.domain.repository.MealRepository
import com.mealplanner.app.widget.WidgetUpdateScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AuthGateUiState {
    data object Loading : AuthGateUiState
    data class SignedOut(
        val isSigningIn: Boolean = false,
        val errorMessage: String? = null
    ) : AuthGateUiState

    data class AccessDenied(
        val user: AuthUser,
        val message: String
    ) : AuthGateUiState

    data class Authenticated(val user: AuthUser) : AuthGateUiState
}

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val mealRepository: MealRepository,
    private val localMealCache: LocalMealCache
) : ViewModel() {

    private val isSigningIn = MutableStateFlow(false)
    private val authErrorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AuthGateUiState> = combine(
        authRepository.currentUser,
        mealRepository.syncStatus,
        isSigningIn,
        authErrorMessage
    ) { user, syncStatus, signingIn, errorMsg ->
        when {
            user == null -> AuthGateUiState.SignedOut(
                isSigningIn = signingIn,
                errorMessage = errorMsg
            )
            syncStatus.accessStatus == SyncAccessStatus.PERMISSION_DENIED -> AuthGateUiState.AccessDenied(
                user = user,
                message = syncStatus.errorMessage
                    ?: "Dieses Google-Konto ist in den Firestore-Sicherheitsregeln nicht freigeschaltet."
            )
            else -> AuthGateUiState.Authenticated(user = user)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = authRepository.getCurrentUserSnapshot()?.let {
            AuthGateUiState.Authenticated(it)
        } ?: AuthGateUiState.Loading
    )

    fun signInWithGoogle(activityContext: Context) {
        if (isSigningIn.value) return
        isSigningIn.value = true
        authErrorMessage.value = null

        viewModelScope.launch {
            when (val result = authRepository.signInWithGoogle(activityContext)) {
                is GoogleSignInResult.Success -> {
                    mealRepository.retrySync()
                }
                is GoogleSignInResult.Cancelled -> {
                    // User dismissed the Google sheet cleanly
                }
                is GoogleSignInResult.Error -> {
                    authErrorMessage.value = result.message
                }
            }
            isSigningIn.value = false
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            authErrorMessage.value = null
            authRepository.signOut(context)
            localMealCache.clearCache()
            WidgetUpdateScheduler.updateAllWidgets(context)
        }
    }

    fun retryAccess() {
        mealRepository.retrySync()
    }

    fun clearError() {
        authErrorMessage.value = null
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AuthViewModel(
                        authRepository = container.authRepository,
                        mealRepository = container.mealRepository,
                        localMealCache = container.localMealCache
                    ) as T
                }
            }
    }
}
