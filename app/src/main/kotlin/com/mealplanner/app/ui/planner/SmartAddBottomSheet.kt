package com.mealplanner.app.ui.planner

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.SlotRef
import com.mealplanner.app.domain.usecase.DishSortOrder
import com.mealplanner.app.domain.usecase.IngredientAmountUtils
import com.mealplanner.app.domain.usecase.SuggestDishTagsUseCase
import com.mealplanner.app.ui.common.CravingHeartButton
import com.mealplanner.app.ui.common.CravingMatchBadge
import com.mealplanner.app.ui.common.DateFormatting
import com.mealplanner.app.ui.common.DishFormFields
import com.mealplanner.app.ui.common.DishMetaBadgesRow
import com.mealplanner.app.ui.common.DishThumbnail
import com.mealplanner.app.ui.common.PastelTagChip
import com.mealplanner.app.ui.common.PillFilterChip
import com.mealplanner.app.ui.common.commitPendingDishInputs
import com.mealplanner.app.ui.common.cravingMatchBorder
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartAddBottomSheet(
    slotRef: SlotRef,
    query: String,
    selectedTags: Set<String>,
    sortOrder: DishSortOrder,
    portionMultiplier: Double,
    availableTags: List<String>,
    filteredDishes: List<Dish>,
    onQueryChange: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onToggleSortOrder: () -> Unit,
    onPortionMultiplierChange: (Double) -> Unit,
    onToggleCraving: (Dish) -> Unit,
    onSelectDish: (dish: Dish, cookForTwoDays: Boolean, portionMultiplier: Double, isLeftover: Boolean) -> Unit,
    onCreateAndAssignDish: (
        name: String,
        ingredients: List<IngredientItem>,
        tags: List<String>,
        imageBase64: String?,
        fallbackCategory: String,
        prepTimeMinutes: Int?,
        kcal: Int?,
        proteinGrams: Int?,
        recipeUrl: String?,
        instructions: String,
        cookForTwoDays: Boolean,
        portionMultiplier: Double,
        isLeftover: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val suggestTags = remember { SuggestDishTagsUseCase() }
    val blockSheetDragNestedScroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset = Offset(0f, available.y)

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity
            ): Velocity = Velocity(0f, available.y)
        }
    }

    var isCreateMode by remember(slotRef) { mutableStateOf(false) }
    var cookForTwoDays by remember(slotRef) { mutableStateOf(false) }
    var isLeftover by remember(slotRef) { mutableStateOf(false) }
    var diceSuggestion by remember(slotRef) { mutableStateOf<Dish?>(null) }
    var newDishName by remember(slotRef) { mutableStateOf("") }
    val newIngredients = remember(slotRef) { mutableStateListOf<IngredientItem>() }
    var newTags by remember(slotRef) { mutableStateOf(setOf<String>()) }
    var manuallyDismissedTags by remember(slotRef) { mutableStateOf(emptySet<String>()) }
    var autoAppliedTags by remember(slotRef) { mutableStateOf(emptySet<String>()) }
    var newImageBase64 by remember(slotRef) { mutableStateOf<String?>(null) }
    var newFallbackCategory by remember(slotRef) { mutableStateOf(DishCategory.DEFAULT.key) }
    var manualCategorySelected by remember(slotRef) { mutableStateOf(false) }
    var prepTimeMinutesText by remember(slotRef) { mutableStateOf("") }
    var kcalText by remember(slotRef) { mutableStateOf("") }
    var proteinGramsText by remember(slotRef) { mutableStateOf("") }
    var recipeUrl by remember(slotRef) { mutableStateOf("") }
    var instructions by remember(slotRef) { mutableStateOf("") }
    var ingredientInput by rememberSaveable(slotRef.date.toString(), slotRef.slotType.name) { mutableStateOf("") }
    var amountInput by rememberSaveable(slotRef.date.toString(), slotRef.slotType.name) { mutableStateOf("") }
    var unitInput by rememberSaveable(slotRef.date.toString(), slotRef.slotType.name) { mutableStateOf("") }
    var isBasicInput by rememberSaveable(slotRef.date.toString(), slotRef.slotType.name) { mutableStateOf(false) }
    var customTagInput by rememberSaveable(slotRef.date.toString(), slotRef.slotType.name) { mutableStateOf("") }
    var pendingCameraUriString by rememberSaveable(slotRef.date.toString(), slotRef.slotType.name) { mutableStateOf<String?>(null) }
    var isSubmittingCreate by remember(slotRef) { mutableStateOf(false) }

    LaunchedEffect(
        isCreateMode,
        newDishName,
        newIngredients.size,
        newIngredients.toList(),
        newFallbackCategory,
        prepTimeMinutesText,
        proteinGramsText
    ) {
        if (!isCreateMode) return@LaunchedEffect
        val suggested = suggestTags(
            dishName = newDishName,
            ingredients = newIngredients.toList(),
            fallbackCategory = newFallbackCategory,
            prepTimeMinutes = prepTimeMinutesText.toIntOrNull(),
            proteinGrams = proteinGramsText.toIntOrNull()
        )
        val toAdd = suggested - manuallyDismissedTags - newTags
        val toRemove = autoAppliedTags - suggested
        if (toAdd.isNotEmpty() || toRemove.isNotEmpty()) {
            newTags = (newTags - toRemove) + toAdd
            autoAppliedTags = (autoAppliedTags - toRemove) + toAdd
        }
    }

    fun pickRandomLeastRecentDish() {
        if (filteredDishes.isEmpty()) {
            diceSuggestion = null
            return
        }
        val leastRecentOrder = filteredDishes.sortedWith(
            compareBy<Dish, java.time.LocalDate?>(nullsFirst()) { it.lastEatenDate }
        )
        val pool = leastRecentOrder.take(minOf(5, leastRecentOrder.size))
        val nonRepeating = pool.filter { it.id != diceSuggestion?.id }
        diceSuggestion = (if (nonRepeating.isNotEmpty()) nonRepeating else pool).random()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isCreateMode) {
                        IconButton(
                            onClick = { isCreateMode = false },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Zurück zur Suche"
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (isCreateMode) "Neues Gericht anlegen" else "Gericht einplanen",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${DateFormatting.shortDayWithDate(slotRef.date)} · ${slotRef.slotType.labelDe}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Schließen")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!isCreateMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            onQueryChange(it)
                            diceSuggestion = null
                        },
                        placeholder = { Text("Gericht, Zutat oder Tag suchen…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = {
                                    onQueryChange("")
                                    diceSuggestion = null
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Löschen")
                                }
                            }
                        },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    )

                    FilledTonalIconButton(
                        onClick = { pickRandomLeastRecentDish() },
                        enabled = filteredDishes.isNotEmpty(),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Casino,
                            contentDescription = "Zufallsvorschlag"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                CompactSlotOptionsBar(
                    cookForTwoDays = cookForTwoDays,
                    isLeftover = isLeftover,
                    portionMultiplier = portionMultiplier,
                    onToggleCookForTwoDays = {
                        val next = !cookForTwoDays
                        cookForTwoDays = next
                        if (next) isLeftover = false
                    },
                    onToggleLeftover = {
                        val next = !isLeftover
                        isLeftover = next
                        if (next) cookForTwoDays = false
                    },
                    onPortionMultiplierChange = onPortionMultiplierChange
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 8.dp)
                ) {
                    item {
                        val isLeastRecent = sortOrder == DishSortOrder.LEAST_RECENTLY_EATEN
                        PillFilterChip(
                            selected = isLeastRecent,
                            onClick = onToggleSortOrder,
                            label = sortOrder.labelDe,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isLeastRecent) Icons.Rounded.History else Icons.Rounded.SortByAlpha,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                    items(availableTags) { tag ->
                        PillFilterChip(
                            selected = tag in selectedTags,
                            onClick = {
                                onToggleTag(tag)
                                diceSuggestion = null
                            },
                            label = tag
                        )
                    }
                }

                diceSuggestion?.takeIf { candidate -> filteredDishes.any { it.id == candidate.id } }?.let { suggestion ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Casino,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = suggestion.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Vorschlag · Zuletzt: ${DateFormatting.relativeLastEaten(suggestion.lastEatenDate)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                            TextButton(onClick = { pickRandomLeastRecentDish() }) {
                                Text("Neu", color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Button(
                                onClick = { onSelectDish(suggestion, cookForTwoDays, portionMultiplier, isLeftover) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Planen")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val trimmedQuery = query.trim()
                val hasExactMatch = trimmedQuery.isNotEmpty() &&
                    filteredDishes.any { it.name.equals(trimmedQuery, ignoreCase = true) }

                if (trimmedQuery.isNotEmpty() && !hasExactMatch) {
                    FilledTonalButton(
                        onClick = {
                            newDishName = trimmedQuery
                            newIngredients.clear()
                            newTags = selectedTags
                            manuallyDismissedTags = emptySet()
                            autoAppliedTags = emptySet()
                            newImageBase64 = null
                            newFallbackCategory = DishCategory.inferFrom(trimmedQuery, selectedTags.toList()).key
                            manualCategorySelected = false
                            prepTimeMinutesText = ""
                            kcalText = ""
                            proteinGramsText = ""
                            recipeUrl = ""
                            instructions = ""
                            ingredientInput = ""
                            amountInput = ""
                            unitInput = ""
                            isBasicInput = false
                            customTagInput = ""
                            isSubmittingCreate = false
                            isCreateMode = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("„$trimmedQuery“ neu anlegen")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                val prioritizedDishes = remember(filteredDishes) {
                    filteredDishes.sortedByDescending { dish ->
                        when {
                            dish.cravedBy.size >= 2 -> 2
                            dish.cravedBy.size == 1 -> 1
                            else -> 0
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .nestedScroll(blockSheetDragNestedScroll),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filteredDishes.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Kein passendes Gericht gefunden",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Lege es direkt mit Zutaten an und plane es ein.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(prioritizedDishes, key = { it.id }) { dish ->
                            SmartAddDishRow(
                                dish = dish,
                                onToggleCraving = { onToggleCraving(dish) },
                                onClick = { onSelectDish(dish, cookForTwoDays, portionMultiplier, isLeftover) }
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        FilledTonalButton(
                            onClick = {
                                newDishName = trimmedQuery
                                newIngredients.clear()
                                newTags = selectedTags
                                manuallyDismissedTags = emptySet()
                                autoAppliedTags = emptySet()
                                newImageBase64 = null
                                newFallbackCategory = DishCategory.inferFrom(trimmedQuery, selectedTags.toList()).key
                                manualCategorySelected = false
                                prepTimeMinutesText = ""
                                kcalText = ""
                                proteinGramsText = ""
                                recipeUrl = ""
                                instructions = ""
                                isCreateMode = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Neu anlegen")
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DishFormFields(
                        name = newDishName,
                        onNameChange = { updated ->
                            newDishName = updated
                            if (!manualCategorySelected) {
                                newFallbackCategory = DishCategory.inferFrom(updated, newTags.toList()).key
                            }
                        },
                        ingredients = newIngredients,
                        onAddIngredients = { newIngredients.addAll(it) },
                        onRemoveIngredient = { index -> newIngredients.removeAt(index) },
                        selectedTags = newTags,
                        onToggleTag = { tag ->
                            if (tag in newTags) {
                                newTags = newTags - tag
                                manuallyDismissedTags = manuallyDismissedTags + tag
                                autoAppliedTags = autoAppliedTags - tag
                            } else {
                                newTags = newTags + tag
                                manuallyDismissedTags = manuallyDismissedTags - tag
                                autoAppliedTags = autoAppliedTags - tag
                            }
                        },
                        imageBase64 = newImageBase64,
                        onImageBase64Change = { newImageBase64 = it },
                        fallbackCategory = newFallbackCategory,
                        onFallbackCategoryChange = {
                            manualCategorySelected = true
                            newFallbackCategory = it
                        },
                        prepTimeMinutesText = prepTimeMinutesText,
                        onPrepTimeChange = { prepTimeMinutesText = it },
                        kcalText = kcalText,
                        onKcalChange = { kcalText = it },
                        proteinGramsText = proteinGramsText,
                        onProteinChange = { proteinGramsText = it },
                        onUpdateIngredientCategory = { index, category ->
                            if (index in newIngredients.indices) {
                                newIngredients[index] = newIngredients[index].copy(category = category)
                            }
                        },
                        recipeUrl = recipeUrl,
                        onRecipeUrlChange = { recipeUrl = it },
                        instructions = instructions,
                        onInstructionsChange = { instructions = it },
                        ingredientInput = ingredientInput,
                        onIngredientInputChange = { ingredientInput = it },
                        amountInput = amountInput,
                        onAmountInputChange = { amountInput = it },
                        unitInput = unitInput,
                        onUnitInputChange = { unitInput = it },
                        isBasicInput = isBasicInput,
                        onIsBasicInputChange = { isBasicInput = it },
                        customTagInput = customTagInput,
                        onCustomTagInputChange = { customTagInput = it },
                        pendingCameraUriString = pendingCameraUriString,
                        onPendingCameraUriStringChange = { pendingCameraUriString = it }
                    )

                    CookForTwoDaysToggleRow(
                        checked = cookForTwoDays,
                        onCheckedChange = { enabled ->
                            cookForTwoDays = enabled
                            if (enabled) isLeftover = false
                        }
                    )

                    LeftoverToggleRow(
                        checked = isLeftover,
                        onCheckedChange = { enabled ->
                            isLeftover = enabled
                            if (enabled) cookForTwoDays = false
                        }
                    )

                    if (!isLeftover) {
                        PortionMultiplierRow(
                            portionMultiplier = portionMultiplier,
                            onPortionMultiplierChange = onPortionMultiplierChange
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        if (isSubmittingCreate) return@Button
                        val trimmedName = newDishName.trim()
                        if (trimmedName.isEmpty()) {
                            isSubmittingCreate = false
                            return@Button
                        }
                        isSubmittingCreate = true
                        val (finalIngredients, finalTags) = commitPendingDishInputs(
                            ingredients = newIngredients.toList(),
                            selectedTags = newTags,
                            ingredientInput = ingredientInput,
                            amountInput = amountInput,
                            unitInput = unitInput,
                            isBasicInput = isBasicInput,
                            customTagInput = customTagInput
                        )
                        ingredientInput = ""
                        amountInput = ""
                        unitInput = ""
                        isBasicInput = false
                        customTagInput = ""
                        onCreateAndAssignDish(
                            trimmedName,
                            finalIngredients,
                            finalTags,
                            newImageBase64,
                            newFallbackCategory,
                            prepTimeMinutesText.toIntOrNull(),
                            kcalText.toIntOrNull(),
                            proteinGramsText.toIntOrNull(),
                            recipeUrl.trim().takeIf { it.isNotEmpty() },
                            instructions.trim(),
                            cookForTwoDays,
                            portionMultiplier,
                            isLeftover
                        )
                    },
                    enabled = newDishName.isNotBlank() && !isSubmittingCreate,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Neu anlegen & einplanen")
                }
            }
        }
    }
}

@Composable
private fun CompactSlotOptionsBar(
    cookForTwoDays: Boolean,
    isLeftover: Boolean,
    portionMultiplier: Double,
    onToggleCookForTwoDays: () -> Unit,
    onToggleLeftover: () -> Unit,
    onPortionMultiplierChange: (Double) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = PaddingValues(end = 8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item(key = "opt-two-days") {
            PillFilterChip(
                selected = cookForTwoDays,
                onClick = onToggleCookForTwoDays,
                label = "2 Tage",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.EventRepeat,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
            )
        }
        item(key = "opt-leftover") {
            PillFilterChip(
                selected = isLeftover,
                onClick = onToggleLeftover,
                label = "Reste",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Kitchen,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
            )
        }
        if (!isLeftover) {
            item(key = "opt-portions") {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 3.dp)
                    ) {
                        listOf(1.0, 1.5, 2.0).forEach { factor ->
                            val selected = abs(portionMultiplier - factor) < 0.05
                            Surface(
                                shape = CircleShape,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onPortionMultiplierChange(factor) }
                            ) {
                                Text(
                                    text = "${IngredientAmountUtils.formatNumber(factor)}×",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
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
private fun PortionMultiplierRow(
    portionMultiplier: Double,
    onPortionMultiplierChange: (Double) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Portionen (Einkaufsliste)",
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1.0, 1.5, 2.0).forEach { factor ->
                    val selected = abs(portionMultiplier - factor) < 0.05
                    Surface(
                        shape = CircleShape,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onPortionMultiplierChange(factor) }
                    ) {
                        Text(
                            text = "${IngredientAmountUtils.formatNumber(factor)}×",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CookForTwoDaysToggleRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) = SlotOptionToggleRow(
    title = "Für 2 Tage kochen",
    subtitle = "Reste automatisch für den nächsten Tag einplanen",
    checked = checked,
    onCheckedChange = onCheckedChange
)

@Composable
private fun LeftoverToggleRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) = SlotOptionToggleRow(
    title = "Reste / Bereits gekocht",
    subtitle = "Zutaten nicht auf die Einkaufsliste",
    checked = checked,
    onCheckedChange = onCheckedChange
)

@Composable
private fun SlotOptionToggleRow(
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
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartAddDishRow(
    dish: Dish,
    onToggleCraving: () -> Unit,
    onClick: () -> Unit
) {
    val isCraved = dish.cravedBy.isNotEmpty()
    val isMatch = dish.cravedBy.size >= 2
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = if (isMatch) cravingMatchBorder() else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DishThumbnail(
                imageBase64 = dish.imageBase64,
                fallbackCategory = dish.fallbackCategory,
                size = 50.dp,
                cornerRadius = 12.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                if (isMatch) {
                    CravingMatchBadge(
                        initials = dish.cravedBy.values,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                Text(
                    text = dish.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (dish.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        dish.tags.take(3).forEach { tag ->
                            PastelTagChip(tag = tag)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                DishMetaBadgesRow(dish = dish)
            }

            CravingHeartButton(
                isCraved = isCraved,
                onClick = onToggleCraving,
                buttonSize = 34.dp,
                iconSize = 18.dp,
                inactiveAlpha = 0.65f
            )

            Spacer(modifier = Modifier.width(4.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = DateFormatting.relativeLastEaten(dish.lastEatenDate),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
