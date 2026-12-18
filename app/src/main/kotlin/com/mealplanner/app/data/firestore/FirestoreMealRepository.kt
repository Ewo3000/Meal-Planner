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
import java.util.concurrent.atomic.AtomicBoolean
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
                    val currentWeek = LocalDate.now().startOfWeekMonday()
                    val diff = localCache.mirrorFromFirestore(
                        dishes = payload.dishes,
                        dayPlans = payload.plans,
                        checkedKeys = payload.shopping.checkedKeysForWeek(currentWeek, currentWeek),
                        checkedKeysByWeek = payload.shopping.checkedKeysByWeek,
                        pantryKeys = payload.shopping.pantryKeys,
                        manualItems = payload.shopping.manualItems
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
        val registration = dishesCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                markSyncActive()
                val parsed = snapshot.documents.mapNotNull { doc ->
                    doc.data?.let { FirestoreMappers.dishFromFirestoreMap(doc.id, it) }
                }
                trySend(parsed)
            }
        }
        awaitClose { registration.remove() }
    }

    private fun observeDayPlans(): Flow<Map<LocalDate, DayPlan>> = callbackFlow {
        var isInitialSnapshot = true
        val registration = mealPlansCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                markSyncActive()
                val parsed = snapshot.documents
                    .mapNotNull { doc ->
                        doc.data?.let { FirestoreMappers.dayPlanFromFirestoreMap(doc.id, it) }
                    }
                    .associateBy { it.date }
                if (isInitialSnapshot) {
                    isInitialSnapshot = false
                } else {
                    val myUid = authRepository.getCurrentUserSnapshot()?.uid
                    val myTag = currentUserTag()
                    val now = System.currentTimeMillis()
                    val changedByPartner = snapshot.documentChanges
                        .filter { it.type != DocumentChange.Type.REMOVED }
                        .mapNotNull { change ->
                            FirestoreMappers.dayPlanFromFirestoreMap(change.document.id, change.document.data)
                        }
                        .filter { changedPlan ->
                            if (changedPlan.updatedBy == myTag) return@filter false
                            val partnerSlotUpdated = myUid != null && changedPlan.slots.values.any { slot ->
                                slot.updatedByUserId != null && slot.updatedByUserId != myUid
                            }
                            val partnerDocUpdated = changedPlan.updatedBy != myTag && changedPlan.updatedBy != "firestore"
                            partnerSlotUpdated || partnerDocUpdated
                        }
                        .map { it.date }
                    if (changedByPartner.isNotEmpty()) {
                        _partnerUpdatedDates.value = _partnerUpdatedDates.value.toMutableMap().apply {
                            changedByPartner.forEach { put(it, now) }
                        }
                    }
                }
                trySend(parsed)
            }
        }
        awaitClose { registration.remove() }
    }

    private fun observeShoppingState(): Flow<ShoppingStateData> = callbackFlow {
        val registration = shoppingStateDoc.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                markSyncActive()
                trySend(FirestoreMappers.shoppingStateFromFirestoreMap(snapshot.data))
            }
        }
        awaitClose { registration.remove() }
    }

    private fun observeSwipeSession(): Flow<SwipeSession> = callbackFlow {
        val registration = swipeSessionDoc.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                markSyncActive()
                trySend(FirestoreMappers.swipeSessionFromFirestoreMap(snapshot.data))
            }
        }
        awaitClose { registration.remove() }
    }

    private fun observeMemberProfiles(currentUser: AuthUser): Flow<List<ChefProfile>> = callbackFlow {
        var initializedProfile = false
        val registration = memberProfilesCollection.addSnapshotListener { snapshot, error ->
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
        if (!statField.isNullOrBlank()) {
            updates[statField] = FieldValue.increment(1L)
        }
        memberProfilesCollection.document(user.uid)
            .set(updates, SetOptions.merge())
    }

    override fun retrySync() {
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

        val existingPlan = dayPlansState.value[date] ?: DayPlan(date = date)
        val primaryMealSlot = MealSlot(
            dishId = dishId,
            isLeftover = isLeftover,
            updatedByUserId = currentUser?.uid,
            updatedByInitials = userInitials,
            updatedAt = now,
            portionMultiplier = if (isLeftover) 1.0 else sanitizedMultiplier
        )
        val updatedSlots = existingPlan.slots.toMutableMap().apply {
            put(slot, primaryMealSlot)
        }
        val updatedPlan = existingPlan.copy(
            slots = updatedSlots,
            updatedAt = now,
            updatedBy = userTag
        )

        val batch = firestore.batch()
        batch.set(
            mealPlansCollection.document(dateIso),
            FirestoreMappers.dayPlanToFirestoreMap(updatedPlan)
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
            val updatedNextSlots = existingNextPlan.slots.toMutableMap().apply {
                put(targetNextSlot, leftoverMealSlot)
            }
            val updatedNextPlan = existingNextPlan.copy(
                slots = updatedNextSlots,
                updatedAt = now,
                updatedBy = userTag
            )
            batch.set(
                mealPlansCollection.document(nextDate.toString()),
                FirestoreMappers.dayPlanToFirestoreMap(updatedNextPlan)
            )
        }

        if (!date.isAfter(today)) {
            val existingDish = dishesState.value.firstOrNull { it.id == dishId }
            val existingDate = existingDish?.lastEatenDate
            if (existingDish != null && (existingDate == null || date.isAfter(existingDate))) {
                val updatedDish = existingDish.copy(
                    lastEatenDate = date,
                    updatedAt = now,
                    updatedBy = userTag
                )
                batch.set(
                    dishesCollection.document(dishId),
                    FirestoreMappers.dishToFirestoreMap(updatedDish)
                )
            }
        }

        batch.commit().addOnFailureListener(::handleFirestoreError)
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
        val updatedPlan = existingPlan.copy(
            slots = existingPlan.slots + (slot to updatedSlot),
            updatedAt = now,
            updatedBy = userTag
        )
        mealPlansCollection.document(date.toString())
            .set(FirestoreMappers.dayPlanToFirestoreMap(updatedPlan))
            .addOnFailureListener(::handleFirestoreError)
    }

    override suspend fun assignBatchSlots(assignments: Map<SlotRef, Pair<String, Boolean>>) {
        if (assignments.isEmpty()) return
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val currentUser = authRepository.getCurrentUserSnapshot()
        val userTag = currentUserTag()
        val userInitials = currentUser?.initials()

        val workingPlans = dayPlansState.value.toMutableMap()
        val touchedDates = linkedSetOf<LocalDate>()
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
            touchedDates.add(slotRef.date)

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
                touchedDates.add(nextDate)
            }
        }

        val batch = firestore.batch()
        touchedDates.forEach { date ->
            workingPlans[date]?.let { plan ->
                batch.set(
                    mealPlansCollection.document(date.toString()),
                    FirestoreMappers.dayPlanToFirestoreMap(plan)
                )
            }
        }
        dishLastEatenUpdates.forEach { (dishId, date) ->
            val existingDish = dishesState.value.firstOrNull { it.id == dishId } ?: return@forEach
            val existingDate = existingDish.lastEatenDate
            if (existingDate == null || date.isAfter(existingDate)) {
                batch.set(
                    dishesCollection.document(dishId),
                    FirestoreMappers.dishToFirestoreMap(
                        existingDish.copy(lastEatenDate = date, updatedAt = now, updatedBy = userTag)
                    )
                )
            }
        }
        batch.commit().addOnFailureListener(::handleFirestoreError)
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
            val mergedSlots = existingTarget.slots.toMutableMap()
            var dayChanged = false

            for (slotType in targetDate.slotsForDay()) {
                val sourceSlot = sourcePlan.slots[slotType] ?: continue
                if (mergedSlots[slotType] == null) {
                    mergedSlots[slotType] = sourceSlot.copy(
                        updatedByUserId = currentUser?.uid,
                        updatedByInitials = userInitials,
                        updatedAt = now
                    )
                    dayChanged = true
                    copiedCount++
                }
            }

            if (dayChanged) {
                val updatedTarget = existingTarget.copy(
                    slots = mergedSlots,
                    updatedAt = now,
                    updatedBy = userTag
                )
                batch.set(
                    mealPlansCollection.document(targetDate.toString()),
                    FirestoreMappers.dayPlanToFirestoreMap(updatedTarget)
                )
            }
        }

        if (copiedCount > 0) {
            batch.commit().addOnFailureListener(::handleFirestoreError)
        }
        return copiedCount
    }

    override suspend fun clearSlot(date: LocalDate, slot: MealSlotType) {
        val existingPlan = dayPlansState.value[date] ?: return
        if (slot !in existingPlan.slots) return

        val now = System.currentTimeMillis()
        val userTag = currentUserTag()
        val updatedSlots = existingPlan.slots.toMutableMap().apply { remove(slot) }
        val docRef = mealPlansCollection.document(date.toString())

        if (updatedSlots.isEmpty()) {
            docRef.delete().addOnFailureListener(::handleFirestoreError)
        } else {
            val updatedPlan = existingPlan.copy(
                slots = updatedSlots,
                updatedAt = now,
                updatedBy = userTag
            )
            docRef.set(FirestoreMappers.dayPlanToFirestoreMap(updatedPlan))
                .addOnFailureListener(::handleFirestoreError)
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
            docRef.delete().addOnFailureListener(::handleFirestoreError)
        } else {
            docRef.set(FirestoreMappers.dayPlanToFirestoreMap(plan))
                .addOnFailureListener(::handleFirestoreError)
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

        batch.commit().addOnFailureListener(::handleFirestoreError)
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

        val batch = firestore.batch()
        batch.set(
            dishesCollection.document(resolvedDish.id),
            FirestoreMappers.dishToFirestoreMap(resolvedDish)
        )

        if (newBasicKeys.isNotEmpty()) {
            val currentShopping = shoppingState.value
            val updatedShopping = currentShopping.copy(
                pantryKeys = currentShopping.pantryKeys + newBasicKeys
            )
            batch.set(
                shoppingStateDoc,
                FirestoreMappers.shoppingStateToFirestoreMap(updatedShopping, now, userTag),
                SetOptions.merge()
            )
        }

        batch.commit().addOnFailureListener(::handleFirestoreError)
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
            .addOnFailureListener(::handleFirestoreError)
    }

    override suspend fun deleteDish(dishId: String) {
        val now = System.currentTimeMillis()
        val userTag = currentUserTag()
        val batch = firestore.batch()

        batch.delete(dishesCollection.document(dishId))

        dayPlansState.value.values.forEach { plan ->
            val filteredSlots = plan.slots.filterValues { it.dishId != dishId }
            if (filteredSlots.size != plan.slots.size) {
                val docRef = mealPlansCollection.document(plan.date.toString())
                if (filteredSlots.isEmpty()) {
                    batch.delete(docRef)
                } else {
                    val updated = plan.copy(
                        slots = filteredSlots,
                        updatedAt = now,
                        updatedBy = userTag
                    )
                    batch.set(docRef, FirestoreMappers.dayPlanToFirestoreMap(updated))
                }
            }
        }

        batch.commit().addOnFailureListener(::handleFirestoreError)
    }

    override suspend fun toggleShoppingItemChecked(key: String, weekStart: LocalDate) {
        val weekIso = weekStart.toString()
        val currentWeek = LocalDate.now().startOfWeekMonday()
        val wasChecked = shoppingState.value.checkedKeysForWeek(weekStart, currentWeek).contains(key)
        updateShoppingState { current ->
            val currentWeekSet = current.checkedKeysForWeek(weekStart, currentWeek)
            val updatedWeekSet = currentWeekSet.toMutableSet().apply {
                if (contains(key)) remove(key) else add(key)
            }
            val updatedMap = current.checkedKeysByWeek.toMutableMap().apply {
                if (current.checkedKeysByWeek.isEmpty() && current.checkedKeys.isNotEmpty() && weekStart != currentWeek) {
                    put(currentWeek.toString(), current.checkedKeys)
                }
                put(weekIso, updatedWeekSet)
            }
            current.copy(
                checkedKeys = if (weekStart == currentWeek) updatedWeekSet else current.checkedKeys,
                checkedKeysByWeek = updatedMap
            )
        }
        if (!wasChecked) {
            awardChefProgress(ChefXpRewards.SHOPPING_ITEM_CHECKED, ChefStatFields.SHOPPING_ITEMS_CHECKED)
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

        updateShoppingState { current ->
            val matchingKeys = current.pantryKeys.filter { existing ->
                existing == normalizedKey ||
                    existing == canonicalTarget ||
                    existing in relatedDishRawKeys ||
                    IngredientNameNormalizer.canonicalKey(existing) == canonicalTarget
            }.toSet()
            val hasStructuredMatch = current.pantryItems.any { item ->
                val itemCanonical = IngredientNameNormalizer.canonicalKey(item.key)
                    .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                item.key == normalizedKey ||
                    itemCanonical == canonicalTarget ||
                    item.key in relatedDishRawKeys
            }
            val shouldRemove = matchingKeys.isNotEmpty() || hasStructuredMatch
            val updatedKeys = current.pantryKeys.toMutableSet().apply {
                if (shouldRemove) {
                    removeAll(matchingKeys)
                } else {
                    add(canonicalTarget)
                }
            }
            val updatedItems = if (shouldRemove) {
                current.pantryItems.filterNot { item ->
                    val itemCanonical = IngredientNameNormalizer.canonicalKey(item.key)
                        .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                    item.key == normalizedKey ||
                        itemCanonical == canonicalTarget ||
                        item.key in relatedDishRawKeys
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
                current.pantryItems + PantryItem(
                    key = canonicalTarget,
                    name = displayName,
                    quantity = 1.0,
                    unit = "",
                    isStaple = true
                )
            }
            current.copy(
                pantryKeys = updatedKeys,
                pantryItems = updatedItems
            )
        }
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

        updateShoppingState { current ->
            val filteredItems = current.pantryItems.filterNot { item ->
                val existingCanonical = IngredientNameNormalizer.canonicalKey(item.key)
                    .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                existingCanonical == canonicalKey || item.key == canonicalKey
            }
            val newItem = PantryItem(
                key = canonicalKey,
                name = cleanName,
                quantity = if (isStaple) maxOf(1.0, sanitizedQty) else sanitizedQty,
                unit = cleanUnit,
                isStaple = isStaple
            )
            val updatedKeys = syncPantryKeysForEntry(
                existingKeys = current.pantryKeys,
                canonicalKey = canonicalKey,
                isPresent = isStaple || sanitizedQty > 0.0
            )
            current.copy(
                pantryItems = filteredItems + newItem,
                pantryKeys = updatedKeys
            )
        }
    }

    override suspend fun adjustPantryItemQuantity(key: String, delta: Double) {
        val canonicalTarget = IngredientNameNormalizer.canonicalKey(key)
            .ifBlank { key.trim().lowercase(Locale.GERMAN) }
        if (canonicalTarget.isBlank()) return

        updateShoppingState { current ->
            val resolved = current.resolvedPantryItems()
            val targetItem = resolved.firstOrNull { item ->
                val itemCanonical = IngredientNameNormalizer.canonicalKey(item.key)
                    .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                item.key == key || itemCanonical == canonicalTarget
            } ?: return@updateShoppingState current

            val rawNewQty = maxOf(0.0, targetItem.quantity + delta)
            val newQty = if (rawNewQty < 1e-6) 0.0 else rawNewQty
            val updatedItem = targetItem.copy(key = canonicalTarget, quantity = newQty)

            val filteredItems = current.pantryItems.filterNot { item ->
                val itemCanonical = IngredientNameNormalizer.canonicalKey(item.key)
                    .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                item.key == key || itemCanonical == canonicalTarget
            }
            val updatedKeys = syncPantryKeysForEntry(
                existingKeys = current.pantryKeys,
                canonicalKey = canonicalTarget,
                isPresent = updatedItem.isStaple || newQty > 0.0
            )
            current.copy(
                pantryItems = filteredItems + updatedItem,
                pantryKeys = updatedKeys
            )
        }
    }

    override suspend fun removePantryItem(key: String) {
        val canonicalTarget = IngredientNameNormalizer.canonicalKey(key)
            .ifBlank { key.trim().lowercase(Locale.GERMAN) }
        if (canonicalTarget.isBlank()) return

        updateShoppingState { current ->
            val updatedItems = current.pantryItems.filterNot { item ->
                val itemCanonical = IngredientNameNormalizer.canonicalKey(item.key)
                    .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                item.key == key || itemCanonical == canonicalTarget
            }
            val updatedKeys = syncPantryKeysForEntry(
                existingKeys = current.pantryKeys,
                canonicalKey = canonicalTarget,
                isPresent = false
            )
            current.copy(
                pantryItems = updatedItems,
                pantryKeys = updatedKeys
            )
        }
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
        val preview = applyPastMealConsumption(
            current = currentShopping,
            dayPlans = dayPlans,
            dishesById = dishesById
        )
        if (preview == currentShopping) return
        if (!isProcessingConsumption.compareAndSet(false, true)) return

        val userTag = currentUserTag()
        firestore.runTransaction { tx ->
            val snapshot = tx.get(shoppingStateDoc)
            val latest = FirestoreMappers.shoppingStateFromFirestoreMap(snapshot.data)
            val updated = applyPastMealConsumption(
                current = latest,
                dayPlans = dayPlans,
                dishesById = dishesById
            )
            if (updated != latest) {
                tx.set(
                    shoppingStateDoc,
                    FirestoreMappers.shoppingStateToFirestoreMap(
                        state = updated,
                        updatedAt = System.currentTimeMillis(),
                        updatedBy = userTag
                    ),
                    SetOptions.merge()
                )
            }
            null
        }.addOnCompleteListener {
            isProcessingConsumption.set(false)
        }.addOnFailureListener(::handleFirestoreError)
    }

    private fun syncPantryKeysForEntry(
        existingKeys: Set<String>,
        canonicalKey: String,
        isPresent: Boolean
    ): Set<String> {
        val filtered = existingKeys.filterNot { existing ->
            existing == canonicalKey || IngredientNameNormalizer.canonicalKey(existing) == canonicalKey
        }.toMutableSet()
        if (isPresent) {
            filtered.add(canonicalKey)
        }
        return filtered
    }

    override suspend fun applyPantryCheckBatch(
        weekStart: LocalDate,
        checkedKeysToAdd: Set<String>,
        pantryKeysToAdd: Set<String>
    ) {
        if (checkedKeysToAdd.isEmpty() && pantryKeysToAdd.isEmpty()) return
        val currentWeek = LocalDate.now().startOfWeekMonday()
        updateShoppingState { current ->
            applyPantryCheckToState(
                current = current,
                weekStart = weekStart,
                currentWeek = currentWeek,
                checkedKeysToAdd = checkedKeysToAdd,
                pantryKeysToAdd = pantryKeysToAdd
            )
        }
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
        updateShoppingState { current ->
            val combinedRecent = (valid.map { it.first } + current.recentManualExtras)
                .distinctBy { it.lowercase() }
                .take(12)
            current.copy(
                manualItems = current.manualItems + newItems,
                recentManualExtras = combinedRecent
            )
        }
    }

    override suspend fun addDishIngredientsToShoppingList(
        dish: Dish,
        portionMultiplier: Double
    ): Int {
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

        if (newItems.isEmpty()) return 0

        updateShoppingState { current ->
            current.copy(manualItems = current.manualItems + newItems)
        }
        return newItems.size
    }

    override suspend fun toggleManualShoppingItem(id: String) {
        val wasChecked = shoppingState.value.manualItems.firstOrNull { it.id == id }?.isChecked ?: false
        updateShoppingState { current ->
            current.copy(
                manualItems = current.manualItems.map { item ->
                    if (item.id == id) item.copy(isChecked = !item.isChecked) else item
                }
            )
        }
        if (!wasChecked) {
            awardChefProgress(ChefXpRewards.SHOPPING_ITEM_CHECKED, ChefStatFields.SHOPPING_ITEMS_CHECKED)
        }
    }

    override suspend fun removeManualShoppingItem(id: String) {
        updateShoppingState { current ->
            current.copy(manualItems = current.manualItems.filterNot { it.id == id })
        }
    }

    override suspend fun clearCheckedShoppingItems(weekStart: LocalDate) {
        val weekIso = weekStart.toString()
        val currentWeek = LocalDate.now().startOfWeekMonday()
        updateShoppingState { current ->
            val updatedMap = current.checkedKeysByWeek.toMutableMap().apply {
                put(weekIso, emptySet())
            }
            current.copy(
                checkedKeys = if (weekStart == currentWeek) emptySet() else current.checkedKeys,
                checkedKeysByWeek = updatedMap,
                manualItems = current.manualItems.filterNot { it.isChecked }
            )
        }
    }

    override suspend fun restoreShoppingSnapshot(
        weekStart: LocalDate,
        checkedKeys: Set<String>,
        manualItems: List<ManualShoppingItem>
    ) {
        val weekIso = weekStart.toString()
        val currentWeek = LocalDate.now().startOfWeekMonday()
        updateShoppingState { current ->
            val updatedMap = current.checkedKeysByWeek.toMutableMap().apply {
                put(weekIso, checkedKeys)
            }
            current.copy(
                checkedKeys = if (weekStart == currentWeek) checkedKeys else current.checkedKeys,
                checkedKeysByWeek = updatedMap,
                manualItems = manualItems
            )
        }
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

        val currentShopping = shoppingState.value
        val normalizedSeedPantryKeys = seedSnapshot.pantryIngredientKeys
            .map { key -> IngredientNameNormalizer.canonicalKey(key).ifBlank { key } }
            .filter { it.isNotBlank() }
        val mergedPantry = currentShopping.pantryKeys + normalizedSeedPantryKeys
        if (mergedPantry != currentShopping.pantryKeys || currentShopping.pantryKeys.isEmpty()) {
            batch.set(
                shoppingStateDoc,
                FirestoreMappers.shoppingStateToFirestoreMap(
                    state = currentShopping.copy(pantryKeys = mergedPantry),
                    updatedAt = now,
                    updatedBy = userTag
                ),
                SetOptions.merge()
            )
        }

        if (dayPlansState.value.isEmpty()) {
            seedSnapshot.dayPlans.values.forEach { dto ->
                val domainPlan = dto.toDomain().copy(updatedAt = now, updatedBy = userTag)
                batch.set(
                    mealPlansCollection.document(domainPlan.date.toString()),
                    FirestoreMappers.dayPlanToFirestoreMap(domainPlan)
                )
            }
        }

        batch.commit().addOnFailureListener(::handleFirestoreError)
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
                    .addOnFailureListener(::handleFirestoreError)
            } else {
                handleFirestoreError(error)
            }
        }
        if (isNewMatch) {
            awardChefProgress(ChefXpRewards.SWIPE_MATCH, ChefStatFields.MATCHES)
        }
    }

    override suspend fun undoSwipeVote(dishId: String) {
        val user = authRepository.getCurrentUserSnapshot() ?: return
        val myUid = user.uid
        val now = System.currentTimeMillis()
        val userTag = currentUserTag()

        swipeSessionDoc.update(
            mapOf(
                "votes.$myUid.$dishId" to FieldValue.delete(),
                "updatedAt" to now,
                "updatedBy" to userTag
            )
        ).addOnFailureListener { error ->
            val firestoreEx = error as? FirebaseFirestoreException
            if (firestoreEx?.code != FirebaseFirestoreException.Code.NOT_FOUND) {
                handleFirestoreError(error)
            }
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
            .addOnFailureListener(::handleFirestoreError)
    }

    private fun updateShoppingState(transform: (ShoppingStateData) -> ShoppingStateData) {
        val userTag = currentUserTag()
        firestore.runTransaction { tx ->
            val snapshot = tx.get(shoppingStateDoc)
            val current = FirestoreMappers.shoppingStateFromFirestoreMap(snapshot.data)
            val updated = transform(current)
            val now = System.currentTimeMillis()
            tx.set(
                shoppingStateDoc,
                FirestoreMappers.shoppingStateToFirestoreMap(updated, now, userTag),
                SetOptions.merge()
            )
            null
        }.addOnFailureListener(::handleFirestoreError)
    }

    private fun currentUserTag(): String {
        val user = authRepository.getCurrentUserSnapshot()
        return user?.email ?: user?.uid ?: "unknown"
    }

    private fun markSyncActive() {
        if (_syncStatus.value.accessStatus != SyncAccessStatus.ACTIVE) {
            _syncStatus.value = SyncStatus(SyncAccessStatus.ACTIVE)
        }
    }

    private fun handleFirestoreError(exception: Exception) {
        val firestoreEx = exception as? FirebaseFirestoreException
        if (firestoreEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            _syncStatus.value = SyncStatus(
                accessStatus = SyncAccessStatus.PERMISSION_DENIED,
                errorMessage = "Dieses Google-Konto ist nicht für den Haushalt freigeschaltet (PERMISSION_DENIED)."
            )
        } else {
            _syncStatus.value = SyncStatus(
                accessStatus = SyncAccessStatus.ERROR,
                errorMessage = exception.localizedMessage ?: "Firestore-Synchronisation fehlgeschlagen."
            )
        }
    }

    companion object {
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
