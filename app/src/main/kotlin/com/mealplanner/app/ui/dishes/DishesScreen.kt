package com.mealplanner.app.ui.dishes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.SuggestedFridgeRecipe
import com.mealplanner.app.domain.model.slotsForDay
import com.mealplanner.app.domain.usecase.DishSortOrder
import com.mealplanner.app.domain.usecase.FridgeMatchResult
import com.mealplanner.app.domain.usecase.IngredientAmountUtils
import com.mealplanner.app.domain.usecase.IngredientNameNormalizer
import com.mealplanner.app.ui.common.CravingHeartButton
import com.mealplanner.app.ui.common.CravingMatchBadge
import com.mealplanner.app.ui.common.DateFormatting
import com.mealplanner.app.ui.common.DishMetaBadgesRow
import com.mealplanner.app.ui.common.DishThumbnail
import com.mealplanner.app.ui.common.PastelTagChip
import com.mealplanner.app.ui.common.PillFilterChip
import com.mealplanner.app.ui.common.cravingMatchBorder
import com.mealplanner.app.ui.common.dishSharedHeroSource
import com.mealplanner.app.ui.cooking.CookingModeDialog
import com.mealplanner.app.ui.navigation.LocalFloatingHeaderPadding
import com.mealplanner.app.ui.navigation.LocalFloatingNavBarPadding
import java.time.LocalDate
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DishesScreen(
    state: DishesUiState,
    headerContent: (@Composable () -> Unit)? = null,
    nestedScrollConnection: NestedScrollConnection? = null,
    onQueryChange: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onToggleSortOrder: () -> Unit,
    onToggleFridgeMatchMode: () -> Unit,
    onToggleFridgeIngredient: (String) -> Unit,
    onAddCustomFridgeIngredients: (String) -> Unit,
    onToggleIncludePantryInFridge: () -> Unit,
    onClearFridgeIngredients: () -> Unit,
    onRequestAiFridgeSuggestions: () -> Unit = {},
    onAdoptSuggestedRecipe: (SuggestedFridgeRecipe) -> Unit = {},
    onScheduleSuggestedRecipe: (SuggestedFridgeRecipe) -> Unit = {},
    onOpenUrlImportEditor: () -> Unit = {},
    onToggleDishCraving: (String) -> Unit,
    onAddDishIngredientsToShoppingList: (Dish, Double) -> Unit = { _, _ -> },
    onOpenNewDish: () -> Unit,
    onOpenEditDish: (Dish) -> Unit,
    onCloseEditor: () -> Unit,
    onSaveDish: (
        id: String?,
        name: String,
        ingredients: List<IngredientItem>,
        tags: List<String>,
        lastEatenDate: LocalDate?,
        imageBase64: String?,
        fallbackCategory: String,
        prepTimeMinutes: Int?,
        kcal: Int?,
        proteinGrams: Int?,
        recipeUrl: String?,
        instructions: String
    ) -> Unit,
    onDeleteDish: (String) -> Unit,
    onOpenScheduleDialog: (Dish) -> Unit,
    onCloseScheduleDialog: () -> Unit,
    onScheduleDishToSlot: (
        dishId: String,
        date: LocalDate,
        slotType: MealSlotType,
        cookForTwoDays: Boolean,
        portionMultiplier: Double,
        isLeftover: Boolean
    ) -> Unit,
    onOpenCooking: (Dish) -> Unit,
    onCloseCooking: () -> Unit,
    onOpenDishDetail: ((Dish, String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var fridgeInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    var scrollToAiSuggestionsTrigger by remember { mutableIntStateOf(0) }
    var viewingDishId by remember { mutableStateOf<String?>(null) }
    var cookingPortionMultiplier by remember { mutableStateOf(1.0) }

    fun submitFridgeInput() {
        if (fridgeInput.isNotBlank()) {
            onAddCustomFridgeIngredients(fridgeInput)
            fridgeInput = ""
        }
    }

    LaunchedEffect(scrollToAiSuggestionsTrigger, state.aiFridgeSuggestions.size) {
        if (scrollToAiSuggestionsTrigger > 0 && state.isFridgeMatchMode) {
            val targetIndex = if (headerContent != null) 2 else 1
            runCatching { listState.animateScrollToItem(targetIndex) }
        }
    }

    val floatingBarBottom = LocalFloatingNavBarPadding.current
    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val headerTopPadding = LocalFloatingHeaderPadding.current

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (nestedScrollConnection != null) {
                        Modifier.nestedScroll(nestedScrollConnection)
                    } else {
                        Modifier
                    }
                ),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = if (headerContent != null) statusBarTopPadding else 6.dp + headerTopPadding,
                bottom = 96.dp + floatingBarBottom
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (headerContent != null) {
                item(key = "dishes-header") {
                    headerContent()
                }
            }
            item(key = "dishes-search") {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Gerichte, Zutaten oder Tags filtern…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Suche löschen")
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "dishes-filters") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        PillFilterChip(
                            selected = state.isFridgeMatchMode,
                            onClick = onToggleFridgeMatchMode,
                            label = if (state.selectedFridgeIngredients.isNotEmpty()) {
                                "Kühlschrank (${state.selectedFridgeIngredients.size})"
                            } else {
                                "Kühlschrank"
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Kitchen,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                    item {
                        val isLeastRecent = state.sortOrder == DishSortOrder.LEAST_RECENTLY_EATEN
                        PillFilterChip(
                            selected = isLeastRecent,
                            onClick = onToggleSortOrder,
                            label = state.sortOrder.labelDe,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isLeastRecent) Icons.Rounded.History else Icons.Rounded.SortByAlpha,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                    items(state.availableTags) { tag ->
                        PillFilterChip(
                            selected = tag in state.selectedTags,
                            onClick = { onToggleTag(tag) },
                            label = tag
                        )
                    }
                }
            }
                if (state.isFridgeMatchMode) {
                    item(key = "fridge-match-panel") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Was muss weg / ist im Kühlschrank?",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    if (state.selectedFridgeIngredients.isNotEmpty()) {
                                        TextButton(onClick = onClearFridgeIngredients) {
                                            Text("Leeren")
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = fridgeInput,
                                        onValueChange = { fridgeInput = it },
                                        placeholder = { Text("z. B. Lachs, Spinat") },
                                        singleLine = true,
                                        shape = CircleShape,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { submitFridgeInput() }),
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilledTonalIconButton(
                                        onClick = { submitFridgeInput() },
                                        enabled = fridgeInput.isNotBlank()
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Zutat hinzufügen")
                                    }
                                }

                                val selectedCanonical = state.selectedFridgeIngredients
                                    .map { IngredientNameNormalizer.canonicalKey(it) }
                                    .toSet()
                                val selectedList = state.selectedFridgeIngredients.toList()
                                val quickPickCandidates = state.suggestedFridgeIngredients
                                    .distinctBy { IngredientNameNormalizer.canonicalKey(it) }
                                    .filterNot { IngredientNameNormalizer.canonicalKey(it) in selectedCanonical }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PillFilterChip(
                                        selected = state.includePantryInFridge,
                                        onClick = onToggleIncludePantryInFridge,
                                        label = "Vorräte zählen",
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Home,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    )
                                    selectedList.forEach { ing ->
                                        PillFilterChip(
                                            selected = true,
                                            onClick = { onToggleFridgeIngredient(ing) },
                                            label = ing
                                        )
                                    }
                                }

                                if (quickPickCandidates.isNotEmpty()) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(
                                            items = quickPickCandidates,
                                            key = { "fridge-cand-${IngredientNameNormalizer.canonicalKey(it)}" }
                                        ) { ing ->
                                            PillFilterChip(
                                                selected = false,
                                                onClick = { onToggleFridgeIngredient(ing) },
                                                label = "+ $ing"
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            if (fridgeInput.isNotBlank()) {
                                                submitFridgeInput()
                                            }
                                            onRequestAiFridgeSuggestions()
                                            scrollToAiSuggestionsTrigger += 1
                                        },
                                        enabled = (state.selectedFridgeIngredients.isNotEmpty() || fridgeInput.isNotBlank()) &&
                                            !state.isLoadingAiFridgeSuggestions,
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        if (state.isLoadingAiFridgeSuggestions) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (state.isLoadingAiFridgeSuggestions) {
                                                "Suche Ideen…"
                                            } else {
                                                "KI-Ideen vorschlagen"
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (state.isLoadingAiFridgeSuggestions ||
                        state.aiFridgeSuggestions.isNotEmpty() ||
                        state.aiFridgeSuggestionsInfo != null
                    ) {
                        item(key = "ai-fridge-header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "KI-Rezeptvorschläge",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                state.aiFridgeSuggestionsInfo?.let { info ->
                                    Text(
                                        text = info,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (state.isLoadingAiFridgeSuggestions) {
                        item(key = "ai-fridge-loading") {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Erstelle Rezeptideen aus deinen Zutaten…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    itemsIndexed(
                        items = state.aiFridgeSuggestions,
                        key = { index, suggestion -> "ai-suggestion-$index-${suggestion.title}" }
                    ) { _, suggestion ->
                        SuggestedFridgeRecipeCard(
                            recipe = suggestion,
                            onAdoptClick = { onAdoptSuggestedRecipe(suggestion) },
                            onScheduleClick = { onScheduleSuggestedRecipe(suggestion) },
                            modifier = Modifier.animateItem()
                        )
                    }

                    item(key = "fridge-web-import-hint") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Web-Rezept gefunden? Direkt per URL einlesen.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onOpenUrlImportEditor,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Rezept-URL importieren")
                                }
                            }
                        }
                    }

                    if (state.aiFridgeSuggestions.isNotEmpty() || state.isLoadingAiFridgeSuggestions) {
                        item(key = "own-fridge-matches-header") {
                            Text(
                                text = "Eigene Treffer (${state.filteredDishes.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (state.filteredDishes.isEmpty()) {
                    item(key = "dishes-empty") {
                        DishesEmptyStateCard(
                            hasAnyDishes = state.allDishes.isNotEmpty(),
                            onCreateDish = onOpenNewDish,
                            onResetFilters = {
                                if (state.query.isNotEmpty()) onQueryChange("")
                                state.selectedTags.toList().forEach { onToggleTag(it) }
                                if (state.selectedFridgeIngredients.isNotEmpty()) onClearFridgeIngredients()
                                if (state.isFridgeMatchMode) onToggleFridgeMatchMode()
                            }
                        )
                    }
                } else {
                    items(state.filteredDishes, key = { it.id }) { dish ->
                        val sharedHeroKey = "dishes-${dish.id}"
                        DishDatabaseCard(
                            dish = dish,
                            sharedHeroKey = sharedHeroKey,
                            fridgeMatch = if (state.isFridgeMatchMode) state.fridgeMatchResults[dish.id] else null,
                            onEditClick = {
                                if (onOpenDishDetail != null) {
                                    onOpenDishDetail(dish, sharedHeroKey)
                                } else {
                                    viewingDishId = dish.id
                                }
                            },
                            onScheduleClick = { onOpenScheduleDialog(dish) },
                            onToggleCraving = { onToggleDishCraving(dish.id) },
                            onCookClick = {
                                cookingPortionMultiplier = 1.0
                                onOpenCooking(dish)
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }

        ExtendedFloatingActionButton(
            onClick = onOpenNewDish,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 2.dp,
                pressedElevation = 4.dp
            ),
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Gericht", fontWeight = FontWeight.SemiBold) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp + floatingBarBottom)
        )
    }

    if (state.isEditorOpen) {
        DishEditorBottomSheet(
            existingDish = state.editingDish,
            initialImportUrl = state.pendingImportUrl,
            initialImportText = state.pendingImportText,
            initialImportJson = state.pendingImportJson,
            initialSuggestedRecipe = state.pendingSuggestedRecipe,
            focusUrlImport = state.focusUrlImportInEditor,
            onSave = { id, name, ingredients, tags, imageBase64, fallbackCategory, prepTimeMinutes, kcal, proteinGrams, recipeUrl, instructions ->
                onSaveDish(
                    id,
                    name,
                    ingredients,
                    tags,
                    state.editingDish?.lastEatenDate,
                    imageBase64,
                    fallbackCategory,
                    prepTimeMinutes,
                    kcal,
                    proteinGrams,
                    recipeUrl,
                    instructions
                )
            },
            onDelete = onDeleteDish,
            onDismiss = onCloseEditor
        )
    }

    state.dishToSchedule?.let { dish ->
        ScheduleDishBottomSheet(
            dish = dish,
            weekStart = state.selectedWeekStart,
            dayPlans = state.dayPlans,
            dishesById = state.dishesById,
            onPickSlot = { date, slotType, cookForTwoDays, multiplier, isLeftover ->
                onScheduleDishToSlot(dish.id, date, slotType, cookForTwoDays, multiplier, isLeftover)
            },
            onDismiss = onCloseScheduleDialog
        )
    }

    viewingDishId?.let { state.dishesById[it] }?.let { viewingDish ->
        DishDetailBottomSheet(
            dish = viewingDish,
            pantryKeys = state.pantryKeys,
            onToggleCraving = { onToggleDishCraving(viewingDish.id) },
            onStartCooking = { factor ->
                cookingPortionMultiplier = factor
                viewingDishId = null
                onOpenCooking(viewingDish)
            },
            onEditClick = {
                viewingDishId = null
                onOpenEditDish(viewingDish)
            },
            onScheduleClick = {
                viewingDishId = null
                onOpenScheduleDialog(viewingDish)
            },
            onAddIngredientsToShoppingList = { factor ->
                viewingDishId = null
                onAddDishIngredientsToShoppingList(viewingDish, factor)
            },
            onDismiss = { viewingDishId = null }
        )
    }

    state.cookingDish?.let { dish ->
        CookingModeDialog(
            dish = dish,
            initialPortionMultiplier = cookingPortionMultiplier,
            onEditDish = {
                cookingPortionMultiplier = 1.0
                onCloseCooking()
                onOpenEditDish(dish)
            },
            onDismiss = {
                cookingPortionMultiplier = 1.0
                onCloseCooking()
            }
        )
    }
}

@Composable
private fun SuggestedFridgeRecipeCard(
    recipe: SuggestedFridgeRecipe,
    onAdoptClick: () -> Unit,
    onScheduleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metaParts = buildList {
        recipe.prepTimeMinutes?.takeIf { it > 0 }?.let { add("$it Min.") }
        recipe.kcal?.takeIf { it > 0 }?.let { add("$it kcal") }
        recipe.proteinGrams?.takeIf { it > 0 }?.let { add("${it}g Protein") }
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = if (recipe.isFromAi) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = if (recipe.isFromAi) "KI-Idee" else "Idee",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (recipe.isFromAi) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (recipe.matchingIngredients.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Bereits da: ${recipe.matchingIngredients.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (recipe.missingIngredients.isEmpty()) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                }
            ) {
                Text(
                    text = if (recipe.missingIngredients.isEmpty()) {
                        "Fehlt noch: Nichts – alles da!"
                    } else {
                        "Fehlt noch: ${recipe.missingIngredients.joinToString(", ")}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (recipe.missingIngredients.isEmpty()) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            if (recipe.ingredients.isNotEmpty()) {
                Text(
                    text = recipe.ingredients.joinToString(", ") { it.displayLabel() },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAdoptClick,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "In Gerichte übernehmen",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = onScheduleClick,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Direkt einplanen",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DishesEmptyStateCard(
    hasAnyDishes: Boolean,
    onCreateDish: () -> Unit,
    onResetFilters: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.RestaurantMenu,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = if (hasAnyDishes) {
                    "Keine Treffer für deinen Filter"
                } else {
                    "Noch keine Gerichte angelegt"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (hasAnyDishes) {
                    "Passe Suchbegriff, Tags oder Kühlschrank-Zutaten an."
                } else {
                    "Lege dein erstes Lieblingsgericht an oder importiere ein Rezept per URL."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilledTonalButton(
                onClick = if (hasAnyDishes) onResetFilters else onCreateDish,
                shape = CircleShape
            ) {
                Text(if (hasAnyDishes) "Filter zurücksetzen" else "Erstes Gericht anlegen")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DishDatabaseCard(
    dish: Dish,
    sharedHeroKey: String,
    fridgeMatch: FridgeMatchResult?,
    onEditClick: () -> Unit,
    onScheduleClick: () -> Unit,
    onToggleCraving: () -> Unit,
    onCookClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCraved = dish.cravedBy.isNotEmpty()
    val isMatch = dish.cravedBy.size >= 2
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (isMatch) cravingMatchBorder() else null,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onEditClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DishThumbnail(
                    imageBase64 = dish.imageBase64,
                    fallbackCategory = dish.fallbackCategory,
                    size = 64.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.dishSharedHeroSource(
                        sharedKey = sharedHeroKey,
                        cornerRadius = 14.dp
                    )
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    if (isMatch) {
                        CravingMatchBadge(
                            initials = dish.cravedBy.values,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = dish.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        CravingHeartButton(
                            isCraved = isCraved,
                            onClick = onToggleCraving,
                            buttonSize = 30.dp,
                            iconSize = 17.dp,
                            inactiveAlpha = 0.6f
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = DateFormatting.relativeLastEaten(dish.lastEatenDate),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (dish.tags.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            dish.tags.forEach { tag ->
                                PastelTagChip(tag = tag)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))
                    DishMetaBadgesRow(dish = dish, showCalories = true)
                }
            }

            if (fridgeMatch != null) {
                Spacer(modifier = Modifier.height(8.dp))
                val missingText = when {
                    fridgeMatch.missingIngredientNames.isEmpty() -> "Alles da!"
                    fridgeMatch.missingIngredientNames.size <= 2 ->
                        "fehlt: ${fridgeMatch.missingIngredientNames.joinToString(", ")}"
                    else ->
                        "fehlt: ${fridgeMatch.missingIngredientNames.take(2).joinToString(", ")} +${fridgeMatch.missingIngredientNames.size - 2}"
                }
                Surface(
                    shape = CircleShape,
                    color = if (fridgeMatch.missingIngredientNames.isEmpty()) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    }
                ) {
                    Text(
                        text = "${fridgeMatch.matchedCount}/${fridgeMatch.totalCount} Zutaten da · $missingText",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (fridgeMatch.missingIngredientNames.isEmpty()) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = dish.ingredients.joinToString(", ") { it.name }.ifEmpty { "Keine Zutaten" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = onCookClick,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Jetzt kochen",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                TextButton(onClick = onScheduleClick) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Einplanen")
                }
            }
        }
    }
}
