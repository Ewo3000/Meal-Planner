package com.mealplanner.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.mealplanner.app.MainActivity
import com.mealplanner.app.R
import com.mealplanner.app.data.local.LocalMealCache
import com.mealplanner.app.data.local.WidgetCacheSnapshotDto
import com.mealplanner.app.data.local.WidgetDayPlanDto
import com.mealplanner.app.domain.model.isWeekend
import com.mealplanner.app.ui.common.DateFormatting
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class MealPlannerWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val cache = LocalMealCache.from(context)
        val initialSnapshot = runCatching { cache.widgetSnapshotFlow.first() }
            .getOrDefault(WidgetCacheSnapshotDto())

        provideContent {
            val prefs = currentState<Preferences>()
            val today = LocalDate.now()
            val todayIso = today.toString()
            val storedAnchor = prefs[ANCHOR_DATE_KEY]
            val rawOffset = prefs[DAY_OFFSET_KEY] ?: 0
            val effectiveOffset = if (storedAnchor == todayIso) rawOffset.coerceIn(-7, 14) else 0
            val targetDate = today.plusDays(effectiveOffset.toLong())

            val snapshot by cache.widgetSnapshotFlow.collectAsState(initial = initialSnapshot)
            val dayPlan = snapshot.days[targetDate.toString()]

            GlanceTheme {
                MealPlannerWidgetContent(
                    targetDate = targetDate,
                    dayOffset = effectiveOffset,
                    dayPlan = dayPlan,
                    snapshotUpdatedAt = snapshot.updatedAt
                )
            }
        }
    }

    companion object {
        val DAY_OFFSET_KEY = intPreferencesKey("day_offset")
        val ANCHOR_DATE_KEY = stringPreferencesKey("anchor_date_iso")
    }
}

class StepDayAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val delta = parameters[DELTA_KEY] ?: 0
        val todayIso = LocalDate.now().toString()
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                if (delta == 0) {
                    this[MealPlannerWidget.DAY_OFFSET_KEY] = 0
                } else {
                    val anchor = this[MealPlannerWidget.ANCHOR_DATE_KEY]
                    val current = if (anchor == todayIso) {
                        this[MealPlannerWidget.DAY_OFFSET_KEY] ?: 0
                    } else {
                        0
                    }
                    this[MealPlannerWidget.DAY_OFFSET_KEY] = (current + delta).coerceIn(-7, 14)
                }
                this[MealPlannerWidget.ANCHOR_DATE_KEY] = todayIso
            }
        }
        MealPlannerWidget().update(context, glanceId)
    }

    companion object {
        val DELTA_KEY = ActionParameters.Key<Int>("delta_days")
    }
}

