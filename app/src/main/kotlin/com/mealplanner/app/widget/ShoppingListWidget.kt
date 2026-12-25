package com.mealplanner.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.mealplanner.app.MainActivity
import com.mealplanner.app.R
import com.mealplanner.app.data.firestore.FirestorePaths
import com.mealplanner.app.data.local.LocalMealCache
import com.mealplanner.app.data.local.WidgetCacheSnapshotDto
import com.mealplanner.app.data.local.WidgetShoppingItemDto
import com.mealplanner.app.domain.model.IngredientCategoryMapper
import com.mealplanner.app.domain.model.startOfWeekMonday
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

class ShoppingListWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val cache = LocalMealCache.from(context)
        val initialSnapshot = runCatching { cache.widgetSnapshotFlow.first() }
            .getOrDefault(WidgetCacheSnapshotDto())

        provideContent {
            val snapshot by cache.widgetSnapshotFlow.collectAsState(initial = initialSnapshot)
            GlanceTheme {
                ShoppingListWidgetContent(snapshot = snapshot)
            }
        }
    }
}

class ToggleWidgetShoppingItemAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val appContext = context.applicationContext
        val itemKey = parameters[KEY_ITEM_KEY] ?: return
        val weekIso = parameters[KEY_WEEK_ISO].orEmpty().ifBlank {
            LocalDate.now().startOfWeekMonday().toString()
        }
        val isManual = parameters[KEY_IS_MANUAL] ?: false
        val manualId = parameters[KEY_MANUAL_ID]
        val itemName = parameters[KEY_ITEM_NAME].orEmpty().trim()
        val itemAmount = parameters[KEY_ITEM_AMOUNT].orEmpty().trim()

        // Serialize rapid multi-taps on the widget across DataStore + Firestore writes
        toggleActionMutex.withLock {
            // 1. Optimistic local update for snappy UX (singleton cache)
            LocalMealCache.from(appContext).removeWidgetShoppingItemOptimistically(
                itemKey = itemKey,
                weekIso = weekIso,
                isManual = isManual,
                manualItemId = manualId
            )
            runCatching { ShoppingListWidget().updateAll(appContext) }

            // 2. Persist in Firestore offline-safe (no runTransaction, no blocking .await(), no full re-sync)
            val currentUser = FirebaseAuth.getInstance().currentUser ?: return
            runCatching {
                val firestore = FirebaseFirestore.getInstance()
                val shoppingDoc = firestore
                    .collection(FirestorePaths.HOUSEHOLDS_COLLECTION)
                    .document(FirestorePaths.SHARED_HOUSEHOLD_ID)
                    .collection(FirestorePaths.SHOPPING_STATE_COLLECTION)
                    .document(FirestorePaths.SHOPPING_CURRENT_DOC)

                val userTag = currentUser.email ?: currentUser.uid
                val weekDate = runCatching { LocalDate.parse(weekIso) }
                    .getOrElse { LocalDate.now().startOfWeekMonday() }
                val currentWeek = LocalDate.now().startOfWeekMonday()
                val now = System.currentTimeMillis()

                val payload = mutableMapOf<String, Any>(
                    "updatedAt" to now,
                    "updatedBy" to userTag
                )

                if (isManual && !manualId.isNullOrBlank()) {
                    val itemPatch: Map<String, Any> = if (itemName.isNotEmpty()) {
                        mapOf(
                            "id" to manualId,
                            "name" to itemName,
                            "amount" to itemAmount,
                            "isChecked" to true,
                            "category" to IngredientCategoryMapper.detectCategory(itemName).name
                        )
                    } else {
                        mapOf("isChecked" to true)
                    }
                    payload["manualItemsMap"] = mapOf(manualId to itemPatch)
                } else {
                    payload["checkedKeysByWeek"] = mapOf(weekIso to FieldValue.arrayUnion(itemKey))
                    if (weekDate == currentWeek) {
                        payload["checkedKeys"] = FieldValue.arrayUnion(itemKey)
                    }
                }

                shoppingDoc.set(payload, SetOptions.merge())
                    .addOnFailureListener { error ->
                        Log.w("ShoppingListWidget", "Widget shopping toggle write failed", error)
                    }
            }
        }
    }

    companion object {
        private val toggleActionMutex = Mutex()
        val KEY_ITEM_KEY = ActionParameters.Key<String>("item_key")
        val KEY_WEEK_ISO = ActionParameters.Key<String>("week_iso")
        val KEY_IS_MANUAL = ActionParameters.Key<Boolean>("is_manual")
        val KEY_MANUAL_ID = ActionParameters.Key<String>("manual_id")
        val KEY_ITEM_NAME = ActionParameters.Key<String>("item_name")
        val KEY_ITEM_AMOUNT = ActionParameters.Key<String>("item_amount")
    }
}

