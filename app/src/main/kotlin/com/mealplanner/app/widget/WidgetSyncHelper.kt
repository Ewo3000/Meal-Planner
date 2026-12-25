package com.mealplanner.app.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.mealplanner.app.MealPlannerApplication
import com.mealplanner.app.data.firestore.FirestoreMappers
import com.mealplanner.app.data.firestore.FirestorePaths
import com.mealplanner.app.data.local.LocalMealCache
import com.mealplanner.app.data.local.WidgetCacheDiff
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.startOfWeekMonday
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

object WidgetSyncHelper {

    private const val PLAN_WINDOW_PAST_DAYS = 7L
    private const val PLAN_WINDOW_FUTURE_DAYS = 14L
    private const val FIRESTORE_WHERE_IN_CHUNK_SIZE = 10

    fun formatMealTitle(name: String?, isLeftover: Boolean): String? {
        val trimmed = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (isLeftover) "Reste: $trimmed" else trimmed
    }

    internal fun widgetPlanDateRange(today: LocalDate = LocalDate.now()): Pair<String, String> =
        today.minusDays(PLAN_WINDOW_PAST_DAYS).toString() to today.plusDays(PLAN_WINDOW_FUTURE_DAYS).toString()

    internal fun collectReferencedDishIds(dayPlans: Map<LocalDate, DayPlan>): List<String> =
        dayPlans.values
            .asSequence()
            .flatMap { it.slots.values.asSequence() }
            .map { it.dishId.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        runCatching { MealPlannerWidget().updateAll(appContext) }
        runCatching { WeeklyOverviewWidget().updateAll(appContext) }
        runCatching { ShoppingListWidget().updateAll(appContext) }
    }

    suspend fun syncFromFirestoreAndRefreshWidgets(
        context: Context,
        forceRefresh: Boolean = false
    ) {
        val appContext = context.applicationContext
        val app = appContext as? MealPlannerApplication
        if (!forceRefresh && app?.shouldSkipBackgroundWidgetSync() == true) {
            return
        }

        val currentUser = FirebaseAuth.getInstance().currentUser
        var diff: WidgetCacheDiff? = null
        if (currentUser != null) {
            diff = runCatching {
                val householdRef = FirebaseFirestore.getInstance()
                    .collection(FirestorePaths.HOUSEHOLDS_COLLECTION)
                    .document(FirestorePaths.SHARED_HOUSEHOLD_ID)

                val today = LocalDate.now()
                val (startIso, endIso) = widgetPlanDateRange(today)

                // Bounded range query on document ID (= YYYY-MM-DD) avoids composite index & historical scans
                val plansSnap = householdRef
                    .collection(FirestorePaths.MEAL_PLANS_COLLECTION)
                    .whereGreaterThanOrEqualTo(FieldPath.documentId(), startIso)
                    .whereLessThanOrEqualTo(FieldPath.documentId(), endIso)
                    .get()
                    .await()

                val dayPlans = plansSnap.documents
                    .mapNotNull { doc ->
                        doc.data?.let { FirestoreMappers.dayPlanFromFirestoreMap(doc.id, it) }
                    }
                    .associateBy { it.date }

                // LocalMealCache holds widget-only data, so only fetch dishes referenced by the widget window
                val referencedDishIds = collectReferencedDishIds(dayPlans)
                val dishes = mutableListOf<Dish>()
                for (chunk in referencedDishIds.chunked(FIRESTORE_WHERE_IN_CHUNK_SIZE)) {
                    val chunkSnap = householdRef
                        .collection(FirestorePaths.DISHES_COLLECTION)
                        .whereIn(FieldPath.documentId(), chunk)
                        .get()
                        .await()
                    chunkSnap.documents.mapNotNullTo(dishes) { doc ->
                        doc.data?.let { FirestoreMappers.dishFromFirestoreMap(doc.id, it) }
                    }
                }

                val shoppingSnap = householdRef
                    .collection(FirestorePaths.SHOPPING_STATE_COLLECTION)
                    .document(FirestorePaths.SHOPPING_CURRENT_DOC)
                    .get()
                    .await()
                val shopping = FirestoreMappers.shoppingStateFromFirestoreMap(shoppingSnap.data)

                val currentWeek = today.startOfWeekMonday()
                LocalMealCache.from(appContext).mirrorFromFirestore(
                    dishes = dishes,
                    dayPlans = dayPlans,
                    checkedKeys = shopping.checkedKeysForWeek(currentWeek, currentWeek),
                    pantryKeys = shopping.pantryKeys,
                    manualItems = shopping.manualItems,
                    checkedKeysByWeek = shopping.checkedKeysByWeek,
                    pantryItems = shopping.resolvedPantryItems(),
                    today = today
                )
            }.getOrNull()
        }

        if (forceRefresh) {
            updateAllWidgets(appContext)
        } else if (diff != null) {
            WidgetUpdateScheduler.updateWidgetsForDiff(appContext, diff)
        } else if (currentUser == null) {
            updateAllWidgets(appContext)
        }
    }
}

class RefreshWidgetsAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        WidgetSyncHelper.syncFromFirestoreAndRefreshWidgets(context, forceRefresh = true)
    }
}