@Composable
private fun MealPlannerWidgetContent(
    targetDate: LocalDate,
    dayOffset: Int,
    dayPlan: WidgetDayPlanDto?,
    snapshotUpdatedAt: Long
) {
    val size = LocalSize.current
    val isWeekend = targetDate.isWeekend()
    val headerDateLabel = when (dayOffset) {
        0 -> "Heute · ${DateFormatting.shortDayWithDate(targetDate)}"
        1 -> "Morgen · ${DateFormatting.shortDayWithDate(targetDate)}"
        -1 -> "Gestern · ${DateFormatting.shortDayWithDate(targetDate)}"
        else -> DateFormatting.shortDayWithDate(targetDate)
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(14.dp)
    ) {
        // Interactive Header: < | Date (tap to reset Today) | > | Refresh
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WidgetHeaderButton(
                label = "‹",
                onClickAction = actionRunCallback<StepDayAction>(
                    actionParametersOf(StepDayAction.DELTA_KEY to -1)
                )
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = GlanceModifier
                    .defaultWeight()
                    .cornerRadius(12.dp)
                    .clickable(
                        actionRunCallback<StepDayAction>(
                            actionParametersOf(StepDayAction.DELTA_KEY to 0)
                        )
                    )
                    .padding(horizontal = 4.dp, vertical = 3.dp)
            ) {
                Text(
                    text = headerDateLabel,
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
            Spacer(modifier = GlanceModifier.width(4.dp))
            WidgetHeaderButton(
                label = "›",
                onClickAction = actionRunCallback<StepDayAction>(
                    actionParametersOf(StepDayAction.DELTA_KEY to 1)
                )
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = GlanceModifier
                    .size(26.dp)
                    .background(GlanceTheme.colors.primaryContainer)
                    .cornerRadius(13.dp)
                    .clickable(actionRunCallback<RefreshWidgetsAction>())
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_refresh),
                    contentDescription = "Aktualisieren",
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer),
                    modifier = GlanceModifier.size(14.dp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .clickable(actionStartActivity<MainActivity>())
        ) {
            if (isWeekend) {
                val breakfastTitle = WidgetSyncHelper.formatMealTitle(
                    dayPlan?.breakfastName,
                    dayPlan?.breakfastIsLeftover ?: false
                )
                val lunchTitle = WidgetSyncHelper.formatMealTitle(
                    dayPlan?.lunchName,
                    dayPlan?.lunchIsLeftover ?: false
                )
                val dinnerTitle = WidgetSyncHelper.formatMealTitle(
                    dayPlan?.dinnerName,
                    dayPlan?.dinnerIsLeftover ?: false
                )
                val hasAnyMeal = breakfastTitle != null || lunchTitle != null || dinnerTitle != null

                if (!hasAnyMeal) {
                    EmptyPlanCard(modifier = GlanceModifier.fillMaxSize())
                } else {
                    Column(
                        modifier = GlanceModifier.fillMaxSize(),
                        verticalAlignment = Alignment.Vertical.CenterVertically
                    ) {
                        WeekendSlotRow(label = "Frühstück", dishName = breakfastTitle)
                        Spacer(modifier = GlanceModifier.height(5.dp))
                        WeekendSlotRow(label = "Mittag", dishName = lunchTitle)
                        Spacer(modifier = GlanceModifier.height(5.dp))
                        WeekendSlotRow(label = "Abend", dishName = dinnerTitle)
                    }
                }
            } else {
                val dinnerTitle = WidgetSyncHelper.formatMealTitle(
                    dayPlan?.dinnerName,
                    dayPlan?.dinnerIsLeftover ?: false
                )
                if (dinnerTitle == null || dayPlan == null) {
                    EmptyPlanCard(modifier = GlanceModifier.fillMaxSize())
                } else {
                    val context = LocalContext.current
                    val thumbFile = LocalMealCache.widgetThumbFile(context, dayPlan.dinnerDishId)
                    val thumbLastModified = thumbFile?.lastModified() ?: 0L
                    val thumbBitmap = remember(dayPlan.dinnerDishId, snapshotUpdatedAt, thumbLastModified) {
                        thumbFile?.let { file ->
                            LocalMealCache.decodeWidgetThumbnailSafely(file)
                        }
                    }

                    Row(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .background(GlanceTheme.colors.secondaryContainer)
                            .cornerRadius(18.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (thumbBitmap != null) {
                            Image(
                                provider = ImageProvider(thumbBitmap),
                                contentDescription = dinnerTitle,
                                contentScale = ContentScale.Crop,
                                modifier = GlanceModifier
                                    .size(if (size.height >= 120.dp) 62.dp else 48.dp)
                                    .cornerRadius(14.dp)
                            )
                            Spacer(modifier = GlanceModifier.width(10.dp))
                        }

                        Column(
                            modifier = GlanceModifier.defaultWeight(),
                            verticalAlignment = Alignment.Vertical.CenterVertically
                        ) {
                            Text(
                                text = dinnerTitle,
                                style = TextStyle(
                                    color = GlanceTheme.colors.onSecondaryContainer,
                                    fontSize = if (size.height >= 120.dp) 16.sp else 14.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 2
                            )

                            val metaLine = buildList {
                                dayPlan.dinnerPrepTimeMinutes?.let { add("⏱ ${it}m") }
                                addAll(dayPlan.dinnerTags)
                            }.joinToString(" · ")
                            if (metaLine.isNotEmpty()) {
                                Spacer(modifier = GlanceModifier.height(3.dp))
                                Text(
                                    text = metaLine,
                                    style = TextStyle(
                                        color = GlanceTheme.colors.primary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }

                            val ingredients = dayPlan.dinnerTopIngredients
                            if (ingredients.isNotEmpty() && size.height >= 120.dp) {
                                Spacer(modifier = GlanceModifier.height(3.dp))
                                Text(
                                    text = ingredients.joinToString(", "),
                                    style = TextStyle(
                                        color = GlanceTheme.colors.onSurfaceVariant,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetHeaderButton(
    label: String,
    onClickAction: androidx.glance.action.Action
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = GlanceModifier
            .size(26.dp)
            .background(GlanceTheme.colors.secondaryContainer)
            .cornerRadius(13.dp)
            .clickable(onClickAction)
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = GlanceTheme.colors.onSecondaryContainer,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun WeekendSlotRow(
    label: String,
    dishName: String?
) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(GlanceTheme.colors.secondaryContainer)
            .cornerRadius(12.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            modifier = GlanceModifier.width(64.dp)
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
            text = dishName?.takeIf { it.isNotBlank() } ?: "Offen",
            style = TextStyle(
                color = if (dishName.isNullOrBlank()) {
                    GlanceTheme.colors.onSurfaceVariant
                } else {
                    GlanceTheme.colors.onSecondaryContainer
                },
                fontSize = 12.sp,
                fontWeight = if (dishName.isNullOrBlank()) FontWeight.Normal else FontWeight.Medium
            ),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight()
        )
    }
}

@Composable
private fun EmptyPlanCard(
    modifier: GlanceModifier = GlanceModifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(GlanceTheme.colors.secondaryContainer)
            .cornerRadius(18.dp)
            .padding(12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = "Noch nichts geplant – tippen zum Planen",
            style = TextStyle(
                color = GlanceTheme.colors.onSecondaryContainer,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 2
        )
    }
}
