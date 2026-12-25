package com.mealplanner.app.ui.shopping

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Reorder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import com.mealplanner.app.ui.navigation.LocalFloatingHeaderPadding
import com.mealplanner.app.ui.navigation.LocalFloatingNavBarPadding
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mealplanner.app.domain.model.AggregatedShoppingItem
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.PantryItem
import com.mealplanner.app.domain.model.QuickAddChipItem
import com.mealplanner.app.domain.usecase.IngredientAmountUtils
import com.mealplanner.app.domain.usecase.IngredientIconMapper
import java.util.Locale
import com.mealplanner.app.ui.common.CelebrationConfettiOverlay
import com.mealplanner.app.ui.common.DateFormatting
import com.mealplanner.app.ui.common.PillFilterChip
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShoppingScreen(
    state: ShoppingUiState,
    headerContent: (@Composable () -> Unit)? = null,
    focusManualInputTrigger: Int = 0,
    nestedScrollConnection: NestedScrollConnection? = null,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onJumpToToday: () -> Unit,
    onToggleHidePantry: () -> Unit,
    onUpdateCategoryOrder: (List<IngredientCategory>) -> Unit,
    onToggleItemChecked: (AggregatedShoppingItem) -> Unit,
    onToggleItemAtHome: (AggregatedShoppingItem) -> Unit,
    onUpsertPantryItem: (String, Double, String, Boolean) -> Unit = { _, _, _, _ -> },
    onAdjustPantryQuantity: (String, Double) -> Unit = { _, _ -> },
    onRemovePantryItem: (String) -> Unit = {},
    onAddSmartManualInput: (String) -> Unit,
    onAddQuickExtra: (String) -> Unit,
    onAddCustomQuickChip: (String, String) -> Unit = { _, _ -> },
    onRemoveCustomQuickChip: (String) -> Unit = {},
    onRemoveManualItem: (AggregatedShoppingItem) -> Unit,
    onClearChecked: () -> Unit,
    onShareList: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var manualInput by remember { mutableStateOf("") }
    val manualFocusRequester = remember { FocusRequester() }
    var collapsedCategories by remember { mutableStateOf(setOf<IngredientCategory>()) }
    var showCategoryOrderSheet by remember { mutableStateOf(false) }
    var isSupermarketMode by rememberSaveable { mutableStateOf(false) }
    var showQuickChipsSheet by remember { mutableStateOf(false) }

    DisposableEffect(isSupermarketMode) {
        val window = (context as? Activity)?.window
        if (isSupermarketMode) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (isSupermarketMode) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    var pendingCheckKeys by remember { mutableStateOf(emptySet<String>()) }

    LaunchedEffect(state.allItems) {
        if (pendingCheckKeys.isNotEmpty()) {
            val checkedKeysNow = state.allItems.asSequence()
                .filter { it.isChecked }
                .map { it.key }
                .toSet()
            val remaining = pendingCheckKeys - checkedKeysNow
            if (remaining.size != pendingCheckKeys.size) {
                pendingCheckKeys = remaining
            }
        }
    }

    val handleToggleChecked: (AggregatedShoppingItem) -> Unit = { item ->
        if (!item.isChecked) {
            if (item.key !in pendingCheckKeys) {
                haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
                if (animatorsEnabled) {
                    pendingCheckKeys = pendingCheckKeys + item.key
                    scope.launch {
                        delay(230L)
                        onToggleItemChecked(item)
                        delay(400L)
                        pendingCheckKeys = pendingCheckKeys - item.key
                    }
                } else {
                    onToggleItemChecked(item)
                }
            }
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
            onToggleItemChecked(item)
        }
    }

    var confettiTrigger by remember { mutableIntStateOf(0) }
    var prevWeekStart by remember { mutableStateOf(state.selectedWeekStart) }
    var prevOpenCount by remember { mutableIntStateOf(state.openCount) }

    LaunchedEffect(state.selectedWeekStart, state.openCount, state.checkedItems.size) {
        if (state.selectedWeekStart != prevWeekStart) {
            prevWeekStart = state.selectedWeekStart
            prevOpenCount = state.openCount
            return@LaunchedEffect
        }
        if (prevOpenCount > 0 && state.openCount == 0 && state.checkedItems.isNotEmpty()) {
            confettiTrigger += 1
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        prevOpenCount = state.openCount
    }

    LaunchedEffect(focusManualInputTrigger) {
        if (focusManualInputTrigger > 0) {
            delay(180)
            runCatching { manualFocusRequester.requestFocus() }
        }
    }

    fun submitManual() {
        if (manualInput.isNotBlank()) {
            onAddSmartManualInput(manualInput)
            manualInput = ""
        }
    }

    fun shareShoppingList() {
        val text = onShareList()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Einkaufsliste teilen"))
        }
    }

    val totalCount = state.totalToBuyCount
    val checkedCount = state.checkedItems.size
    val progressTarget = if (totalCount > 0) checkedCount.toFloat() / totalCount.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget.coerceIn(0f, 1f),
        label = "ShoppingProgress"
    )

    Box(modifier = modifier.fillMaxSize()) {
        val floatingBarBottom = LocalFloatingNavBarPadding.current
        val headerTopPadding = LocalFloatingHeaderPadding.current
        val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

        AnimatedContent(
            targetState = state.viewMode,
            label = "ShoppingViewModeTransition",
            modifier = Modifier.fillMaxSize()
        ) { mode ->
            when (mode) {
                ShoppingViewMode.PANTRY -> PantryTabContent(
                    pantryItems = state.pantryInventory,
                    headerContent = headerContent,
                    statusBarTopPadding = statusBarTopPadding,
                    headerTopPadding = headerTopPadding,
                    floatingBarBottom = floatingBarBottom,
                    nestedScrollConnection = nestedScrollConnection,
                    onUpsertItem = onUpsertPantryItem,
                    onAdjustQuantity = onAdjustPantryQuantity,
                    onRemoveItem = onRemovePantryItem
                )

                ShoppingViewMode.LIST -> LazyColumn(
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
                        top = if (headerContent != null) statusBarTopPadding else 8.dp + headerTopPadding,
                        bottom = 24.dp + floatingBarBottom
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
        if (headerContent != null) {
            item(key = "shopping-app-header") {
                headerContent()
            }
        }
        item(key = "shopping-header") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onPreviousWeek,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Vorherige Woche")
                            }
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = DateFormatting.weekRangeLabel(state.selectedWeekStart),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        isSupermarketMode && state.openCount == 0 && totalCount > 0 ->
                                            "Kassenbereit · $checkedCount / $totalCount im Wagen"
                                        isSupermarketMode ->
                                            "$checkedCount / $totalCount im Wagen"
                                        state.openCount == 0 && checkedCount > 0 ->
                                            "Alles eingekauft ($checkedCount)"
                                        state.openCount == 0 ->
                                            "Keine offenen Artikel"
                                        else ->
                                            "${state.openCount} offen · $checkedCount/$totalCount erledigt"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onNextWeek,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Nächste Woche")
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!state.isCurrentWeek) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = onJumpToToday)
                                ) {
                                    Text(
                                        text = "Heute",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            IconButton(onClick = { showCategoryOrderSheet = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Reorder,
                                    contentDescription = "Supermarkt-Reihenfolge"
                                )
                            }
                            IconButton(onClick = ::shareShoppingList) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Einkaufsliste teilen"
                                )
                            }
                        }
                    }

                    if (totalCount > 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (isSupermarketMode) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$checkedCount / $totalCount im Wagen",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (state.openCount == 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (state.openCount == 0) {
                                        Text(
                                            text = "Kassenbereit",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (isSupermarketMode) 8.dp else 6.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }

                    Button(
                        onClick = { isSupermarketMode = !isSupermarketMode },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShoppingCart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isSupermarketMode) "Supermarkt-Modus beenden" else "Supermarkt-Modus",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (!isSupermarketMode) {
        item(key = "shopping-smart-input") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualInput,
                        onValueChange = { manualInput = it },
                        placeholder = { Text("Extra z. B. 2 l Hafermilch, Bananen") },
                        singleLine = true,
                        shape = CircleShape,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitManual() }),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(manualFocusRequester)
                    )
                    FilledTonalIconButton(
                        onClick = { submitManual() },
                        enabled = manualInput.isNotBlank()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Artikel hinzufügen")
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(state.quickExtraSuggestions, key = { "quick-${it.name.lowercase(Locale.GERMAN)}" }) { chip ->
                        val chipEmoji = chip.emoji.ifBlank { IngredientIconMapper.iconFor(chip.name) }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onAddQuickExtra(chip.name) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = chipEmoji,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = chip.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    item(key = "quick-add-customize") {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showQuickChipsSheet = true }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Quick-Add anpassen",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        if (state.openToBuyItems.isEmpty() && state.checkedItems.isEmpty() && state.pantryItems.isEmpty()) {
            item(key = "shopping-empty") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Noch keine Zutaten für diese Woche",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Plane Gerichte im Wochenplaner ein, um automatisch deine Einkaufsliste zu erzeugen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (state.openToBuyItems.isEmpty()) {
            item(key = "shopping-all-done") {
                if (isSupermarketMode) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Kassenbereit!",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (checkedCount > 0) {
                                    "Alle $checkedCount Artikel liegen im Wagen."
                                } else {
                                    "Keine offenen Artikel auf der Einkaufsliste."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            FilledTonalButton(
                                onClick = { isSupermarketMode = false },
                                shape = CircleShape
                            ) {
                                Text("Supermarkt-Modus beenden")
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Alle benötigten Zutaten sind erledigt oder zuhause vorhanden.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        } else {
            state.openItemsByCategory.forEach { (category, categoryItems) ->
                val isCollapsed = !isSupermarketMode && category in collapsedCategories
                item(key = "cat-header-${category.name}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isSupermarketMode) {
                                collapsedCategories = if (isCollapsed) {
                                    collapsedCategories - category
                                } else {
                                    collapsedCategories + category
                                }
                            }
                            .padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = categoryEmoji(category),
                                fontSize = if (isSupermarketMode) 16.sp else 14.sp
                            )
                            Text(
                                text = category.label,
                                style = if (isSupermarketMode) {
                                    MaterialTheme.typography.titleSmall
                                } else {
                                    MaterialTheme.typography.labelLarge
                                },
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${categoryItems.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!isSupermarketMode) {
                                Icon(
                                    imageVector = if (isCollapsed) {
                                        Icons.Rounded.KeyboardArrowDown
                                    } else {
                                        Icons.Rounded.KeyboardArrowUp
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                if (!isCollapsed) {
                    items(categoryItems, key = { "open-${it.key}" }) { item ->
                        SwipeableShoppingRow(
                            item = item,
                            isPendingCheck = item.key in pendingCheckKeys,
                            isSupermarketMode = isSupermarketMode,
                            onToggleChecked = { handleToggleChecked(item) },
                            onToggleAtHome = {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onToggleItemAtHome(item)
                            },
                            onRemoveManual = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onRemoveManualItem(item)
                            },
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(durationMillis = 220),
                                placementSpec = spring(
                                    dampingRatio = 0.85f,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                fadeOutSpec = tween(durationMillis = 200)
                            )
                        )
                    }
                }
            }
        }

        if (!isSupermarketMode && state.checkedItems.isNotEmpty()) {
            item(key = "checked-header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Erledigt (${state.checkedItems.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onClearChecked) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Zurücksetzen")
                    }
                }
            }
            items(state.checkedItems, key = { "done-${it.key}" }) { item ->
                ShoppingItemRow(
                    item = item,
                    onToggleChecked = { handleToggleChecked(item) },
                    onToggleAtHome = { onToggleItemAtHome(item) },
                    onRemoveManual = { onRemoveManualItem(item) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(durationMillis = 240),
                        placementSpec = spring(
                            dampingRatio = 0.85f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        fadeOutSpec = tween(durationMillis = 180)
                    )
                )
            }
        }

        if (!isSupermarketMode && state.hiddenPantryCount > 0) {
            item(key = "pantry-footer-info") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (state.hidePantryItems) {
                                "${state.hiddenPantryCount} Vorräte ausgeblendet"
                            } else {
                                "Zuhause vorhanden (${state.hiddenPantryCount})"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onToggleHidePantry) {
                        Text(
                            text = if (state.hidePantryItems) "Anzeigen" else "Ausblenden",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
            if (!state.hidePantryItems) {
                items(state.pantryItems, key = { "pantry-${it.key}" }) { item ->
                    ShoppingItemRow(
                        item = item,
                        onToggleChecked = { handleToggleChecked(item) },
                        onToggleAtHome = { onToggleItemAtHome(item) },
                        onRemoveManual = { onRemoveManualItem(item) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
            }
        }

        CelebrationConfettiOverlay(triggerCount = confettiTrigger)
    }

    if (showCategoryOrderSheet) {
        CategoryOrderBottomSheet(
            currentOrder = state.categoryOrder,
            onSaveOrder = { newOrder ->
                showCategoryOrderSheet = false
                onUpdateCategoryOrder(newOrder)
            },
            onDismiss = { showCategoryOrderSheet = false }
        )
    }

    if (showQuickChipsSheet) {
        QuickAddChipsManageSheet(
            customChips = state.customQuickAddChips,
            onAddChip = onAddCustomQuickChip,
            onRemoveChip = onRemoveCustomQuickChip,
            onDismiss = { showQuickChipsSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableShoppingRow(
    item: AggregatedShoppingItem,
    isPendingCheck: Boolean = false,
    isSupermarketMode: Boolean = false,
    onToggleChecked: () -> Unit,
    onToggleAtHome: () -> Unit,
    onRemoveManual: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState()
    var lastSwipeDirection by remember { mutableStateOf(SwipeToDismissBoxValue.Settled) }
    LaunchedEffect(dismissState.targetValue) {
        if (dismissState.targetValue != SwipeToDismissBoxValue.Settled &&
            dismissState.targetValue != lastSwipeDirection
        ) {
            haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        }
        lastSwipeDirection = dismissState.targetValue
    }
    LaunchedEffect(dismissState.currentValue) {
        when (dismissState.currentValue) {
            SwipeToDismissBoxValue.StartToEnd -> {
                if (item.isManual) onToggleChecked() else onToggleAtHome()
                dismissState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.EndToStart -> {
                if (item.isManual) onRemoveManual() else onToggleChecked()
                dismissState.snapTo(SwipeToDismissBoxValue.Settled)
            }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val bgColor by animateColorAsState(
                targetValue = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.secondaryContainer
                    SwipeToDismissBoxValue.EndToStart -> if (item.isManual) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                    SwipeToDismissBoxValue.Settled -> MaterialTheme.colorScheme.surfaceContainerLowest
                },
                label = "SwipeBg"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(20.dp))
                    .background(bgColor)
                    .padding(horizontal = 18.dp),
                contentAlignment = if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                }
            ) {
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Icon(
                        imageVector = if (item.isManual) Icons.Rounded.Check else Icons.Rounded.Home,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    SwipeToDismissBoxValue.EndToStart -> Icon(
                        imageVector = if (item.isManual) Icons.Rounded.Delete else Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (item.isManual) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
        }
    ) {
        ShoppingItemRow(
            item = item,
            isPendingCheck = isPendingCheck,
            isSupermarketMode = isSupermarketMode,
            onToggleChecked = onToggleChecked,
            onToggleAtHome = onToggleAtHome,
            onRemoveManual = onRemoveManual
        )
    }
}

@Composable
private fun ShoppingItemRow(
    item: AggregatedShoppingItem,
    isPendingCheck: Boolean = false,
    isSupermarketMode: Boolean = false,
    onToggleChecked: () -> Unit,
    onToggleAtHome: () -> Unit,
    onRemoveManual: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visuallyChecked = item.isChecked || isPendingCheck
    val strikeProgress by animateFloatAsState(
        targetValue = if (visuallyChecked) 1f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "ShoppingStrikeProgress"
    )
    val rowAlpha by animateFloatAsState(
        targetValue = if (isPendingCheck) 0.52f else 1f,
        animationSpec = tween(durationMillis = 210),
        label = "ShoppingRowFade"
    )
    val rowScale by animateFloatAsState(
        targetValue = if (isPendingCheck) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "ShoppingRowScale"
    )
    val checkboxPopScale by animateFloatAsState(
        targetValue = if (isPendingCheck) 1.16f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "ShoppingCheckboxPop"
    )
    val containerColor by animateColorAsState(
        targetValue = if (visuallyChecked || item.isAtHome) {
            MaterialTheme.colorScheme.surfaceContainerLowest
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(durationMillis = 200),
        label = "ShoppingRowContainerColor"
    )
    val titleColor by animateColorAsState(
        targetValue = if (visuallyChecked || item.isAtHome) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 200),
        label = "ShoppingRowTitleColor"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = rowAlpha
                scaleX = rowScale
                scaleY = rowScale
            }
            .then(if (isSupermarketMode) Modifier.heightIn(min = 64.dp) else Modifier)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onToggleChecked)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isSupermarketMode) Modifier.heightIn(min = 64.dp) else Modifier)
                .padding(
                    start = if (isSupermarketMode) 10.dp else 6.dp,
                    end = if (isSupermarketMode) 14.dp else 6.dp,
                    top = if (isSupermarketMode) 12.dp else 8.dp,
                    bottom = if (isSupermarketMode) 12.dp else 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val baseCheckboxScale = if (isSupermarketMode) 1.2f else 1f
            Checkbox(
                checked = visuallyChecked,
                onCheckedChange = { onToggleChecked() },
                modifier = Modifier.scale(baseCheckboxScale * checkboxPopScale)
            )

            Spacer(modifier = Modifier.width(if (isSupermarketMode) 4.dp else 0.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(if (isSupermarketMode) 40.dp else 34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = IngredientIconMapper.iconFor(item.name),
                        fontSize = if (isSupermarketMode) 20.sp else 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.name,
                        style = if (isSupermarketMode) {
                            MaterialTheme.typography.titleMedium
                        } else {
                            MaterialTheme.typography.bodyLarge
                        },
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .drawWithContent {
                                drawContent()
                                if (strikeProgress > 0.01f) {
                                    val y = size.height * 0.54f
                                    drawLine(
                                        color = titleColor.copy(alpha = 0.85f),
                                        start = Offset(0f, y),
                                        end = Offset(size.width * strikeProgress, y),
                                        strokeWidth = 1.6.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                    )
                    if (item.amountSummary.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = item.amountSummary,
                                style = if (isSupermarketMode) {
                                    MaterialTheme.typography.labelMedium
                                } else {
                                    MaterialTheme.typography.labelSmall
                                },
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (item.sourceDishNames.isNotEmpty()) {
                    Text(
                        text = item.sourceDishNames.joinToString(", "),
                        style = if (isSupermarketMode) {
                            MaterialTheme.typography.bodySmall
                        } else {
                            MaterialTheme.typography.labelSmall
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isSupermarketMode) {
                if (item.isManual) {
                    IconButton(onClick = onRemoveManual) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Manuellen Artikel löschen",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    IconButton(onClick = onToggleAtHome) {
                        Icon(
                            imageVector = if (item.isAtHome) Icons.Rounded.Home else Icons.Outlined.Home,
                            contentDescription = if (item.isAtHome) {
                                "Nicht mehr als vorhanden markieren"
                            } else {
                                "Als zuhause vorhanden markieren"
                            },
                            tint = if (item.isAtHome) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAddChipsManageSheet(
    customChips: List<QuickAddChipItem>,
    onAddChip: (name: String, emoji: String) -> Unit,
    onRemoveChip: (name: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nameInput by remember { mutableStateOf("") }
    var emojiInput by remember { mutableStateOf("") }

    fun submitChip() {
        val cleanName = nameInput.trim()
        if (cleanName.isEmpty()) return
        onAddChip(cleanName, emojiInput.trim())
        nameInput = ""
        emojiInput = ""
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Quick-Add Favoriten",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Eigene Schnell-Chips mit Name & Emoji verwalten",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Schließen")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = emojiInput,
                    onValueChange = { if (it.length <= 4) emojiInput = it },
                    placeholder = { Text("🛒") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.width(68.dp)
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    placeholder = { Text("Artikel (z. B. Hafermilch)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitChip() }),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalIconButton(
                    onClick = ::submitChip,
                    enabled = nameInput.isNotBlank()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Chip hinzufügen")
                }
            }

            if (customChips.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Noch keine eigenen Favoriten. Häufig manuell eingetragene Artikel werden automatisch vorgeschlagen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(customChips, key = { "manage-chip-${it.name.lowercase(Locale.GERMAN)}" }) { chip ->
                        val chipEmoji = chip.emoji.ifBlank { IngredientIconMapper.iconFor(chip.name) }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(text = chipEmoji, fontSize = 18.sp)
                                    Text(
                                        text = chip.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveChip(chip.name) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Chip entfernen",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryOrderBottomSheet(
    currentOrder: List<IngredientCategory>,
    onSaveOrder: (List<IngredientCategory>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var workingOrder by remember(currentOrder) { mutableStateOf(currentOrder) }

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
                Text(
                    text = "Supermarkt-Reihenfolge",
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(
                    onClick = {
                        workingOrder = IngredientCategory.entries.sortedBy { it.sortOrder }
                    }
                ) {
                    Text("Standard")
                }
            }

            workingOrder.forEachIndexed { index, category ->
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(text = categoryEmoji(category), fontSize = 18.sp)
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    if (index > 0) {
                                        val mutable = workingOrder.toMutableList()
                                        val moved = mutable.removeAt(index)
                                        mutable.add(index - 1, moved)
                                        workingOrder = mutable
                                    }
                                },
                                enabled = index > 0
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Nach oben")
                            }
                            IconButton(
                                onClick = {
                                    if (index < workingOrder.lastIndex) {
                                        val mutable = workingOrder.toMutableList()
                                        val moved = mutable.removeAt(index)
                                        mutable.add(index + 1, moved)
                                        workingOrder = mutable
                                    }
                                },
                                enabled = index < workingOrder.lastIndex
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Nach unten")
                            }
                        }
                    }
                }
            }

            androidx.compose.material3.Button(
                onClick = { onSaveOrder(workingOrder) },
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Reihenfolge speichern")
            }
        }
    }
}

private data class PantryQuickPreset(
    val name: String,
    val quantity: Double,
    val unit: String,
    val isStaple: Boolean
)

private val defaultPantryPresets = listOf(
    PantryQuickPreset("Gehackte Tomaten", 2.0, "Dose", false),
    PantryQuickPreset("Passierte Tomaten", 2.0, "Packung", false),
    PantryQuickPreset("Kidneybohnen", 2.0, "Dose", false),
    PantryQuickPreset("Kichererbsen", 2.0, "Dose", false),
    PantryQuickPreset("Tomatenmark", 1.0, "Tube", true),
    PantryQuickPreset("Salz", 1.0, "", true),
    PantryQuickPreset("Zucker", 1.0, "", true),
    PantryQuickPreset("Senf", 1.0, "Glas", true)
)

private val pantryUnitOptions = listOf("Dose", "Packung", "Glas", "g", "ml", "Stück")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PantryTabContent(
    pantryItems: List<PantryItem>,
    headerContent: (@Composable () -> Unit)?,
    statusBarTopPadding: androidx.compose.ui.unit.Dp,
    headerTopPadding: androidx.compose.ui.unit.Dp,
    floatingBarBottom: androidx.compose.ui.unit.Dp,
    nestedScrollConnection: NestedScrollConnection?,
    onUpsertItem: (name: String, quantity: Double, unit: String, isStaple: Boolean) -> Unit,
    onAdjustQuantity: (key: String, delta: Double) -> Unit,
    onRemoveItem: (key: String) -> Unit
) {
    var nameInput by remember { mutableStateOf("") }
    var quantityInput by remember { mutableStateOf("1") }
    var selectedUnit by remember { mutableStateOf("Dose") }
    var isStaple by remember { mutableStateOf(false) }

    val sortedItems = remember(pantryItems) {
        pantryItems.sortedBy { it.name.lowercase(Locale.GERMAN) }
    }

    fun submitNewItem() {
        val cleanName = nameInput.trim()
        if (cleanName.isEmpty()) return
        val parsedQty = IngredientAmountUtils.parseNumber(quantityInput) ?: 1.0
        onUpsertItem(cleanName, parsedQty.coerceAtLeast(0.0), selectedUnit, isStaple)
        nameInput = ""
        quantityInput = "1"
        isStaple = false
    }

    LazyColumn(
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
            top = if (headerContent != null) statusBarTopPadding else 8.dp + headerTopPadding,
            bottom = 24.dp + floatingBarBottom
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (headerContent != null) {
            item(key = "pantry-app-header") {
                headerContent()
            }
        }
        item(key = "pantry-add-card") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column {
                        Text(
                            text = "Vorratsschrank",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Vorräte werden automatisch mit deiner Einkaufsliste abgeglichen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            placeholder = { Text("Zutat (z. B. Gehackte Tomaten)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = quantityInput,
                            onValueChange = { quantityInput = it },
                            placeholder = { Text("Menge") },
                            singleLine = true,
                            enabled = !isStaple,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submitNewItem() }),
                            modifier = Modifier.width(84.dp)
                        )
                        FilledTonalIconButton(
                            onClick = ::submitNewItem,
                            enabled = nameInput.isNotBlank()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Zum Vorrat hinzufügen")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pantryUnitOptions.forEach { unit ->
                            PillFilterChip(
                                selected = selectedUnit == unit,
                                onClick = { selectedUnit = unit },
                                label = unit
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Dauer-Basis (kein Abzug)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = isStaple,
                            onCheckedChange = { isStaple = it }
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(defaultPantryPresets, key = { it.name }) { preset ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        onUpsertItem(
                                            preset.name,
                                            preset.quantity,
                                            preset.unit,
                                            preset.isStaple
                                        )
                                    }
                            ) {
                                Text(
                                    text = "+ ${preset.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (sortedItems.isEmpty()) {
            item(key = "pantry-empty") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Noch keine Vorräte eingetragen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            item(key = "pantry-list-header") {
                Text(
                    text = "Im Vorrat (${sortedItems.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }
            items(sortedItems, key = { "pantry-item-${it.key}" }) { item ->
                val stepDelta = when (item.unit.trim().lowercase(Locale.GERMAN)) {
                    "g", "ml" -> 50.0
                    "kg", "l" -> 0.5
                    else -> 1.0
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = IngredientIconMapper.iconFor(item.name),
                            fontSize = 18.sp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (item.isStaple) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "Basis",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            if (!item.isStaple && item.unit.isNotBlank()) {
                                Text(
                                    text = item.unit,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!item.isStaple) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    onClick = { onAdjustQuantity(item.key, -stepDelta) },
                                    enabled = item.quantity > 0.0,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = "Menge verringern",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = IngredientAmountUtils.formatNumber(item.quantity),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                IconButton(
                                    onClick = { onAdjustQuantity(item.key, stepDelta) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Menge erhöhen",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { onRemoveItem(item.key) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Aus Vorrat löschen",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun categoryEmoji(category: IngredientCategory): String = when (category) {
    IngredientCategory.OBST_GEMUESE -> "🥦"
    IngredientCategory.KUEHLREGAL -> "🧀"
    IngredientCategory.TROCKENSORTIMENT -> "🍝"
    IngredientCategory.TIEFKUEHL -> "❄️"
    IngredientCategory.SONSTIGES -> "🛒"
}
