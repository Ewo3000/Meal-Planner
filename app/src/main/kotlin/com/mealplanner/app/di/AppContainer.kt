package com.mealplanner.app.di

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestore
import com.mealplanner.app.data.auth.FirebaseAuthRepository
import com.mealplanner.app.data.firestore.FirestoreMealRepository
import com.mealplanner.app.data.local.LocalMealCache
import com.mealplanner.app.data.media.FridgeAiRecipeSuggester
import com.mealplanner.app.data.settings.DataStoreSettingsRepository
import com.mealplanner.app.data.update.AppUpdateManager
import com.mealplanner.app.domain.model.startOfWeekMonday
import com.mealplanner.app.domain.repository.AuthRepository
import com.mealplanner.app.domain.repository.MealRepository
import com.mealplanner.app.domain.repository.SettingsRepository
import com.mealplanner.app.domain.usecase.AggregateShoppingListUseCase
import com.mealplanner.app.domain.usecase.CalculateDuoStreakUseCase
import com.mealplanner.app.domain.usecase.ChefProgressionUseCase
import com.mealplanner.app.domain.usecase.FilterSortDishesUseCase
import com.mealplanner.app.domain.usecase.FridgeMatchUseCase
import com.mealplanner.app.domain.usecase.GenerateMagicWeekUseCase
import com.mealplanner.app.domain.usecase.MatchDeckUseCase
import com.mealplanner.app.domain.usecase.SuggestDishTagsUseCase
import com.mealplanner.app.domain.usecase.SwapDayPlansUseCase
import com.mealplanner.app.widget.WidgetUpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val localMealCache = LocalMealCache(appContext)

    private val firestore: FirebaseFirestore by lazy {
        Firebase.firestore.apply {
            runCatching {
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                            .build()
                    )
                    .build()
            }
        }
    }

    val authRepository: AuthRepository = FirebaseAuthRepository()
    val swapDayPlansUseCase = SwapDayPlansUseCase()

    val mealRepository: MealRepository = FirestoreMealRepository(
        firestore = firestore,
        authRepository = authRepository,
        localCache = localMealCache,
        swapDayPlansUseCase = swapDayPlansUseCase,
        externalScope = appScope,
        onWidgetCacheUpdated = { diff -> WidgetUpdateScheduler.updateWidgetsForDiff(appContext, diff) }
    )

    fun hasActiveRealtimeSync(): Boolean =
        (mealRepository as? FirestoreMealRepository)?.hasActiveRealtimeSync() == true
    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(appContext)
    val appUpdateManager: AppUpdateManager by lazy { AppUpdateManager() }

    val aggregateShoppingListUseCase = AggregateShoppingListUseCase()
    val filterSortDishesUseCase = FilterSortDishesUseCase()
    val generateMagicWeekUseCase = GenerateMagicWeekUseCase()
    val fridgeMatchUseCase = FridgeMatchUseCase()
    val matchDeckUseCase = MatchDeckUseCase()
    val suggestDishTagsUseCase = SuggestDishTagsUseCase()
    val chefProgressionUseCase = ChefProgressionUseCase()
    val calculateDuoStreakUseCase = CalculateDuoStreakUseCase()
    val fridgeAiRecipeSuggester = FridgeAiRecipeSuggester()

    private val _selectedWeekStart = MutableStateFlow(LocalDate.now().startOfWeekMonday())
    val selectedWeekStart: StateFlow<LocalDate> = _selectedWeekStart.asStateFlow()

    fun setSelectedWeekStart(weekStart: LocalDate) {
        _selectedWeekStart.value = weekStart.startOfWeekMonday()
    }

    fun shiftSelectedWeek(deltaWeeks: Long) {
        _selectedWeekStart.value = _selectedWeekStart.value.plusWeeks(deltaWeeks)
    }

    fun jumpToCurrentWeek() {
        _selectedWeekStart.value = LocalDate.now().startOfWeekMonday()
    }
}
