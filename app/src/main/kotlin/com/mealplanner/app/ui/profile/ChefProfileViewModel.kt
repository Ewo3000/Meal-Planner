package com.mealplanner.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mealplanner.app.di.AppContainer
import com.mealplanner.app.domain.model.ChefProfile
import com.mealplanner.app.domain.model.ChefProgressionSnapshot
import com.mealplanner.app.domain.model.ChefStage
import com.mealplanner.app.domain.repository.AuthRepository
import com.mealplanner.app.domain.repository.MealRepository
import com.mealplanner.app.domain.usecase.CalculateDuoStreakUseCase
import com.mealplanner.app.domain.usecase.ChefProgressionUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface ChefRewardEvent {
    data class XpGained(val delta: Int) : ChefRewardEvent
    data class LevelUp(
        val oldLevel: Int,
        val newLevel: Int,
        val oldStage: ChefStage,
        val newStage: ChefStage,
        val rankTitle: String
    ) : ChefRewardEvent
}

data class ChefProfileUiState(
    val myProfile: ChefProfile = ChefProfile(uid = ""),
    val partnerProfile: ChefProfile? = null,
    val progression: ChefProgressionSnapshot,
    val duoWeekStreak: Int = 0,
    val sharedMatchesCount: Int = 0,
    val sharedCookedCount: Int = 0
)

class ChefProfileViewModel(
    private val authRepository: AuthRepository,
    private val mealRepository: MealRepository,
    val progressionUseCase: ChefProgressionUseCase,
    private val calculateDuoStreakUseCase: CalculateDuoStreakUseCase = CalculateDuoStreakUseCase()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ChefProfileUiState(
            progression = progressionUseCase.evaluate(ChefProfile(uid = ""))
        )
    )
    val uiState: StateFlow<ChefProfileUiState> = _uiState.asStateFlow()

    private val _rewardEvents = Channel<ChefRewardEvent>(Channel.BUFFERED)
    val rewardEvents: Flow<ChefRewardEvent> = _rewardEvents.receiveAsFlow()

    private var lastUid: String? = null
    private var previousXp: Int? = null
    private var previousLevel: Int? = null
    private var previousStage: ChefStage? = null

    init {
        viewModelScope.launch {
            combine(
                authRepository.currentUser,
                mealRepository.chefProfiles,
                mealRepository.dayPlans
            ) { user, profiles, dayPlans -> Triple(user, profiles, dayPlans) }
                .collect { (user, profiles, dayPlans) ->
                    val uid = user?.uid
                    if (uid != lastUid) {
                        lastUid = uid
                        previousXp = null
                        previousLevel = null
                        previousStage = null
                    }

                    val persisted = uid?.let { id -> profiles.firstOrNull { it.uid == id } }
                    val myProfile = persisted ?: ChefProfile(
                        uid = uid.orEmpty(),
                        displayName = user?.displayName.orEmpty(),
                        email = user?.email.orEmpty()
                    )
                    val partnerProfile = uid?.let { id -> profiles.firstOrNull { it.uid != id } }
                    val progression = progressionUseCase.evaluate(myProfile, partnerProfile)
                    val duoWeekStreak = calculateDuoStreakUseCase(dayPlans)
                    val sharedMatchesCount = myProfile.matchesCount + (partnerProfile?.matchesCount ?: 0)
                    val sharedCookedCount = myProfile.cookingSessionsCompletedCount +
                        (partnerProfile?.cookingSessionsCompletedCount ?: 0)

                    _uiState.value = ChefProfileUiState(
                        myProfile = myProfile,
                        partnerProfile = partnerProfile,
                        progression = progression,
                        duoWeekStreak = duoWeekStreak,
                        sharedMatchesCount = sharedMatchesCount,
                        sharedCookedCount = sharedCookedCount
                    )

                    if (persisted != null) {
                        val prevXp = previousXp
                        val prevLevel = previousLevel
                        val prevStage = previousStage
                        if (prevXp != null && prevLevel != null && prevStage != null) {
                            if (persisted.xp > prevXp) {
                                _rewardEvents.trySend(
                                    ChefRewardEvent.XpGained(delta = persisted.xp - prevXp)
                                )
                            }
                            if (progression.level > prevLevel) {
                                _rewardEvents.trySend(
                                    ChefRewardEvent.LevelUp(
                                        oldLevel = prevLevel,
                                        newLevel = progression.level,
                                        oldStage = prevStage,
                                        newStage = progression.stage,
                                        rankTitle = progression.stage.title
                                    )
                                )
                            }
                        }
                        previousXp = persisted.xp
                        previousLevel = progression.level
                        previousStage = progression.stage
                    }
                }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ChefProfileViewModel(
                        authRepository = container.authRepository,
                        mealRepository = container.mealRepository,
                        progressionUseCase = container.chefProgressionUseCase,
                        calculateDuoStreakUseCase = container.calculateDuoStreakUseCase
                    ) as T
                }
            }
    }
}
