package com.mealplanner.app.data.firestore

import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.mealplanner.app.data.local.LocalMealCache
import com.mealplanner.app.data.local.WidgetCacheDiff
import com.mealplanner.app.data.local.toDomain
import com.mealplanner.app.data.mock.MockSeedData
import com.mealplanner.app.domain.model.AuthUser
import com.mealplanner.app.domain.model.ChefProfile
import com.mealplanner.app.domain.model.ChefStatFields
import com.mealplanner.app.domain.model.ChefXpRewards
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientCategoryMapper
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.PantryItem
import com.mealplanner.app.domain.model.SlotRef
import com.mealplanner.app.domain.model.SwipeSession
import com.mealplanner.app.domain.model.SwipeVote
import com.mealplanner.app.domain.model.SyncAccessStatus
import com.mealplanner.app.domain.model.SyncStatus
import com.mealplanner.app.domain.model.resolveNextDayLeftoverSlot
import com.mealplanner.app.domain.model.slotsForDay
import com.mealplanner.app.domain.model.startOfWeekMonday
import com.mealplanner.app.domain.repository.AuthRepository
import com.mealplanner.app.domain.repository.MealRepository
import com.mealplanner.app.domain.usecase.IngredientAmountUtils
import com.mealplanner.app.domain.usecase.IngredientNameNormalizer
import com.mealplanner.app.domain.usecase.PantryQuantityUtils
import com.mealplanner.app.domain.usecase.SwapDayPlansUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreMealRepository(
    private val firestore: FirebaseFirestore,
    private val authRepository: AuthRepository,
    private val localCache: LocalMealCache,
    private val swapDayPlansUseCase: SwapDayPlansUseCase,
    externalScope: CoroutineScope,
    private val onWidgetCacheUpdated: suspend (WidgetCacheDiff) -> Unit = {}
) : MealRepository {

    private val householdRef = firestore
        .collection(FirestorePaths.HOUSEHOLDS_COLLECTION)
        .document(FirestorePaths.SHARED_HOUSEHOLD_ID)

    private val dishesCollection = householdRef.collection(FirestorePaths.DISHES_COLLECTION)
    private val mealPlansCollection = householdRef.collection(FirestorePaths.MEAL_PLANS_COLLECTION)
    private val shoppingStateDoc = householdRef
        .collection(FirestorePaths.SHOPPING_STATE_COLLECTION)
        .document(FirestorePaths.SHOPPING_CURRENT_DOC)
    private val swipeSessionDoc = householdRef
        .collection(FirestorePaths.SWIPE_SESSION_COLLECTION)
        .document(FirestorePaths.SWIPE_SESSION_CURRENT_DOC)
    private val memberProfilesCollection = householdRef
        .collection(FirestorePaths.MEMBER_PROFILES_COLLECTION)

    private enum class SyncSource {
        DISHES,
        MEAL_PLANS,
        SHOPPING_STATE,
        SWIPE_SESSION,
        WRITES
    }

    private val listenerExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "firestore-mapper").apply { isDaemon = true }
    }
    private val dishesListenerActive = AtomicBoolean(false)
    private val mealPlansListenerActive = AtomicBoolean(false)
    private val shoppingListenerActive = AtomicBoolean(false)

    private val listenerStatuses = ConcurrentHashMap<SyncSource, SyncStatus>()
    private val legacyManualItemsRef = AtomicReference<List<ManualShoppingItem>?>(null)
    private val legacyPantryItemsRef = AtomicReference<List<PantryItem>?>(null)
    private val legacyMigrationTriggered = AtomicBoolean(false)

    internal fun hasActiveRealtimeSync(): Boolean =
        authRepository.getCurrentUserSnapshot() != null &&
            _syncStatus.value.accessStatus == SyncAccessStatus.ACTIVE &&
            dishesListenerActive.get() &&
            mealPlansListenerActive.get() &&
            shoppingListenerActive.get()

    private val _syncStatus = MutableStateFlow(SyncStatus())
    override val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _partnerUpdatedDates = MutableStateFlow<Map<LocalDate, Long>>(emptyMap())
    override val partnerUpdatedDates: StateFlow<Map<LocalDate, Long>> = _partnerUpdatedDates.asStateFlow()

    private val _retryTrigger = MutableStateFlow(0)

    private val authAndRetryTrigger = combine(
        authRepository.currentUser,
        _retryTrigger
    ) { user, retry -> user to retry }

    private val dishesState: StateFlow<List<Dish>> = authAndRetryTrigger
        .flatMapLatest { (user, _) ->
            if (user == null) {
                dishesListenerActive.set(false)
                mealPlansListenerActive.set(false)
                shoppingListenerActive.set(false)
                listenerStatuses.clear()
                legacyManualItemsRef.set(null)
                legacyPantryItemsRef.set(null)
                legacyMigrationTriggered.set(false)
                _partnerUpdatedDates.value = emptyMap()
                _syncStatus.value = SyncStatus(SyncAccessStatus.ACTIVE)
                flowOf(emptyList())
            } else {
                observeDishes()
            }
        }
        .stateIn(
            scope = externalScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    private val dayPlansState: StateFlow<Map<LocalDate, DayPlan>> = authAndRetryTrigger
        .flatMapLatest { (user, _) ->
            if (user == null) {
                flowOf(emptyMap())
            } else {
                observeDayPlans()
            }
        }
        .stateIn(
            scope = externalScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyMap()
        )

    private val shoppingState: StateFlow<ShoppingStateData> = authAndRetryTrigger
        .flatMapLatest { (user, _) ->
            if (user == null) {
                flowOf(ShoppingStateData())
            } else {
                observeShoppingState()
            }
        }
        .stateIn(
            scope = externalScope,
            started = SharingStarted.Eagerly,
            initialValue = ShoppingStateData()
        )

    private val swipeSessionState: StateFlow<SwipeSession> = authAndRetryTrigger
        .flatMapLatest { (user, _) ->
            if (user == null) {
                flowOf(SwipeSession())
            } else {
                observeSwipeSession()
            }
        }
        .stateIn(
            scope = externalScope,
            started = SharingStarted.Eagerly,
            initialValue = SwipeSession()
        )

    override val dishes: Flow<List<Dish>> = dishesState
    override val dayPlans: Flow<Map<LocalDate, DayPlan>> = dayPlansState
    override val checkedShoppingKeys: Flow<Set<String>> = shoppingState
        .map { it.checkedKeysForWeek(LocalDate.now().startOfWeekMonday()) }
        .distinctUntilChanged()
    override val checkedShoppingKeysByWeek: Flow<Map<String, Set<String>>> = shoppingState
        .map { state ->
            val currentWeek = LocalDate.now().startOfWeekMonday()
            val currentIso = currentWeek.toString()
            if (state.checkedKeysByWeek.isEmpty() && state.checkedKeys.isNotEmpty()) {
                mapOf(currentIso to state.checkedKeys)
            } else {
                state.checkedKeysByWeek
            }
        }
        .distinctUntilChanged()
    override val pantryIngredientKeys: Flow<Set<String>> = shoppingState
        .map { it.pantryKeys }
        .distinctUntilChanged()
    override val pantryItems: Flow<List<PantryItem>> = shoppingState
        .map { it.resolvedPantryItems() }
        .distinctUntilChanged()
    override val manualShoppingItems: Flow<List<ManualShoppingItem>> = shoppingState
        .map { it.manualItems }
        .distinctUntilChanged()
    override val recentManualExtras: Flow<List<String>> = shoppingState
        .map { it.recentManualExtras }
        .distinctUntilChanged()
    override val swipeSession: Flow<SwipeSession> = swipeSessionState

    private val chefProfilesState: StateFlow<List<ChefProfile>> = authAndRetryTrigger
        .flatMapLatest { (user, _) ->
            if (user == null) {
                flowOf(emptyList())
            } else {
                observeMemberProfiles(user)
            }
        }
        .stateIn(
            scope = externalScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )
    override val chefProfiles: Flow<List<ChefProfile>> = chefProfilesState

    private val isProcessingConsumption = AtomicBoolean(false)

    init {
        // Continuously mirror real-time Firestore state into local DataStore cache for Phase 3 Glance Widget
        externalScope.launch {
            combine(
                authRepository.currentUser,
                dishesState,
                dayPlansState,
                shoppingState
            ) { user, dishes, plans, shopping ->
                MirrorPayload(user != null, dishes, plans, shopping)
            }.collect { payload ->
                if (payload.isSignedIn && _syncStatus.value.accessStatus == SyncAccessStatus.ACTIVE) {
                    val today = LocalDate.now()
                    val currentWeek = today.startOfWeekMonday()
                    val diff = localCache.mirrorFromFirestore(
                        dishes = payload.dishes,
                        dayPlans = payload.plans,
                        checkedKeys = payload.shopping.checkedKeysForWeek(currentWeek, currentWeek),
                        checkedKeysByWeek = payload.shopping.checkedKeysByWeek,
                        pantryKeys = payload.shopping.pantryKeys,
                        manualItems = payload.shopping.manualItems,
                        pantryItems = payload.shopping.resolvedPantryItems(),
                        today = today
                    )
                    if (diff.hasChanges) {
                        onWidgetCacheUpdated(diff)
                    }
                    if (payload.dishes.isNotEmpty() && payload.plans.isNotEmpty()) {
                        triggerPastMealConsumptionIfNeeded(
                            dishes = payload.dishes,
                            dayPlans = payload.plans,
                            currentShopping = payload.shopping
                        )
                    }
                }
            }
        }
    }

    private data class MirrorPayload(
        val isSignedIn: Boolean,
        val dishes: List<Dish>,
        val plans: Map<LocalDate, DayPlan>,
        val shopping: ShoppingStateData
    )

    private fun observeDishes(): Flow<List<Dish>> = callbackFlow {
        val dishCache = LinkedHashMap<String, Dish>()
        var initialized = false
        val registration = dishesCollection.addSnapshotListener(listenerExecutor) { snapshot, error ->
            if (error != null) {
                dishesListenerActive.set(false)
                handleSourceError(SyncSource.DISHES, error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                dishesListenerActive.set(true)
                markSourceActive(SyncSource.DISHES)
                if (initialized && snapshot.documentChanges.isEmpty()) {
                    return@addSnapshotListener
                }
                val changes = snapshot.documentChanges.map { change ->
                    val changeType = change.type.toIncrementalType()
                    val parsed = if (changeType != IncrementalChangeType.REMOVED) {
                        FirestoreMappers.dishFromFirestoreMap(change.document.id, change.document.data)
                    } else {
                        null
                    }
                    IncrementalDocChange(
                        id = change.document.id,
                        type = changeType,
                        parsedValue = parsed
                    )
                }
                val shouldEmit = applyIncrementalChanges(dishCache, initialized, changes)
                initialized = true
                if (shouldEmit) {
                    trySend(dishCache.values.toList())
                }
            }
        }
        awaitClose {
            registration.remove()
            dishesListenerActive.set(false)
            listenerExecutor.execute { dishCache.clear() }
        }
    }

    private fun observeDayPlans(): Flow<Map<LocalDate, DayPlan>> = callbackFlow {
        val planCache = LinkedHashMap<String, DayPlan>()
        var initialized = false
        val registration = mealPlansCollection.addSnapshotListener(listenerExecutor) { snapshot, error ->
            if (error != null) {
                mealPlansListenerActive.set(false)
                handleSourceError(SyncSource.MEAL_PLANS, error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                mealPlansListenerActive.set(true)
                markSourceActive(SyncSource.MEAL_PLANS)
                if (initialized && snapshot.documentChanges.isEmpty()) {
                    return@addSnapshotListener
                }
                val changes = snapshot.documentChanges.map { change ->
                    val changeType = change.type.toIncrementalType()
                    val parsed = if (changeType != IncrementalChangeType.REMOVED) {
                        FirestoreMappers.dayPlanFromFirestoreMap(change.document.id, change.document.data)
                    } else {
                        null
                    }
                    IncrementalDocChange(
                        id = change.document.id,
                        type = changeType,
                        parsedValue = parsed
                    )
                }
                val wasInitialized = initialized
                val shouldEmit = applyIncrementalChanges(planCache, wasInitialized, changes)
                initialized = true
                if (!shouldEmit) return@addSnapshotListener

                if (wasInitialized) {
                    val myUid = authRepository.getCurrentUserSnapshot()?.uid
                    val myTag = currentUserTag()
                    val now = System.currentTimeMillis()
                    val changedByPartner = changes
                        .asSequence()
                        .filter { it.type != IncrementalChangeType.REMOVED }
                        .mapNotNull { it.parsedValue }
                        .filter { changedPlan ->
                            if (changedPlan.updatedBy == myTag) return@filter false
                            val partnerSlotUpdated = myUid != null && changedPlan.slots.values.any { slot ->
                                slot.updatedByUserId != null && slot.updatedByUserId != myUid
                            }
                            val partnerDocUpdated = changedPlan.updatedBy != myTag && changedPlan.updatedBy != "firestore"
                            partnerSlotUpdated || partnerDocUpdated
                        }
                        .map { it.date }
                        .toList()
                    if (changedByPartner.isNotEmpty()) {
                        _partnerUpdatedDates.value = _partnerUpdatedDates.value.toMutableMap().apply {
                            changedByPartner.forEach { put(it, now) }
                        }
                    }
                }
                trySend(planCache.values.associateBy { it.date })
            }
        }
        awaitClose {
            registration.remove()
            mealPlansListenerActive.set(false)
            listenerExecutor.execute { planCache.clear() }
        }
    }

    private fun observeShoppingState(): Flow<ShoppingStateData> = callbackFlow {
        val registration = shoppingStateDoc.addSnapshotListener(listenerExecutor) { snapshot, error ->
            if (error != null) {
                shoppingListenerActive.set(false)
                handleSourceError(SyncSource.SHOPPING_STATE, error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                shoppingListenerActive.set(true)
                markSourceActive(SyncSource.SHOPPING_STATE)
                val rawData = snapshot.data
                val legacyManualPresent = FirestoreMappers.hasLegacyManualItems(rawData)
                val legacyPantryPresent = FirestoreMappers.hasLegacyPantryItems(rawData)
                legacyManualItemsRef.set(
                    if (legacyManualPresent) {
                        val existingMapKeys = FirestoreMappers.parseManualItemsMapKeys(rawData)
                        FirestoreMappers.parseLegacyManualItemsOnly(rawData)
                            .filter { it.id !in existingMapKeys }
                    } else {
                        null
                    }
                )
                legacyPantryItemsRef.set(
                    if (legacyPantryPresent) {
                        val existingMapKeys = FirestoreMappers.parsePantryItemsMapKeys(rawData)
                        FirestoreMappers.parseLegacyPantryItemsOnly(rawData)
                            .filter { it.key !in existingMapKeys }
                    } else {
                        null
                    }
                )
                if ((legacyManualPresent || legacyPantryPresent) && !legacyMigrationTriggered.getAndSet(true)) {
                    migrateLegacyShoppingArraysIfNeeded(rawData)
                }
                trySend(FirestoreMappers.shoppingStateFromFirestoreMap(rawData))
            }
        }
        awaitClose {
            registration.remove()
            shoppingListenerActive.set(false)
        }
    }

    private fun observeSwipeSession(): Flow<SwipeSession> = callbackFlow {
        val registration = swipeSessionDoc.addSnapshotListener(listenerExecutor) { snapshot, error ->
            if (error != null) {
                handleSourceError(SyncSource.SWIPE_SESSION, error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                markSourceActive(SyncSource.SWIPE_SESSION)
                trySend(FirestoreMappers.swipeSessionFromFirestoreMap(snapshot.data))
            }
        }
        awaitClose { registration.remove() }
    }

    private fun observeMemberProfiles(currentUser: AuthUser): Flow<List<ChefProfile>> = callbackFlow {
        var initializedProfile = false
        val registration = memberProfilesCollection.addSnapshotListener(listenerExecutor) { snapshot, error ->
            if (error != null) {
                // Non-fatal: do not disrupt core meal sync if profile rules/network fail
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val parsed = snapshot.documents.mapNotNull { doc ->
                    doc.data?.let { FirestoreMappers.chefProfileFromFirestoreMap(doc.id, it) }
                }
                if (!initializedProfile && parsed.none { it.uid == currentUser.uid }) {
                    initializedProfile = true
                    val starter = ChefProfile(
                        uid = currentUser.uid,
                        displayName = currentUser.displayName.orEmpty(),
                        email = currentUser.email.orEmpty(),
                        updatedAt = System.currentTimeMillis()
                    )
                    memberProfilesCollection.document(currentUser.uid)
                        .set(FirestoreMappers.chefProfileToFirestoreMap(starter), SetOptions.merge())
                }
                trySend(parsed)
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun awardChefProgress(xpDelta: Int, statField: String?) {
        if (xpDelta < 0) {
            reverseChefProgress(
                xpToDeduct = -xpDelta,
                statField = statField,
                statToDeduct = if (!statField.isNullOrBlank()) 1 else 0
            )
            return
        }
        applyChefProgressDelta(
            xpDelta = xpDelta,
            statField = statField,
            statDelta = if (!statField.isNullOrBlank()) 1 else 0
        )
    }

    private fun reverseChefProgress(
        xpToDeduct: Int,
        statField: String?,
        statToDeduct: Int = 1
    ) {
        val user = authRepository.getCurrentUserSnapshot() ?: return
        val currentProfile = chefProfilesState.value.firstOrNull { it.uid == user.uid }
        val safeDelta = computeSafeReversalDelta(
            currentProfile = currentProfile,
            requestedXpDeduction = xpToDeduct,
            statField = statField,
            requestedStatDeduction = statToDeduct
        )
        if (safeDelta.xpDelta == 0 && safeDelta.statDelta == 0) return
        applyChefProgressDelta(
            xpDelta = safeDelta.xpDelta,
            statField = safeDelta.statField,
            statDelta = safeDelta.statDelta
        )
    }

    private fun applyChefProgressDelta(
        xpDelta: Int,
        statField: String?,
        statDelta: Int
    ) {
        if (xpDelta == 0 && (statField.isNullOrBlank() || statDelta == 0)) return
        val user = authRepository.getCurrentUserSnapshot() ?: return
        val now = System.currentTimeMillis()
        val updates = mutableMapOf<String, Any>(
            "uid" to user.uid,
            "updatedAt" to now
        )
        user.displayName?.trim()?.takeIf { it.isNotEmpty() }?.let {
            updates["displayName"] = it
        }
        user.email?.trim()?.takeIf { it.isNotEmpty() }?.let {
            updates["email"] = it
        }
        if (xpDelta != 0) {
            updates["xp"] = FieldValue.increment(xpDelta.toLong())
        }
        if (!statField.isNullOrBlank() && statDelta != 0) {
            updates[statField] = FieldValue.increment(statDelta.toLong())
        }
        memberProfilesCollection.document(user.uid)
            .set(updates, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)
    }

    override fun retrySync() {
        listenerStatuses.clear()
        legacyMigrationTriggered.set(false)
        _syncStatus.value = SyncStatus(SyncAccessStatus.ACTIVE)
        _retryTrigger.value += 1
    }

    override suspend fun assignDishToSlot(
        date: LocalDate,
        slot: MealSlotType,
        dishId: String,
        cookForTwoDays: Boolean,
        portionMultiplier: Double,
        isLeftover: Boolean
    ) {
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val currentUser = authRepository.getCurrentUserSnapshot()
        val userTag = currentUserTag()
        val userInitials = currentUser?.initials()
        val dateIso = date.toString()
        val sanitizedMultiplier = portionMultiplier.takeIf { it > 0.0 } ?: 1.0

        val primaryMealSlot = MealSlot(
            dishId = dishId,
            isLeftover = isLeftover,
            updatedByUserId = currentUser?.uid,
            updatedByInitials = userInitials,
            updatedAt = now,
            portionMultiplier = if (isLeftover) 1.0 else sanitizedMultiplier
        )

        val batch = firestore.batch()
        batch.set(
            mealPlansCollection.document(dateIso),
            FirestoreMappers.dayPlanSlotPatchMap(
                date = date,
                slotType = slot,
                mealSlot = primaryMealSlot,
                updatedAt = now,
                updatedBy = userTag
            ),
            SetOptions.merge()
        )

        if (cookForTwoDays && !isLeftover) {
            val nextDate = date.plusDays(1)
            val existingNextPlan = dayPlansState.value[nextDate] ?: DayPlan(date = nextDate)
            val targetNextSlot = resolveNextDayLeftoverSlot(nextDate, existingNextPlan.slots)
            val leftoverMealSlot = MealSlot(
                dishId = dishId,
                isLeftover = true,
                updatedByUserId = currentUser?.uid,
                updatedByInitials = userInitials,
                updatedAt = now,
                portionMultiplier = 1.0
            )
            batch.set(
                mealPlansCollection.document(nextDate.toString()),
                FirestoreMappers.dayPlanSlotPatchMap(
                    date = nextDate,
                    slotType = targetNextSlot,
                    mealSlot = leftoverMealSlot,
                    updatedAt = now,
                    updatedBy = userTag
                ),
                SetOptions.merge()
            )
        }

        if (!date.isAfter(today)) {
            val existingDish = dishesState.value.firstOrNull { it.id == dishId }
            val existingDate = existingDish?.lastEatenDate
            if (existingDish != null && (existingDate == null || date.isAfter(existingDate))) {
                batch.set(
                    dishesCollection.document(dishId),
                    mapOf(
                        "lastEatenDate" to date.toString(),
                        "updatedAt" to now,
                        "updatedBy" to userTag
                    ),
                    SetOptions.merge()
                )
            }
        }

        batch.commit().addOnFailureListener(::handleWriteError)
        if (isLeftover) {
            awardChefProgress(ChefXpRewards.LEFTOVER_PLANNED, ChefStatFields.LEFTOVERS_SAVED)
        } else {
            awardChefProgress(ChefXpRewards.MEAL_PLANNED, ChefStatFields.MEALS_PLANNED)
        }
    }

    override suspend fun updateSlotPortionMultiplier(
        date: LocalDate,
        slot: MealSlotType,
        multiplier: Double
    ) {
        val existingPlan = dayPlansState.value[date] ?: return
        val currentSlot = existingPlan.slots[slot] ?: return
        val sanitized = multiplier.takeIf { it > 0.0 } ?: 1.0
        val now = System.currentTimeMillis()
        val currentUser = authRepository.getCurrentUserSnapshot()
        val userTag = currentUserTag()
        val updatedSlot = currentSlot.copy(
            portionMultiplier = sanitized,
            updatedByUserId = currentUser?.uid ?: currentSlot.updatedByUserId,
            updatedByInitials = currentUser?.initials() ?: currentSlot.updatedByInitials,
            updatedAt = now
        )
        mealPlansCollection.document(date.toString())
            .set(
                FirestoreMappers.dayPlanSlotPatchMap(
                    date = date,
                    slotType = slot,
                    mealSlot = updatedSlot,
                    updatedAt = now,
                    updatedBy = userTag
                ),
                SetOptions.merge()
            )
            .addOnFailureListener(::handleWriteError)
    }

    override suspend fun assignBatchSlots(assignments: Map<SlotRef, Pair<String, Boolean>>) {
        if (assignments.isEmpty()) return
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val currentUser = authRepository.getCurrentUserSnapshot()
        val userTag = currentUserTag()
        val userInitials = currentUser?.initials()

        val workingPlans = dayPlansState.value.toMutableMap()
        val slotPatchesByDate = linkedMapOf<LocalDate, MutableMap<MealSlotType, MealSlot>>()
        val dishLastEatenUpdates = linkedMapOf<String, LocalDate>()

        for ((slotRef, value) in assignments) {
            val (dishId, cookForTwoDays) = value
            val plan = workingPlans[slotRef.date] ?: DayPlan(date = slotRef.date)
            val primarySlot = MealSlot(
                dishId = dishId,
                isLeftover = false,
                updatedByUserId = currentUser?.uid,
                updatedByInitials = userInitials,
                updatedAt = now,
                portionMultiplier = 1.0
            )
            workingPlans[slotRef.date] = plan.copy(
                slots = plan.slots + (slotRef.slotType to primarySlot),
                updatedAt = now,
                updatedBy = userTag
            )
            slotPatchesByDate.getOrPut(slotRef.date) { linkedMapOf() }[slotRef.slotType] = primarySlot

            if (!slotRef.date.isAfter(today)) {
                val prevBest = dishLastEatenUpdates[dishId]
                if (prevBest == null || slotRef.date.isAfter(prevBest)) {
                    dishLastEatenUpdates[dishId] = slotRef.date
                }
            }

            if (cookForTwoDays) {
                val nextDate = slotRef.date.plusDays(1)
                val nextPlan = workingPlans[nextDate] ?: DayPlan(date = nextDate)
                val targetSlot = resolveNextDayLeftoverSlot(nextDate, nextPlan.slots)
                val leftoverSlot = MealSlot(
                    dishId = dishId,
                    isLeftover = true,
                    updatedByUserId = currentUser?.uid,
                    updatedByInitials = userInitials,
                    updatedAt = now,
                    portionMultiplier = 1.0
                )
                workingPlans[nextDate] = nextPlan.copy(
                    slots = nextPlan.slots + (targetSlot to leftoverSlot),
                    updatedAt = now,
                    updatedBy = userTag
                )
                slotPatchesByDate.getOrPut(nextDate) { linkedMapOf() }[targetSlot] = leftoverSlot
            }
        }

        val batch = firestore.batch()
        slotPatchesByDate.forEach { (date, patchedSlots) ->
            batch.set(
                mealPlansCollection.document(date.toString()),
                mapOf(
                    "date" to date.toString(),
                    "slots" to patchedSlots.entries.associate { (type, slot) -> type.name to slot.dishId },
                    "slotMeta" to patchedSlots.entries.associate { (type, slot) ->
                        type.name to FirestoreMappers.mealSlotToFirestoreMap(slot)
                    },
                    "updatedAt" to now,
                    "updatedBy" to userTag
                ),
                SetOptions.merge()
            )
        }
        dishLastEatenUpdates.forEach { (dishId, date) ->
            val existingDish = dishesState.value.firstOrNull { it.id == dishId } ?: return@forEach
            val existingDate = existingDish.lastEatenDate
            if (existingDate == null || date.isAfter(existingDate)) {
                batch.set(
                    dishesCollection.document(dishId),
                    mapOf(
                        "lastEatenDate" to date.toString(),
                        "updatedAt" to now,
                        "updatedBy" to userTag
                    ),
                    SetOptions.merge()
                )
            }
        }
        batch.commit().addOnFailureListener(::handleWriteError)
        awardChefProgress(ChefXpRewards.MEAL_PLANNED, ChefStatFields.MEALS_PLANNED)
    }

    override suspend fun copyWeekPlans(sourceWeekStart: LocalDate, targetWeekStart: LocalDate): Int {
        if (sourceWeekStart == targetWeekStart) return 0
        val dayDelta = ChronoUnit.DAYS.between(sourceWeekStart, targetWeekStart)
        val now = System.currentTimeMillis()
        val currentUser = authRepository.getCurrentUserSnapshot()
        val userTag = currentUserTag()
        val userInitials = currentUser?.initials()

        val batch = firestore.batch()
        var copiedCount = 0

        for (offset in 0L..6L) {
            val sourceDate = sourceWeekStart.plusDays(offset)
            val sourcePlan = dayPlansState.value[sourceDate] ?: continue
            if (sourcePlan.slots.isEmpty()) continue

            val targetDate = sourceDate.plusDays(dayDelta)
            val existingTarget = dayPlansState.value[targetDate] ?: DayPlan(date = targetDate)
            val copiedSlots = linkedMapOf<MealSlotType, MealSlot>()

            for (slotType in targetDate.slotsForDay()) {
                val sourceSlot = sourcePlan.slots[slotType] ?: continue
                if (existingTarget.slots[slotType] == null) {
                    copiedSlots[slotType] = sourceSlot.copy(
                        updatedByUserId = currentUser?.uid,
                        updatedByInitials = userInitials,
                        updatedAt = now
                    )
                    copiedCount++
                }
            }

            if (copiedSlots.isNotEmpty()) {
                batch.set(
                    mealPlansCollection.document(targetDate.toString()),
                    mapOf(
                        "date" to targetDate.toString(),
                        "slots" to copiedSlots.entries.associate { (type, slot) -> type.name to slot.dishId },
                        "slotMeta" to copiedSlots.entries.associate { (type, slot) ->
                            type.name to FirestoreMappers.mealSlotToFirestoreMap(slot)
                        },
                        "updatedAt" to now,
                        "updatedBy" to userTag
                    ),
                    SetOptions.merge()
                )
            }
        }

        if (copiedCount > 0) {
            batch.commit().addOnFailureListener(::handleWriteError)
        }
        return copiedCount
    }

    override suspend fun clearSlot(date: LocalDate, slot: MealSlotType) {
        val existingPlan = dayPlansState.value[date] ?: return
        val existingSlot = existingPlan.slots[slot] ?: return

        val now = System.currentTimeMillis()
        val userTag = currentUserTag()
        mealPlansCollection.document(date.toString())
            .set(
                mapOf(
                    "date" to date.toString(),
                    "slots" to mapOf(slot.name to FieldValue.delete()),
                    "slotMeta" to mapOf(slot.name to FieldValue.delete()),
                    "updatedAt" to now,
                    "updatedBy" to userTag
                ),
                SetOptions.merge()
            )
            .addOnFailureListener(::handleWriteError)

        if (existingSlot.dishId.isNotBlank()) {
            if (existingSlot.isLeftover) {
                reverseChefProgress(ChefXpRewards.LEFTOVER_PLANNED, ChefStatFields.LEFTOVERS_SAVED)
            } else {
                reverseChefProgress(ChefXpRewards.MEAL_PLANNED, ChefStatFields.MEALS_PLANNED)
            }
        }
    }

    override suspend fun swapDays(firstDate: LocalDate, secondDate: LocalDate) {
        if (firstDate == secondDate) return
        val now = System.currentTimeMillis()
        val userTag = currentUserTag()

        val firstPlan = dayPlansState.value[firstDate] ?: DayPlan(date = firstDate)
        val secondPlan = dayPlansState.value[secondDate] ?: DayPlan(date = secondDate)

        val (swappedFirst, swappedSecond) = swapDayPlansUseCase(
            firstPlan = firstPlan,
            secondPlan = secondPlan,
            updatedAt = now,
            updatedBy = userTag
        )

        commitPlanPair(swappedFirst, swappedSecond)
    }

    override suspend fun restoreDayPlan(plan: DayPlan) {
        val docRef = mealPlansCollection.document(plan.date.toString())
        if (plan.slots.isEmpty()) {
            docRef.delete().addOnFailureListener(::handleWriteError)
        } else {
            docRef.set(FirestoreMappers.dayPlanToFirestoreMap(plan))
                .addOnFailureListener(::handleWriteError)
        }
    }

    override suspend fun restoreDayPlans(firstPlan: DayPlan, secondPlan: DayPlan) {
        commitPlanPair(firstPlan, secondPlan)
    }

    private fun commitPlanPair(firstPlan: DayPlan, secondPlan: DayPlan) {
        val batch = firestore.batch()
        val firstDoc = mealPlansCollection.document(firstPlan.date.toString())
        val secondDoc = mealPlansCollection.document(secondPlan.date.toString())

        if (firstPlan.slots.isEmpty()) {
            batch.delete(firstDoc)
        } else {
            batch.set(firstDoc, FirestoreMappers.dayPlanToFirestoreMap(firstPlan))
        }

        if (secondPlan.slots.isEmpty()) {
            batch.delete(secondDoc)
        } else {
            batch.set(secondDoc, FirestoreMappers.dayPlanToFirestoreMap(secondPlan))
        }

        batch.commit().addOnFailureListener(::handleWriteError)
    }

    override suspend fun upsertDish(dish: Dish): Dish {
        val isNewDish = dish.id.isBlank() || dishesState.value.none { it.id == dish.id }
        val now = System.currentTimeMillis()
        val userTag = currentUserTag()
        val resolvedDish = dish.copy(
            id = dish.id.ifBlank { "dish-${UUID.randomUUID()}" },
            name = dish.name.trim(),
            updatedAt = now,
            updatedBy = userTag
        )

        val newBasicKeys = resolvedDish.ingredients
            .filter { it.isBasic }
            .map { ingredient ->
                IngredientNameNormalizer.canonicalKey(ingredient.name)
                    .ifBlank { ingredient.normalizedKey }
            }
            .filter { it.isNotBlank() }
            .distinct()

        val batch = firestore.batch()
        batch.set(
            dishesCollection.document(resolvedDish.id),
            FirestoreMappers.dishToFirestoreMap(resolvedDish)
        )

        if (newBasicKeys.isNotEmpty()) {
            batch.set(
                shoppingStateDoc,
                mapOf(
                    "pantryKeys" to FieldValue.arrayUnion(*newBasicKeys.toTypedArray()),
                    "updatedAt" to now,
                    "updatedBy" to userTag
                ),
                SetOptions.merge()
            )
        }

        batch.commit().addOnFailureListener(::handleWriteError)
        if (isNewDish) {
            awardChefProgress(ChefXpRewards.RECIPE_CREATED, ChefStatFields.RECIPES_CREATED)
        }
        return resolvedDish
    }

    override suspend fun toggleDishCraving(dishId: String) {
        val dish = dishesState.value.firstOrNull { it.id == dishId } ?: return
        val user = authRepository.getCurrentUserSnapshot() ?: return
        val now = System.currentTimeMillis()
        val userTag = currentUserTag()
        val cravingValue: Any = if (dish.cravedBy.containsKey(user.uid)) {
            FieldValue.delete()
        } else {
            user.initials()
        }
        dishesCollection.document(dish.id)
            .update(
                mapOf(
                    "cravedBy.${user.uid}" to cravingValue,
                    "updatedAt" to now,
                    "updatedBy" to userTag
                )
            )
            .addOnFailureListener(::handleWriteError)
    }

    override suspend fun deleteDish(dishId: String) {
        val now = System.currentTimeMillis()
        val userTag = currentUserTag()
        val batch = firestore.batch()

        batch.delete(dishesCollection.document(dishId))

        dayPlansState.value.values.forEach { plan ->
            val removedSlots = plan.slots.filterValues { it.dishId == dishId }.keys
            if (removedSlots.isNotEmpty()) {
                val docRef = mealPlansCollection.document(plan.date.toString())
                batch.set(
                    docRef,
                    mapOf(
                        "date" to plan.date.toString(),
                        "slots" to removedSlots.associate { it.name to FieldValue.delete() },
                        "slotMeta" to removedSlots.associate { it.name to FieldValue.delete() },
                        "updatedAt" to now,
                        "updatedBy" to userTag
                    ),
                    SetOptions.merge()
                )
            }
        }

        batch.commit().addOnFailureListener(::handleWriteError)
    }

    override suspend fun toggleShoppingItemChecked(key: String, weekStart: LocalDate) {
        val weekIso = weekStart.toString()
        val currentWeek = LocalDate.now().startOfWeekMonday()
        val current = shoppingState.value
        val wasChecked = current.checkedKeysForWeek(weekStart, currentWeek).contains(key)
        val now = System.currentTimeMillis()
        val userTag = currentUserTag()

        val weekPatch = mutableMapOf<String, Any>()
        val isLegacySingleList = current.checkedKeysByWeek.isEmpty() && current.checkedKeys.isNotEmpty()
        if (isLegacySingleList && weekStart == currentWeek) {
            val updatedSet = current.checkedKeys.toMutableSet().apply {
                if (wasChecked) remove(key) else add(key)
            }
            weekPatch[weekIso] = updatedSet.sorted()
        } else {
            if (isLegacySingleList && weekStart != currentWeek) {
                weekPatch[currentWeek.toString()] = current.checkedKeys.sorted()
            }
            weekPatch[weekIso] = if (wasChecked) {
                FieldValue.arrayRemove(key)
            } else {
                FieldValue.arrayUnion(key)
            }
        }

        val payload = mutableMapOf<String, Any>(
            "checkedKeysByWeek" to weekPatch,
            "updatedAt" to now,
            "updatedBy" to userTag
        )
        if (weekStart == currentWeek) {
            payload["checkedKeys"] = if (wasChecked) {
                FieldValue.arrayRemove(key)
            } else {
                FieldValue.arrayUnion(key)
            }
        }

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)

        if (!wasChecked) {
            awardChefProgress(ChefXpRewards.SHOPPING_ITEM_CHECKED, ChefStatFields.SHOPPING_ITEMS_CHECKED)
        } else {
            reverseChefProgress(ChefXpRewards.SHOPPING_ITEM_CHECKED, ChefStatFields.SHOPPING_ITEMS_CHECKED)
        }
    }

    override suspend fun togglePantryItem(normalizedKey: String) {
        val canonicalTarget = IngredientNameNormalizer.canonicalKey(normalizedKey)
            .ifBlank { normalizedKey.trim().lowercase(Locale.GERMAN) }
        val relatedDishRawKeys = dishesState.value
            .asSequence()
            .flatMap { it.ingredients.asSequence() }
            .filter { ingredient ->
                ingredient.normalizedKey == normalizedKey ||
                    IngredientNameNormalizer.canonicalKey(ingredient.name) == canonicalTarget
            }
            .map { it.normalizedKey }
            .filter { it.isNotBlank() }
            .toSet()

        val current = shoppingState.value
        val matchingKeys = current.pantryKeys.filter { existing ->
            existing == normalizedKey ||
                existing == canonicalTarget ||
                existing in relatedDishRawKeys ||
                IngredientNameNormalizer.canonicalKey(existing) == canonicalTarget
        }.toSet()
        val matchingStructuredKeys = current.pantryItems.filter { item ->
            val itemCanonical = IngredientNameNormalizer.canonicalKey(item.key)
                .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
            item.key == normalizedKey ||
                itemCanonical == canonicalTarget ||
                item.key in relatedDishRawKeys
        }.map { it.key }.toSet()
        val shouldRemove = matchingKeys.isNotEmpty() || matchingStructuredKeys.isNotEmpty()

        val now = System.currentTimeMillis()
        val userTag = currentUserTag()
        val pantryMapPatch = mutableMapOf<String, Any>()
        val payload = mutableMapOf<String, Any>(
            "updatedAt" to now,
            "updatedBy" to userTag
        )

        if (shouldRemove) {
            val keysToRemoveFromSet = (matchingKeys + canonicalTarget + normalizedKey).filter { it.isNotBlank() }.distinct()
            val keysToDeleteFromMap = (matchingStructuredKeys + canonicalTarget).filter { it.isNotBlank() }.toSet()
            keysToDeleteFromMap.forEach { k -> pantryMapPatch[k] = FieldValue.delete() }
            attachLegacyPantryMigrationIfNeeded(pantryMapPatch, keysToDeleteFromMap, payload)
            payload["pantryItemsMap"] = pantryMapPatch
            if (keysToRemoveFromSet.isNotEmpty()) {
                payload["pantryKeys"] = FieldValue.arrayRemove(*keysToRemoveFromSet.toTypedArray())
            }
        } else {
            val displayName = dishesState.value
                .asSequence()
                .flatMap { it.ingredients.asSequence() }
                .firstOrNull {
                    it.normalizedKey == normalizedKey ||
                        IngredientNameNormalizer.canonicalKey(it.name) == canonicalTarget
                }
                ?.name?.trim()
                ?: normalizedKey.trim().replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.GERMAN) else ch.toString()
                }
            val newItem = PantryItem(
                key = canonicalTarget,
                name = displayName,
                quantity = 1.0,
                unit = "",
                isStaple = true
            )
            pantryMapPatch[canonicalTarget] = FirestoreMappers.pantryItemToFirestoreMap(newItem)
            attachLegacyPantryMigrationIfNeeded(pantryMapPatch, emptySet(), payload)
            payload["pantryItemsMap"] = pantryMapPatch
            payload["pantryKeys"] = FieldValue.arrayUnion(canonicalTarget)
        }

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)
    }

    override suspend fun upsertPantryItem(
        name: String,
        quantity: Double,
        unit: String,
        isStaple: Boolean
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val canonicalKey = IngredientNameNormalizer.canonicalKey(cleanName)
            .ifBlank { cleanName.lowercase(Locale.GERMAN) }
        val sanitizedQty = quantity.coerceAtLeast(0.0)
        val cleanUnit = unit.trim()

        val current = shoppingState.value
        val newItem = PantryItem(
            key = canonicalKey,
            name = cleanName,
            quantity = if (isStaple) maxOf(1.0, sanitizedQty) else sanitizedQty,
            unit = cleanUnit,
            isStaple = isStaple
        )
        val isPresent = isStaple || sanitizedQty > 0.0
        val staleMapKeys = current.pantryItems
            .filter { item ->
                val existingCanonical = IngredientNameNormalizer.canonicalKey(item.key)
                    .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                (existingCanonical == canonicalKey || item.key == canonicalKey) && item.key != canonicalKey
            }
            .map { it.key }
            .toSet()
        val matchingPantryKeys = current.pantryKeys.filter { existing ->
            existing == canonicalKey || IngredientNameNormalizer.canonicalKey(existing) == canonicalKey
        }.toSet()

        val pantryMapPatch = mutableMapOf<String, Any>(
            canonicalKey to FirestoreMappers.pantryItemToFirestoreMap(newItem)
        )
        staleMapKeys.forEach { k -> pantryMapPatch[k] = FieldValue.delete() }

        val payload = mutableMapOf<String, Any>(
            "updatedAt" to System.currentTimeMillis(),
            "updatedBy" to currentUserTag()
        )
        attachLegacyPantryMigrationIfNeeded(pantryMapPatch, staleMapKeys, payload)
        payload["pantryItemsMap"] = pantryMapPatch
        if (isPresent) {
            payload["pantryKeys"] = FieldValue.arrayUnion(canonicalKey)
        } else {
            val keysToRemove = (matchingPantryKeys + canonicalKey).filter { it.isNotBlank() }.distinct()
            if (keysToRemove.isNotEmpty()) {
                payload["pantryKeys"] = FieldValue.arrayRemove(*keysToRemove.toTypedArray())
            }
        }

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)
    }

    override suspend fun adjustPantryItemQuantity(key: String, delta: Double) {
        val canonicalTarget = IngredientNameNormalizer.canonicalKey(key)
            .ifBlank { key.trim().lowercase(Locale.GERMAN) }
        if (canonicalTarget.isBlank()) return

        val current = shoppingState.value
        val resolved = current.resolvedPantryItems()
        val targetItem = resolved.firstOrNull { item ->
            val itemCanonical = IngredientNameNormalizer.canonicalKey(item.key)
                .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
            item.key == key || itemCanonical == canonicalTarget
        } ?: return

        val rawNewQty = maxOf(0.0, targetItem.quantity + delta)
        val newQty = if (rawNewQty < 1e-6) 0.0 else rawNewQty
        val updatedItem = targetItem.copy(key = canonicalTarget, quantity = newQty)
        val isPresent = updatedItem.isStaple || newQty > 0.0

        val staleMapKeys = current.pantryItems
            .filter { item ->
                val itemCanonical = IngredientNameNormalizer.canonicalKey(item.key)
                    .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                (item.key == key || itemCanonical == canonicalTarget) && item.key != canonicalTarget
            }
            .map { it.key }
            .toSet()
        val matchingPantryKeys = current.pantryKeys.filter { existing ->
            existing == key || existing == canonicalTarget ||
                IngredientNameNormalizer.canonicalKey(existing) == canonicalTarget
        }.toSet()

        val pantryMapPatch = mutableMapOf<String, Any>(
            canonicalTarget to FirestoreMappers.pantryItemToFirestoreMap(updatedItem)
        )
        staleMapKeys.forEach { k -> pantryMapPatch[k] = FieldValue.delete() }

        val payload = mutableMapOf<String, Any>(
            "updatedAt" to System.currentTimeMillis(),
            "updatedBy" to currentUserTag()
        )
        attachLegacyPantryMigrationIfNeeded(pantryMapPatch, staleMapKeys, payload)
        payload["pantryItemsMap"] = pantryMapPatch
        if (isPresent) {
            payload["pantryKeys"] = FieldValue.arrayUnion(canonicalTarget)
        } else {
            val keysToRemove = (matchingPantryKeys + canonicalTarget).filter { it.isNotBlank() }.distinct()
            if (keysToRemove.isNotEmpty()) {
                payload["pantryKeys"] = FieldValue.arrayRemove(*keysToRemove.toTypedArray())
            }
        }

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)
    }

    override suspend fun removePantryItem(key: String) {
        val canonicalTarget = IngredientNameNormalizer.canonicalKey(key)
            .ifBlank { key.trim().lowercase(Locale.GERMAN) }
        if (canonicalTarget.isBlank()) return

        val current = shoppingState.value
        val mapKeysToDelete = current.pantryItems
            .filter { item ->
                val itemCanonical = IngredientNameNormalizer.canonicalKey(item.key)
                    .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                item.key == key || itemCanonical == canonicalTarget
            }
            .map { it.key }
            .toMutableSet()
            .apply {
                add(canonicalTarget)
                if (key.isNotBlank()) add(key.trim())
            }
        val pantryKeysToRemove = current.pantryKeys
            .filter { existing ->
                existing == key || existing == canonicalTarget ||
                    IngredientNameNormalizer.canonicalKey(existing) == canonicalTarget
            }
            .toMutableSet()
            .apply {
                add(canonicalTarget)
                if (key.isNotBlank()) add(key.trim())
            }

        val pantryMapPatch = mutableMapOf<String, Any>()
        mapKeysToDelete.forEach { k -> pantryMapPatch[k] = FieldValue.delete() }

        val payload = mutableMapOf<String, Any>(
            "updatedAt" to System.currentTimeMillis(),
            "updatedBy" to currentUserTag()
        )
        attachLegacyPantryMigrationIfNeeded(pantryMapPatch, mapKeysToDelete, payload)
        payload["pantryItemsMap"] = pantryMapPatch
        if (pantryKeysToRemove.isNotEmpty()) {
            payload["pantryKeys"] = FieldValue.arrayRemove(*pantryKeysToRemove.toTypedArray())
        }

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)
    }

    override suspend fun processPastMealConsumption() {
        val dishes = dishesState.value
        val plans = dayPlansState.value
        if (dishes.isEmpty() || plans.isEmpty()) return
        triggerPastMealConsumptionIfNeeded(
            dishes = dishes,
            dayPlans = plans,
            currentShopping = shoppingState.value
        )
    }

    private fun triggerPastMealConsumptionIfNeeded(
        dishes: List<Dish>,
        dayPlans: Map<LocalDate, DayPlan>,
        currentShopping: ShoppingStateData
    ) {
        val dishesById = dishes.associateBy { it.id }
        val updated = applyPastMealConsumption(
            current = currentShopping,
            dayPlans = dayPlans,
            dishesById = dishesById
        )
        if (updated == currentShopping) return
        if (!isProcessingConsumption.compareAndSet(false, true)) return

        val oldPantryByKey = currentShopping.pantryItems.associateBy { it.key }
        val changedPantryItems = updated.pantryItems.filter { item ->
            oldPantryByKey[item.key] != item
        }
        val removedPantryKeys = (currentShopping.pantryKeys - updated.pantryKeys)
            .filter { it.isNotBlank() }
        val addedSlots = (updated.consumedMealSlots - currentShopping.consumedMealSlots)
            .filter { it.isNotBlank() }
        val prunedSlots = currentShopping.consumedMealSlots - updated.consumedMealSlots

        val payload = mutableMapOf<String, Any>(
            "updatedAt" to System.currentTimeMillis(),
            "updatedBy" to currentUserTag()
        )
        if (changedPantryItems.isNotEmpty()) {
            val pantryMapPatch = mutableMapOf<String, Any>()
            changedPantryItems.forEach { item ->
                pantryMapPatch[item.key] = FirestoreMappers.pantryItemToFirestoreMap(item)
            }
            attachLegacyPantryMigrationIfNeeded(pantryMapPatch, emptySet(), payload)
            payload["pantryItemsMap"] = pantryMapPatch
        }
        if (removedPantryKeys.isNotEmpty()) {
            payload["pantryKeys"] = FieldValue.arrayRemove(*removedPantryKeys.toTypedArray())
        }
        if (prunedSlots.isNotEmpty()) {
            payload["consumedMealSlots"] = updated.consumedMealSlots.sorted()
        } else if (addedSlots.isNotEmpty()) {
            payload["consumedMealSlots"] = FieldValue.arrayUnion(*addedSlots.toTypedArray())
        }

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnCompleteListener { isProcessingConsumption.set(false) }
            .addOnFailureListener(::handleWriteError)
    }

    override suspend fun applyPantryCheckBatch(
        weekStart: LocalDate,
        checkedKeysToAdd: Set<String>,
        pantryKeysToAdd: Set<String>
    ) {
        val cleanChecked = checkedKeysToAdd.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val normalizedPantry = pantryKeysToAdd
            .map { raw ->
                IngredientNameNormalizer.canonicalKey(raw)
                    .ifBlank { raw.trim().lowercase(Locale.GERMAN) }
            }
            .filter { it.isNotBlank() }
            .distinct()
        if (cleanChecked.isEmpty() && normalizedPantry.isEmpty()) return

        val weekIso = weekStart.toString()
        val currentWeek = LocalDate.now().startOfWeekMonday()
        val current = shoppingState.value
        val payload = mutableMapOf<String, Any>(
            "updatedAt" to System.currentTimeMillis(),
            "updatedBy" to currentUserTag()
        )

        if (cleanChecked.isNotEmpty()) {
            val weekPatch = mutableMapOf<String, Any>()
            val isLegacySingleList = current.checkedKeysByWeek.isEmpty() && current.checkedKeys.isNotEmpty()
            if (isLegacySingleList && weekStart == currentWeek) {
                weekPatch[weekIso] = (current.checkedKeys + cleanChecked).sorted()
            } else {
                if (isLegacySingleList && weekStart != currentWeek) {
                    weekPatch[currentWeek.toString()] = current.checkedKeys.sorted()
                }
                weekPatch[weekIso] = FieldValue.arrayUnion(*cleanChecked.toTypedArray())
            }
            payload["checkedKeysByWeek"] = weekPatch
            if (weekStart == currentWeek) {
                payload["checkedKeys"] = FieldValue.arrayUnion(*cleanChecked.toTypedArray())
            }
        }

        if (normalizedPantry.isNotEmpty()) {
            payload["pantryKeys"] = FieldValue.arrayUnion(*normalizedPantry.toTypedArray())
        }

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)
        awardChefProgress(ChefXpRewards.SHOPPING_ITEM_CHECKED, ChefStatFields.SHOPPING_ITEMS_CHECKED)
    }

    override suspend fun addManualShoppingItem(name: String, amount: String) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return
        addManualShoppingItems(listOf(trimmedName to amount.trim()))
    }

    override suspend fun addManualShoppingItems(items: List<Pair<String, String>>) {
        val valid = items.mapNotNull { (rawName, rawAmount) ->
            val cleanName = rawName.trim()
            if (cleanName.isEmpty()) null else cleanName to rawAmount.trim()
        }
        if (valid.isEmpty()) return

        val newItems = valid.map { (name, amount) ->
            ManualShoppingItem(
                id = UUID.randomUUID().toString(),
                name = name,
                amount = amount,
                isChecked = false,
                category = IngredientCategoryMapper.detectCategory(name)
            )
        }
        val combinedRecent = (valid.map { it.first } + shoppingState.value.recentManualExtras)
            .distinctBy { it.lowercase() }
            .take(12)

        val manualMapPatch = mutableMapOf<String, Any>()
        newItems.forEach { item ->
            manualMapPatch[item.id] = FirestoreMappers.manualShoppingItemToFirestoreMap(item)
        }
        val payload = mutableMapOf<String, Any>(
            "recentManualExtras" to combinedRecent,
            "updatedAt" to System.currentTimeMillis(),
            "updatedBy" to currentUserTag()
        )
        attachLegacyManualMigrationIfNeeded(manualMapPatch, emptySet(), payload)
        payload["manualItemsMap"] = manualMapPatch

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)
    }

    override suspend fun addDishIngredientsToShoppingList(
        dish: Dish,
        portionMultiplier: Double
    ): Int = addDishIngredientsReturningIds(dish, portionMultiplier).size

    suspend fun addDishIngredientsReturningIds(
        dish: Dish,
        portionMultiplier: Double = 1.0
    ): List<String> {
        val multiplier = portionMultiplier.takeIf { it > 0.0 } ?: 1.0
        val pantryRaw = shoppingState.value.pantryKeys
        val pantryCanonical = pantryRaw
            .map { IngredientNameNormalizer.canonicalKey(it).ifBlank { it } }
            .toSet()

        val newItems = dish.ingredients.mapNotNull { ingredient ->
            val cleanName = ingredient.name.trim()
            if (cleanName.isEmpty() || ingredient.isBasic) return@mapNotNull null
            val canonical = IngredientNameNormalizer.canonicalKey(cleanName)
            if (ingredient.normalizedKey in pantryRaw ||
                canonical in pantryRaw ||
                canonical in pantryCanonical
            ) {
                return@mapNotNull null
            }

            val cleanAmount = ingredient.amount.trim()
            val cleanUnit = ingredient.unit.trim()
            val scaledAmount = if (cleanAmount.isEmpty() && cleanUnit.isEmpty()) {
                ""
            } else {
                val effectiveAmount = if (abs(multiplier - 1.0) < 1e-6 || cleanAmount.isEmpty()) {
                    cleanAmount
                } else {
                    val parsed = IngredientAmountUtils.parseNumber(cleanAmount)
                    if (parsed != null) {
                        IngredientAmountUtils.formatNumber(parsed * multiplier)
                    } else {
                        "$cleanAmount (${IngredientAmountUtils.formatNumber(multiplier)}×)"
                    }
                }
                listOf(effectiveAmount, cleanUnit).filter { it.isNotEmpty() }.joinToString(" ")
            }

            ManualShoppingItem(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                amount = scaledAmount,
                isChecked = false,
                category = ingredient.category
            )
        }

        if (newItems.isEmpty()) return emptyList()

        val manualMapPatch = mutableMapOf<String, Any>()
        newItems.forEach { item ->
            manualMapPatch[item.id] = FirestoreMappers.manualShoppingItemToFirestoreMap(item)
        }
        val payload = mutableMapOf<String, Any>(
            "updatedAt" to System.currentTimeMillis(),
            "updatedBy" to currentUserTag()
        )
        attachLegacyManualMigrationIfNeeded(manualMapPatch, emptySet(), payload)
        payload["manualItemsMap"] = manualMapPatch

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)

        return newItems.map { it.id }
    }

    override suspend fun toggleManualShoppingItem(id: String) {
        val existing = shoppingState.value.manualItems.firstOrNull { it.id == id } ?: return
        val wasChecked = existing.isChecked
        val updatedItem = existing.copy(isChecked = !wasChecked)

        val manualMapPatch = mutableMapOf<String, Any>(
            id to FirestoreMappers.manualShoppingItemToFirestoreMap(updatedItem)
        )
        val payload = mutableMapOf<String, Any>(
            "updatedAt" to System.currentTimeMillis(),
            "updatedBy" to currentUserTag()
        )
        attachLegacyManualMigrationIfNeeded(manualMapPatch, emptySet(), payload)
        payload["manualItemsMap"] = manualMapPatch

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)

        if (!wasChecked) {
            awardChefProgress(ChefXpRewards.SHOPPING_ITEM_CHECKED, ChefStatFields.SHOPPING_ITEMS_CHECKED)
        } else {
            reverseChefProgress(ChefXpRewards.SHOPPING_ITEM_CHECKED, ChefStatFields.SHOPPING_ITEMS_CHECKED)
        }
    }

    override suspend fun removeManualShoppingItem(id: String) {
        removeManualShoppingItems(listOf(id))
    }

    suspend fun removeManualShoppingItems(ids: Collection<String>) {
        val cleanIds = ids.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (cleanIds.isEmpty()) return

        val manualMapPatch = mutableMapOf<String, Any>()
        cleanIds.forEach { id -> manualMapPatch[id] = FieldValue.delete() }
        val payload = mutableMapOf<String, Any>(
            "updatedAt" to System.currentTimeMillis(),
            "updatedBy" to currentUserTag()
        )
        attachLegacyManualMigrationIfNeeded(manualMapPatch, cleanIds, payload)
        payload["manualItemsMap"] = manualMapPatch

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)
    }

    override suspend fun clearCheckedShoppingItems(weekStart: LocalDate) {
        val weekIso = weekStart.toString()
        val currentWeek = LocalDate.now().startOfWeekMonday()
        val checkedManualIds = shoppingState.value.manualItems
            .filter { it.isChecked }
            .map { it.id }
            .toSet()

        val payload = mutableMapOf<String, Any>(
            "checkedKeysByWeek" to mapOf(weekIso to emptyList<String>()),
            "updatedAt" to System.currentTimeMillis(),
            "updatedBy" to currentUserTag()
        )
        if (weekStart == currentWeek) {
            payload["checkedKeys"] = emptyList<String>()
        }

        val manualMapPatch = mutableMapOf<String, Any>()
        checkedManualIds.forEach { id -> manualMapPatch[id] = FieldValue.delete() }
        attachLegacyManualMigrationIfNeeded(manualMapPatch, checkedManualIds, payload)
        if (manualMapPatch.isNotEmpty()) {
            payload["manualItemsMap"] = manualMapPatch
        }

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)
    }

    override suspend fun restoreShoppingSnapshot(
        weekStart: LocalDate,
        checkedKeys: Set<String>,
        manualItems: List<ManualShoppingItem>
    ) {
        val weekIso = weekStart.toString()
        val currentWeek = LocalDate.now().startOfWeekMonday()
        val payload = mutableMapOf<String, Any>(
            "checkedKeysByWeek" to mapOf(weekIso to checkedKeys.sorted()),
            "updatedAt" to System.currentTimeMillis(),
            "updatedBy" to currentUserTag()
        )
        if (weekStart == currentWeek) {
            payload["checkedKeys"] = checkedKeys.sorted()
        }

        val manualMapPatch = mutableMapOf<String, Any>()
        manualItems.forEach { item ->
            val id = item.id.trim()
            if (id.isNotEmpty()) {
                manualMapPatch[id] = FirestoreMappers.manualShoppingItemToFirestoreMap(item.copy(id = id))
            }
        }
        attachLegacyManualMigrationIfNeeded(manualMapPatch, emptySet(), payload)
        if (manualMapPatch.isNotEmpty()) {
            payload["manualItemsMap"] = manualMapPatch
        }

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener(::handleWriteError)
    }

    override suspend fun importSampleDishes(): Int {
        val now = System.currentTimeMillis()
        val userTag = currentUserTag()
        val seedSnapshot = MockSeedData.createSeedSnapshot()
        val existingIds = dishesState.value.map { it.id }.toSet()

        val dishesToImport = seedSnapshot.dishes
            .map { it.toDomain().copy(updatedAt = now, updatedBy = userTag) }
            .filter { it.id !in existingIds }

        val batch = firestore.batch()
        dishesToImport.forEach { dish ->
            batch.set(
                dishesCollection.document(dish.id),
                FirestoreMappers.dishToFirestoreMap(dish)
            )
        }

        val normalizedSeedPantryKeys = seedSnapshot.pantryIngredientKeys
            .map { key -> IngredientNameNormalizer.canonicalKey(key).ifBlank { key } }
            .filter { it.isNotBlank() }
            .distinct()
        if (normalizedSeedPantryKeys.isNotEmpty()) {
            batch.set(
                shoppingStateDoc,
                mapOf(
                    "pantryKeys" to FieldValue.arrayUnion(*normalizedSeedPantryKeys.toTypedArray()),
                    "updatedAt" to now,
                    "updatedBy" to userTag
                ),
                SetOptions.merge()
            )
        }

        if (dayPlansState.value.values.all { it.slots.isEmpty() }) {
            seedSnapshot.dayPlans.values.forEach { dto ->
                val domainPlan = dto.toDomain().copy(updatedAt = now, updatedBy = userTag)
                batch.set(
                    mealPlansCollection.document(domainPlan.date.toString()),
                    FirestoreMappers.dayPlanToFirestoreMap(domainPlan)
                )
            }
        }

        batch.commit().addOnFailureListener(::handleWriteError)
        return dishesToImport.size
    }

    override suspend fun recordSwipeVote(dishId: String, vote: SwipeVote) {
        val user = authRepository.getCurrentUserSnapshot() ?: return
        val myUid = user.uid
        val now = System.currentTimeMillis()
        val userTag = currentUserTag()
        val initials = user.initials()
        val currentVotes = swipeSessionState.value.votes
        val myPreviousVote = currentVotes[myUid]?.get(dishId)
        val partnerLiked = currentVotes.any { (uid, dishVotes) ->
            uid != myUid && dishVotes[dishId] == SwipeVote.LIKE
        }
        val isNewMatch = vote == SwipeVote.LIKE && myPreviousVote != SwipeVote.LIKE && partnerLiked
        val brokeExistingMatch = vote != SwipeVote.LIKE && myPreviousVote == SwipeVote.LIKE && partnerLiked

        swipeSessionDoc.update(
            mapOf(
                "votes.$myUid.$dishId" to vote.name,
                "participantInitials.$myUid" to initials,
                "updatedAt" to now,
                "updatedBy" to userTag
            )
        ).addOnFailureListener { error ->
            val firestoreEx = error as? FirebaseFirestoreException
            if (firestoreEx?.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                val fallback = mapOf(
                    "sessionId" to UUID.randomUUID().toString(),
                    "startedAt" to now,
                    "votes" to mapOf(myUid to mapOf(dishId to vote.name)),
                    "participantInitials" to mapOf(myUid to initials),
                    "updatedAt" to now,
                    "updatedBy" to userTag
                )
                swipeSessionDoc.set(fallback, SetOptions.merge())
                    .addOnFailureListener(::handleWriteError)
            } else {
                handleWriteError(error)
            }
        }
        if (isNewMatch) {
            awardChefProgress(ChefXpRewards.SWIPE_MATCH, ChefStatFields.MATCHES)
        } else if (brokeExistingMatch) {
            reverseChefProgress(ChefXpRewards.SWIPE_MATCH, ChefStatFields.MATCHES)
        }
    }

    override suspend fun undoSwipeVote(dishId: String) {
        val user = authRepository.getCurrentUserSnapshot() ?: return
        val myUid = user.uid
        val now = System.currentTimeMillis()
        val userTag = currentUserTag()
        val currentVotes = swipeSessionState.value.votes
        val myPreviousVote = currentVotes[myUid]?.get(dishId)
        val partnerLiked = currentVotes.any { (uid, dishVotes) ->
            uid != myUid && dishVotes[dishId] == SwipeVote.LIKE
        }
        val brokeExistingMatch = myPreviousVote == SwipeVote.LIKE && partnerLiked

        swipeSessionDoc.update(
            mapOf(
                "votes.$myUid.$dishId" to FieldValue.delete(),
                "updatedAt" to now,
                "updatedBy" to userTag
            )
        ).addOnFailureListener { error ->
            val firestoreEx = error as? FirebaseFirestoreException
            if (firestoreEx?.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                handleWriteError(error)
            }
        }
        if (brokeExistingMatch) {
            reverseChefProgress(ChefXpRewards.SWIPE_MATCH, ChefStatFields.MATCHES)
        }
    }

    override suspend fun resetSwipeSession() {
        val now = System.currentTimeMillis()
        val userTag = currentUserTag()
        val fresh = SwipeSession(
            sessionId = UUID.randomUUID().toString(),
            startedAt = now,
            votes = emptyMap(),
            updatedAt = now,
            updatedBy = userTag,
            participantInitials = emptyMap()
        )
        swipeSessionDoc.set(FirestoreMappers.swipeSessionToFirestoreMap(fresh))
            .addOnFailureListener(::handleWriteError)
    }

    private fun migrateLegacyShoppingArraysIfNeeded(rawData: Map<String, Any?>?) {
        val hasLegacyManual = FirestoreMappers.hasLegacyManualItems(rawData)
        val hasLegacyPantry = FirestoreMappers.hasLegacyPantryItems(rawData)
        if (!hasLegacyManual && !hasLegacyPantry) return

        val payload = mutableMapOf<String, Any>(
            "updatedAt" to System.currentTimeMillis(),
            "updatedBy" to currentUserTag()
        )
        if (hasLegacyManual) {
            val existingMapKeys = FirestoreMappers.parseManualItemsMapKeys(rawData)
            val unmigrated = FirestoreMappers.parseLegacyManualItemsOnly(rawData)
                .filter { it.id !in existingMapKeys }
            if (unmigrated.isNotEmpty()) {
                payload["manualItemsMap"] = unmigrated.associate { item ->
                    item.id to FirestoreMappers.manualShoppingItemToFirestoreMap(item)
                }
            }
            payload["manualItems"] = FieldValue.delete()
        }
        if (hasLegacyPantry) {
            val existingMapKeys = FirestoreMappers.parsePantryItemsMapKeys(rawData)
            val unmigrated = FirestoreMappers.parseLegacyPantryItemsOnly(rawData)
                .filter { it.key !in existingMapKeys }
            if (unmigrated.isNotEmpty()) {
                payload["pantryItemsMap"] = unmigrated.associate { item ->
                    item.key to FirestoreMappers.pantryItemToFirestoreMap(item)
                }
            }
            payload["pantryItems"] = FieldValue.delete()
        }

        shoppingStateDoc.set(payload, SetOptions.merge())
            .addOnFailureListener { error ->
                legacyMigrationTriggered.set(false)
                handleWriteError(error)
            }
    }

    private fun attachLegacyManualMigrationIfNeeded(
        manualMapPatch: MutableMap<String, Any>,
        deletedIds: Set<String>,
        payload: MutableMap<String, Any>
    ) {
        val unmigrated = legacyManualItemsRef.get() ?: return
        unmigrated.forEach { item ->
            if (item.id !in deletedIds && item.id !in manualMapPatch) {
                manualMapPatch[item.id] = FirestoreMappers.manualShoppingItemToFirestoreMap(item)
            }
        }
        payload["manualItems"] = FieldValue.delete()
    }

    private fun attachLegacyPantryMigrationIfNeeded(
        pantryMapPatch: MutableMap<String, Any>,
        deletedKeys: Set<String>,
        payload: MutableMap<String, Any>
    ) {
        val unmigrated = legacyPantryItemsRef.get() ?: return
        unmigrated.forEach { item ->
            if (item.key !in deletedKeys && item.key !in pantryMapPatch) {
                pantryMapPatch[item.key] = FirestoreMappers.pantryItemToFirestoreMap(item)
            }
        }
        payload["pantryItems"] = FieldValue.delete()
    }

    private fun currentUserTag(): String {
        val user = authRepository.getCurrentUserSnapshot()
        return user?.email ?: user?.uid ?: "unknown"
    }

    private fun markSourceActive(source: SyncSource) {
        listenerStatuses[source] = SyncStatus(SyncAccessStatus.ACTIVE)
        recomputeSyncStatus()
    }

    private fun handleWriteError(exception: Exception) {
        handleSourceError(SyncSource.WRITES, exception)
    }

    private fun handleSourceError(source: SyncSource, exception: Exception) {
        val firestoreEx = exception as? FirebaseFirestoreException
        val status = if (firestoreEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            SyncStatus(
                accessStatus = SyncAccessStatus.PERMISSION_DENIED,
                errorMessage = "Dieses Google-Konto ist nicht für den Haushalt freigeschaltet (PERMISSION_DENIED)."
            )
        } else {
            SyncStatus(
                accessStatus = SyncAccessStatus.ERROR,
                errorMessage = exception.localizedMessage ?: "Firestore-Synchronisation fehlgeschlagen."
            )
        }
        listenerStatuses[source] = status
        recomputeSyncStatus()
    }

    private fun recomputeSyncStatus() {
        _syncStatus.value = resolveAggregateSyncStatus(listenerStatuses.values)
    }

    companion object {
        internal data class ChefProgressDelta(
            val xpDelta: Int,
            val statField: String?,
            val statDelta: Int
        )

        internal fun computeSafeReversalDelta(
            currentProfile: ChefProfile?,
            requestedXpDeduction: Int,
            statField: String?,
            requestedStatDeduction: Int = 1
        ): ChefProgressDelta {
            val profile = currentProfile ?: return ChefProgressDelta(0, null, 0)
            val safeCurrentXp = profile.xp.coerceAtLeast(0)
            val clampedXpDeduction = requestedXpDeduction.coerceAtLeast(0).coerceAtMost(safeCurrentXp)

            val clampedStatDeduction = if (!statField.isNullOrBlank() && requestedStatDeduction > 0) {
                val currentStatValue = when (statField) {
                    ChefStatFields.MEALS_PLANNED -> profile.mealsPlannedCount
                    ChefStatFields.LEFTOVERS_SAVED -> profile.leftoversSavedCount
                    ChefStatFields.MATCHES -> profile.matchesCount
                    ChefStatFields.RECIPES_CREATED -> profile.recipesCreatedCount
                    ChefStatFields.SHOPPING_ITEMS_CHECKED -> profile.shoppingItemsCheckedCount
                    ChefStatFields.COOKING_SESSIONS_COMPLETED -> profile.cookingSessionsCompletedCount
                    else -> 0
                }.coerceAtLeast(0)
                requestedStatDeduction.coerceAtMost(currentStatValue)
            } else {
                0
            }

            return ChefProgressDelta(
                xpDelta = -clampedXpDeduction,
                statField = if (clampedStatDeduction > 0) statField else null,
                statDelta = -clampedStatDeduction
            )
        }

        internal enum class IncrementalChangeType {
            ADDED,
            MODIFIED,
            REMOVED
        }

        internal data class IncrementalDocChange<T>(
            val id: String,
            val type: IncrementalChangeType,
            val parsedValue: T?
        )

        private fun DocumentChange.Type.toIncrementalType(): IncrementalChangeType = when (this) {
            DocumentChange.Type.ADDED -> IncrementalChangeType.ADDED
            DocumentChange.Type.MODIFIED -> IncrementalChangeType.MODIFIED
            DocumentChange.Type.REMOVED -> IncrementalChangeType.REMOVED
        }

        internal fun <T> applyIncrementalChanges(
            cache: MutableMap<String, T>,
            initialized: Boolean,
            changes: List<IncrementalDocChange<T>>
        ): Boolean {
            if (initialized && changes.isEmpty()) {
                return false
            }
            for (change in changes) {
                when (change.type) {
                    IncrementalChangeType.ADDED,
                    IncrementalChangeType.MODIFIED -> {
                        val value = change.parsedValue
                        if (value != null) {
                            cache[change.id] = value
                        } else {
                            cache.remove(change.id)
                        }
                    }
                    IncrementalChangeType.REMOVED -> {
                        cache.remove(change.id)
                    }
                }
            }
            return true
        }

        internal fun resolveAggregateSyncStatus(statuses: Collection<SyncStatus>): SyncStatus =
            statuses.firstOrNull { it.accessStatus == SyncAccessStatus.PERMISSION_DENIED }
                ?: statuses.firstOrNull { it.accessStatus == SyncAccessStatus.ERROR }
                ?: SyncStatus(SyncAccessStatus.ACTIVE)
        internal fun applyPantryCheckToState(
            current: ShoppingStateData,
            weekStart: LocalDate,
            currentWeek: LocalDate,
            checkedKeysToAdd: Set<String>,
            pantryKeysToAdd: Set<String>
        ): ShoppingStateData {
            val cleanCheckedToAdd = checkedKeysToAdd
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

            val weekIso = weekStart.toString()
            val updatedWeekSet = current.checkedKeysForWeek(weekStart, currentWeek) + cleanCheckedToAdd
            val updatedCheckedMap = if (cleanCheckedToAdd.isNotEmpty()) {
                current.checkedKeysByWeek.toMutableMap().apply {
                    if (current.checkedKeysByWeek.isEmpty() && current.checkedKeys.isNotEmpty() && weekStart != currentWeek) {
                        put(currentWeek.toString(), current.checkedKeys)
                    }
                    put(weekIso, updatedWeekSet)
                }
            } else {
                current.checkedKeysByWeek
            }

            val normalizedPantryToAdd = pantryKeysToAdd
                .map { raw ->
                    IngredientNameNormalizer.canonicalKey(raw)
                        .ifBlank { raw.trim().lowercase(Locale.GERMAN) }
                }
                .filter { it.isNotBlank() }
                .toSet()

            return current.copy(
                checkedKeys = if (cleanCheckedToAdd.isNotEmpty() && weekStart == currentWeek) {
                    updatedWeekSet
                } else {
                    current.checkedKeys
                },
                checkedKeysByWeek = updatedCheckedMap,
                pantryKeys = current.pantryKeys + normalizedPantryToAdd
            )
        }

        internal fun applyPastMealConsumption(
            current: ShoppingStateData,
            dayPlans: Map<LocalDate, DayPlan>,
            dishesById: Map<String, Dish>,
            today: LocalDate = LocalDate.now(),
            retentionDays: Long = 60L
        ): ShoppingStateData {
            val cutoffDate = today.minusDays(retentionDays)

            val prunedConsumed = current.consumedMealSlots.filterTo(LinkedHashSet()) { slotKey ->
                val datePart = slotKey.substringBefore("_")
                val parsed = runCatching { LocalDate.parse(datePart) }.getOrNull()
                parsed != null && !parsed.isBefore(cutoffDate)
            }

            val workingItems = current.pantryItems.associateBy { item ->
                IngredientNameNormalizer.canonicalKey(item.key)
                    .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                    .ifBlank { item.key.trim().lowercase(Locale.GERMAN) }
            }.toMutableMap()

            val pastPlans = dayPlans.values
                .filter { it.date.isBefore(today) && !it.date.isBefore(cutoffDate) }
                .sortedBy { it.date }

            var anySlotConsumed = false
            for (plan in pastPlans) {
                for (slotType in plan.date.slotsForDay()) {
                    val mealSlot = plan.slots[slotType] ?: continue
                    if (mealSlot.isLeftover) continue
                    val slotKey = "${plan.date}_${slotType.name}"
                    if (slotKey in prunedConsumed) continue

                    val dish = dishesById[mealSlot.dishId] ?: continue
                    val multiplier = mealSlot.portionMultiplier.takeIf { it > 0.0 } ?: 1.0

                    for (ingredient in dish.ingredients) {
                        val canonicalKey = IngredientNameNormalizer.canonicalKey(ingredient.name)
                            .ifBlank { ingredient.normalizedKey }
                        if (canonicalKey.isBlank()) continue

                        val matchedEntry = workingItems[canonicalKey]?.let { canonicalKey to it }
                            ?: workingItems.entries.firstOrNull { (pantryKey, _) ->
                                IngredientNameNormalizer.matchesPantryKey(ingredient.name, pantryKey)
                            }?.toPair()
                            ?: continue
                        val (matchedKey, pantryItem) = matchedEntry
                        if (pantryItem.isStaple) continue

                        val delta = computeDeductionDelta(
                            pantryItem = pantryItem,
                            ingredientAmount = ingredient.amount,
                            ingredientUnit = ingredient.unit,
                            portionMultiplier = multiplier
                        )
                        if (delta > 0.0) {
                            val rawNew = maxOf(0.0, pantryItem.quantity - delta)
                            val newQty = if (rawNew < 1e-6) 0.0 else rawNew
                            workingItems[matchedKey] = pantryItem.copy(quantity = newQty)
                        }
                    }

                    prunedConsumed.add(slotKey)
                    anySlotConsumed = true
                }
            }

            if (!anySlotConsumed && prunedConsumed == current.consumedMealSlots) {
                return current
            }

            val depletedKeys = workingItems.values
                .filter { !it.isStaple && it.quantity <= 0.0 }
                .map { it.key }
                .toSet()

            val updatedPantryKeys = current.pantryKeys.filterNotTo(LinkedHashSet()) { key ->
                val canonical = IngredientNameNormalizer.canonicalKey(key)
                    .ifBlank { key.trim().lowercase(Locale.GERMAN) }
                canonical in depletedKeys
            }

            return current.copy(
                pantryItems = workingItems.values.toList(),
                pantryKeys = updatedPantryKeys,
                consumedMealSlots = prunedConsumed
            )
        }

        private fun computeDeductionDelta(
            pantryItem: PantryItem,
            ingredientAmount: String,
            ingredientUnit: String,
            portionMultiplier: Double
        ): Double {
            val pantryUnit = PantryQuantityUtils.normalizeUnit(pantryItem.unit)
            val ingUnit = PantryQuantityUtils.normalizeUnit(ingredientUnit)
            val parsedAmount = IngredientAmountUtils.parseNumber(ingredientAmount)

            if (PantryQuantityUtils.isWeightUnit(pantryUnit) &&
                PantryQuantityUtils.isWeightUnit(ingUnit) &&
                parsedAmount != null
            ) {
                val grams = parsedAmount * portionMultiplier * PantryQuantityUtils.weightFactorToGrams(ingUnit)
                return grams / PantryQuantityUtils.weightFactorToGrams(pantryUnit)
            }

            if (PantryQuantityUtils.isVolumeUnit(pantryUnit) &&
                PantryQuantityUtils.isVolumeUnit(ingUnit) &&
                parsedAmount != null
            ) {
                val ml = parsedAmount * portionMultiplier * PantryQuantityUtils.volumeFactorToMl(ingUnit)
                return ml / PantryQuantityUtils.volumeFactorToMl(pantryUnit)
            }

            if (pantryUnit == ingUnit) {
                return (parsedAmount ?: 1.0) * portionMultiplier
            }

            if (PantryQuantityUtils.isCountableUnit(pantryUnit)) {
                return 1.0 * portionMultiplier
            }

            return 0.0
        }
    }
}
