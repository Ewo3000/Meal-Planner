package com.mealplanner.app.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.mealplanner.app.data.firestore.FirestoreMappers
import com.mealplanner.app.data.firestore.FirestorePaths
import com.mealplanner.app.data.local.LocalMealCache
import com.mealplanner.app.domain.model.startOfWeekMonday
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

object WidgetSyncHelper {

    fun formatMealTitle(name: String?, isLeftover: Boolean): String? {
        val trimmed = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (isLeftover) "Reste: $trimmed" else trimmed
    }

    suspend fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        runCatching { MealPlannerWidget().updateAll(appContext) }
        runCatching { WeeklyOverviewWidget().updateAll(appContext) }
        runCatching { ShoppingListWidget().updateAll(appContext) }
    }

    suspend fun syncFromFirestoreAndRefreshWidgets(context: Context) {
        val appContext = context.applicationContext
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser != null) {
            runCatching {
                val householdRef = FirebaseFirestore.getInstance()
                    .collection(FirestorePaths.HOUSEHOLDS_COLLECTION)
                    .document(FirestorePaths.SHARED_HOUSEHOLD_ID)

                val dishesSnap = householdRef
                    .collection(FirestorePaths.DISHES_COLLECTION)
                    .get()
                    .await()
                val plansSnap = householdRef
                    .collection(FirestorePaths.MEAL_PLANS_COLLECTION)
                    .get()
                    .await()
                val shoppingSnap = householdRef
                    .collection(FirestorePaths.SHOPPING_STATE_COLLECTION)
                    .document(FirestorePaths.SHOPPING_CURRENT_DOC)
                    .get()
                    .await()

                val dishes = dishesSnap.documents.mapNotNull { doc ->
                    doc.data?.let { FirestoreMappers.dishFromFirestoreMap(doc.id, it) }
                }
                val dayPlans = plansSnap.documents
                    .mapNotNull { doc ->
                        doc.data?.let { FirestoreMappers.dayPlanFromFirestoreMap(doc.id, it) }
                    }
                    .associateBy { it.date }
                val shopping = FirestoreMappers.shoppingStateFromFirestoreMap(shoppingSnap.data)

                val currentWeek = LocalDate.now().startOfWeekMonday()
                LocalMealCache(appContext).mirrorFromFirestore(
                    dishes = dishes,
                    dayPlans = dayPlans,
                    checkedKeys = shopping.checkedKeysForWeek(currentWeek, currentWeek),
                    pantryKeys = shopping.pantryKeys,
                    manualItems = shopping.manualItems,
                    checkedKeysByWeek = shopping.checkedKeysByWeek
                )
            }
        }
        updateAllWidgets(appContext)
    }
}

class RefreshWidgetsAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        WidgetSyncHelper.syncFromFirestoreAndRefreshWidgets(context)
    }
}