@Composable
private fun ShoppingListWidgetContent(snapshot: WidgetCacheSnapshotDto) {
    val context = LocalContext.current
    val openShoppingIntent = Intent(context, MainActivity::class.java).apply {
        putExtra(MainActivity.EXTRA_START_TAB, "SHOPPING")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
    val quickAddIntent = Intent(context, MainActivity::class.java).apply {
        putExtra(MainActivity.EXTRA_START_TAB, "SHOPPING")
        putExtra(MainActivity.EXTRA_FOCUS_MANUAL_ADD, true)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(12.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (snapshot.shoppingOpenCount > 0) {
                    "Einkauf (${snapshot.shoppingOpenCount})"
                } else {
                    "Einkauf"
                },
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(openShoppingIntent))
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = GlanceModifier
                    .size(28.dp)
                    .background(GlanceTheme.colors.secondaryContainer)
                    .cornerRadius(14.dp)
                    .clickable(actionStartActivity(quickAddIntent))
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSecondaryContainer,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = GlanceModifier
                    .size(28.dp)
                    .background(GlanceTheme.colors.primaryContainer)
                    .cornerRadius(14.dp)
                    .clickable(actionRunCallback<RefreshWidgetsAction>())
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = "Aktualisieren",
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer),
                    modifier = GlanceModifier.size(15.dp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (snapshot.shoppingItems.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(GlanceTheme.colors.secondaryContainer)
                    .cornerRadius(18.dp)
                    .clickable(actionStartActivity(openShoppingIntent))
                    .padding(12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "Alles eingekauft ✓",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSecondaryContainer,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(snapshot.shoppingItems, itemId = { it.key.hashCode().toLong() }) { item ->
                    Column {
                        ShoppingWidgetItemRow(
                            item = item,
                            weekIso = snapshot.shoppingWeekStartIso
                        )
                        Spacer(modifier = GlanceModifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShoppingWidgetItemRow(
    item: WidgetShoppingItemDto,
    weekIso: String
) {
    val actionParams = actionParametersOf(
        ToggleWidgetShoppingItemAction.KEY_ITEM_KEY to item.key,
        ToggleWidgetShoppingItemAction.KEY_WEEK_ISO to weekIso,
        ToggleWidgetShoppingItemAction.KEY_IS_MANUAL to item.isManual,
        ToggleWidgetShoppingItemAction.KEY_MANUAL_ID to (item.manualItemId ?: ""),
        ToggleWidgetShoppingItemAction.KEY_ITEM_NAME to item.name,
        ToggleWidgetShoppingItemAction.KEY_ITEM_AMOUNT to item.amountSummary
    )
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(GlanceTheme.colors.secondaryContainer)
            .cornerRadius(12.dp)
            .clickable(actionRunCallback<ToggleWidgetShoppingItemAction>(actionParams))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "☐",
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = GlanceModifier.width(8.dp))
        Text(
            text = "${item.emoji} ${item.name}",
            style = TextStyle(
                color = GlanceTheme.colors.onSecondaryContainer,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight()
        )
        if (item.amountSummary.isNotBlank()) {
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = item.amountSummary,
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}
