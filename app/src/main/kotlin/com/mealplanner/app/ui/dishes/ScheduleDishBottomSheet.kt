package com.mealplanner.app.ui.dishes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.slotsForDay
import com.mealplanner.app.domain.usecase.IngredientAmountUtils
import com.mealplanner.app.ui.common.DateFormatting
import com.mealplanner.app.ui.common.PillFilterChip
import java.time.LocalDate
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleDishBottomSheet(
    dish: Dish,
    weekStart: LocalDate,
    dayPlans: Map<LocalDate, DayPlan>,
    dishesById: Map<String, Dish>,
    onPickSlot: (LocalDate, MealSlotType, Boolean, Double, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var displayedWeekStart by remember(dish.id, weekStart) { mutableStateOf(weekStart) }
    var cookForTwoDays by remember(dish.id) { mutableStateOf(false) }
    var isLeftover by remember(dish.id) { mutableStateOf(false) }
    var portionMultiplier by remember(dish.id) { mutableStateOf(1.0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Einplanen",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = dish.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Schließen")
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { displayedWeekStart = displayedWeekStart.minusWeeks(1) }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Vorherige Woche")
                    }
                    Text(
                        text = DateFormatting.weekRangeLabel(displayedWeekStart),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable { displayedWeekStart = weekStart }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                    IconButton(onClick = { displayedWeekStart = displayedWeekStart.plusWeeks(1) }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Nächste Woche")
                    }
                }
            }

            ScheduleOptionToggleRow(
                title = "Für 2 Tage kochen",
                subtitle = "Reste automatisch am Folgetag einplanen",
                checked = cookForTwoDays,
                onCheckedChange = { enabled ->
                    cookForTwoDays = enabled
                    if (enabled) isLeftover = false
                }
            )

            ScheduleOptionToggleRow(
                title = "Reste / Bereits gekocht",
                subtitle = "Zutaten nicht auf die Einkaufsliste",
                checked = isLeftover,
                onCheckedChange = { enabled ->
                    isLeftover = enabled
                    if (enabled) cookForTwoDays = false
                }
            )

            if (!isLeftover) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Portionen (Einkauf):",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1.0, 1.5, 2.0).forEach { factor ->
                            val selected = abs(portionMultiplier - factor) < 0.05
                            PillFilterChip(
                                selected = selected,
                                onClick = { portionMultiplier = factor },
                                label = "${IngredientAmountUtils.formatNumber(factor)}×"
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                (0L..6L).map { displayedWeekStart.plusDays(it) }.forEach { date ->
                    val plan = dayPlans[date]
                    val slots = date.slotsForDay()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = DateFormatting.shortDayWithDate(date),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            slots.forEach { slot ->
                                val existingDishName = plan?.slotFor(slot)?.dishId?.let { dishesById[it]?.name }
                                val chipLabel = if (existingDishName != null) {
                                    "${slot.shortLabelDe} · $existingDishName"
                                } else {
                                    slot.labelDe
                                }
                                PillFilterChip(
                                    selected = existingDishName != null,
                                    onClick = {
                                        onPickSlot(date, slot, cookForTwoDays, portionMultiplier, isLeftover)
                                    },
                                    label = chipLabel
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
private fun ScheduleOptionToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
