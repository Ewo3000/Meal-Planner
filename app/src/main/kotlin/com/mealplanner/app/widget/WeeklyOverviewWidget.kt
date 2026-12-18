package com.mealplanner.app.widget

import android.content.Context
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
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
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
import com.mealplanner.app.MainActivity
import com.mealplanner.app.R
import com.mealplanner.app.data.local.LocalMealCache
import com.mealplanner.app.data.local.WidgetCacheSnapshotDto
import com.mealplanner.app.data.local.WidgetDayPlanDto
import com.mealplanner.app.domain.model.isWeekend
import com.mealplanner.app.domain.model.startOfWeekMonday
import com.mealplanner.app.ui.common.DateFormatting
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale

class WeeklyOverviewWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val cache = LocalMealCache(context.applicationContext)
        val initialSnapshot = runCatching { cache.widgetSnapshotFlow.first() }
            .getOrDefault(WidgetCacheSnapshotDto())

        provideContent {
            val snapshot by cache.widgetSnapshotFlow.collectAsState(initial = initialSnapshot)
            val today = LocalDate.now()

            GlanceTheme {
                WeeklyOverviewContent(
                    today = today,
                    snapshot = snapshot
                )
            }
        }
    }
}

@Composable
private fun WeeklyOverviewContent(
    today: LocalDate,
    snapshot: WidgetCacheSnapshotDto
) {
    val weekStart = today.startOfWeekMonday()
    val weekNumber = weekStart.get(WeekFields.of(Locale.GERMANY).weekOfWeekBasedYear())
    val weekDates = (0L..6L).map { weekStart.plusDays(it) }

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
                text = "Wochenplan · KW $weekNumber",
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity<MainActivity>())
            )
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
                    modifier = GlanceModifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight()
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            weekDates.forEachIndexed { index, date ->
                val dayDto = snapshot.days[date.toString()]
                val isToday = date == today
                val summary = formatCompactWeekDaySummary(date, dayDto)

                CompactWeekRow(
                    weekdayShort = DateFormatting.shortWeekday(date),
                    summary = summary,
                    isToday = isToday,
                    hasMeal = summary != null
                )
                if (index < weekDates.lastIndex) {
                    Spacer(modifier = GlanceModifier.height(3.dp))
                }
            }
        }
    }
}

@Composable
private fun CompactWeekRow(
    weekdayShort: String,
    summary: String?,
    isToday: Boolean,
    hasMeal: Boolean
) {
    val rowBg = if (isToday) {
        GlanceTheme.colors.primaryContainer
    } else {
        GlanceTheme.colors.secondaryContainer
    }
    val dayFg = if (isToday) {
        GlanceTheme.colors.onPrimaryContainer
    } else {
        GlanceTheme.colors.primary
    }
    val mealFg = when {
        !hasMeal -> GlanceTheme.colors.onSurfaceVariant
        isToday -> GlanceTheme.colors.onPrimaryContainer
        else -> GlanceTheme.colors.onSecondaryContainer
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(rowBg)
            .cornerRadius(10.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = weekdayShort,
            style = TextStyle(
                color = dayFg,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            modifier = GlanceModifier.width(26.dp)
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
            text = summary ?: "Offen",
            style = TextStyle(
                color = mealFg,
                fontSize = 11.sp,
                fontWeight = if (hasMeal) FontWeight.Medium else FontWeight.Normal
            ),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight()
        )
    }
}

private fun formatCompactWeekDaySummary(
    date: LocalDate,
    dto: WidgetDayPlanDto?
): String? {
    if (dto == null) return null
    if (!date.isWeekend()) {
        return WidgetSyncHelper.formatMealTitle(dto.dinnerName, dto.dinnerIsLeftover)
    }
    val meals = listOfNotNull(
        WidgetSyncHelper.formatMealTitle(dto.breakfastName, dto.breakfastIsLeftover),
        WidgetSyncHelper.formatMealTitle(dto.lunchName, dto.lunchIsLeftover),
        WidgetSyncHelper.formatMealTitle(dto.dinnerName, dto.dinnerIsLeftover)
    )
    return if (meals.isEmpty()) null else meals.joinToString(" · ")
}
