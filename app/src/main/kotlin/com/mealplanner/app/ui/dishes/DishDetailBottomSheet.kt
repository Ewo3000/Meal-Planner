package com.mealplanner.app.ui.dishes

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.usecase.IngredientAmountUtils
import com.mealplanner.app.domain.usecase.IngredientIconMapper
import com.mealplanner.app.domain.usecase.IngredientNameNormalizer
import com.mealplanner.app.ui.common.CravingHeartButton
import com.mealplanner.app.ui.common.DateFormatting
import com.mealplanner.app.ui.common.DishHeroBanner
import com.mealplanner.app.ui.common.PastelTagChip
import com.mealplanner.app.ui.common.dishSharedHeroDestination
import com.mealplanner.app.ui.common.rememberDishAccentColor
import com.mealplanner.app.ui.cooking.parseInstructionSteps
import com.mealplanner.app.ui.theme.LocalIsDarkTheme
import kotlin.math.abs

@Composable
fun DishDetailOverlay(
    dish: Dish,
    sharedElementKey: String? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    initialPortionMultiplier: Double = 1.0,
    pantryKeys: Set<String> = emptySet(),
    onToggleCraving: () -> Unit,
    onStartCooking: (Double) -> Unit,
    onEditClick: () -> Unit,
    onScheduleClick: (() -> Unit)? = null,
    onAddIngredientsToShoppingList: ((Double) -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        DishDetailContent(
            dish = dish,
            sharedElementKey = sharedElementKey,
            animatedVisibilityScope = animatedVisibilityScope,
            initialPortionMultiplier = initialPortionMultiplier,
            pantryKeys = pantryKeys,
            onToggleCraving = onToggleCraving,
            onStartCooking = onStartCooking,
            onEditClick = onEditClick,
            onScheduleClick = onScheduleClick,
            onAddIngredientsToShoppingList = onAddIngredientsToShoppingList,
            onDismiss = onDismiss
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DishDetailBottomSheet(
    dish: Dish,
    initialPortionMultiplier: Double = 1.0,
    pantryKeys: Set<String> = emptySet(),
    onToggleCraving: () -> Unit,
    onStartCooking: (Double) -> Unit,
    onEditClick: () -> Unit,
    onScheduleClick: (() -> Unit)? = null,
    onAddIngredientsToShoppingList: ((Double) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        DishDetailContent(
            dish = dish,
            sharedElementKey = null,
            animatedVisibilityScope = null,
            initialPortionMultiplier = initialPortionMultiplier,
            pantryKeys = pantryKeys,
            onToggleCraving = onToggleCraving,
            onStartCooking = onStartCooking,
            onEditClick = onEditClick,
            onScheduleClick = onScheduleClick,
            onAddIngredientsToShoppingList = onAddIngredientsToShoppingList,
            onDismiss = onDismiss
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DishDetailContent(
    dish: Dish,
    sharedElementKey: String?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    initialPortionMultiplier: Double = 1.0,
    pantryKeys: Set<String> = emptySet(),
    onToggleCraving: () -> Unit,
    onStartCooking: (Double) -> Unit,
    onEditClick: () -> Unit,
    onScheduleClick: (() -> Unit)? = null,
    onAddIngredientsToShoppingList: ((Double) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val rawAccentColor = rememberDishAccentColor(
        dishId = dish.id,
        imageBase64 = dish.imageBase64,
        fallbackColor = MaterialTheme.colorScheme.primary
    )
    val animatedGlowColor by animateColorAsState(
        targetValue = rawAccentColor,
        animationSpec = tween(durationMillis = 480),
        label = "DishDetailGlowColor"
    )
    var portionMultiplier by remember(dish.id, initialPortionMultiplier) {
        mutableStateOf(initialPortionMultiplier.takeIf { it > 0.0 } ?: 1.0)
    }
    var ingredientsExpanded by remember(dish.id) { mutableStateOf(true) }
    var instructionsExpanded by remember(dish.id) { mutableStateOf(true) }

    val steps = remember(dish.id, dish.instructions) {
        parseInstructionSteps(dish.instructions).map { step ->
            step.replace(Regex("""^\d+[.)]\s*"""), "").trim()
        }.filter { it.isNotEmpty() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        // Subtle top ambient Palette glow behind the hero & surface overlap
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    animatedGlowColor.copy(alpha = if (isDark) 0.34f else 0.24f),
                                    animatedGlowColor.copy(alpha = if (isDark) 0.12f else 0.08f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, 220.dp.toPx()),
                                radius = size.width * 0.95f
                            )
                        )
                    }
            ) {
                // Edge-to-edge hero image / category illustration with Shared Element transition
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                ) {
                    DishHeroBanner(
                        imageBase64 = dish.imageBase64,
                        fallbackCategory = dish.fallbackCategory,
                        modifier = Modifier
                            .fillMaxSize()
                            .dishSharedHeroDestination(
                                sharedKey = sharedElementKey,
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                    )

                    // Subtle dark top-only scrim behind floating action buttons
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(108.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.48f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    // Subtle bottom Palette tint bridging image to content card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        animatedGlowColor.copy(alpha = if (isDark) 0.24f else 0.16f)
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.42f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Schließen",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.42f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            IconButton(
                                onClick = onEditClick,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Gericht bearbeiten",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Overlapping content surface with very subtle Palette top wash
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 274.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to animatedGlowColor.copy(alpha = if (isDark) 0.16f else 0.10f),
                                    0.22f to animatedGlowColor.copy(alpha = if (isDark) 0.05f else 0.03f),
                                    0.45f to Color.Transparent
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = dish.name,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        hyphens = Hyphens.Auto,
                                        lineBreak = LineBreak.Heading
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(end = 56.dp)
                                )
                                dish.lastEatenDate?.let { lastEaten ->
                                    Text(
                                        text = "Zuletzt gegessen: ${DateFormatting.relativeLastEaten(lastEaten)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            val hasStats = (dish.prepTimeMinutes ?: 0) > 0 ||
                                (dish.kcal ?: 0) > 0 ||
                                (dish.proteinGrams ?: 0) > 0
                            if (hasStats) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    dish.prepTimeMinutes?.takeIf { it > 0 }?.let { mins ->
                                        DetailQuickStat(
                                            icon = Icons.Rounded.Schedule,
                                            label = "$mins Min."
                                        )
                                    }
                                    dish.kcal?.takeIf { it > 0 }?.let { kcal ->
                                        DetailQuickStat(
                                            icon = Icons.Rounded.LocalFireDepartment,
                                            label = "$kcal kcal"
                                        )
                                    }
                                    dish.proteinGrams?.takeIf { it > 0 }?.let { protein ->
                                        DetailQuickStat(
                                            icon = Icons.Rounded.FitnessCenter,
                                            label = "$protein g Protein"
                                        )
                                    }
                                }
                            }

                            dish.recipeUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Link,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = Uri.parse(url).host?.removePrefix("www.") ?: "Rezept-Link",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (dish.tags.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Tags",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            dish.tags.forEach { tag ->
                                                PastelTagChip(tag = tag)
                                            }
                                        }
                                    }
                                }
                            }

                            // Ingredients card (expandable / collapsible)
                            val ingredientsChevronRotation by animateFloatAsState(
                                targetValue = if (ingredientsExpanded) 180f else 0f,
                                animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
                                label = "DetailIngredientsChevron"
                            )
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateContentSize(
                                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)
                                    )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { ingredientsExpanded = !ingredientsExpanded },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Zutaten (${dish.ingredients.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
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
                                                        .clickable { portionMultiplier = factor }
                                                ) {
                                                    Text(
                                                        text = "${IngredientAmountUtils.formatNumber(factor)}×",
                                                        style = MaterialTheme.typography.labelSmall,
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
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = if (ingredientsExpanded) "Einklappen" else "Ausklappen",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .rotate(ingredientsChevronRotation)
                                            )
                                        }
                                    }

                                    AnimatedVisibility(visible = ingredientsExpanded) {
                                        if (dish.ingredients.isEmpty()) {
                                            Text(
                                                text = "Keine Zutaten hinterlegt",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                dish.ingredients.forEach { ingredient ->
                                                    DetailIngredientPill(
                                                        ingredient = ingredient,
                                                        portionMultiplier = portionMultiplier
                                                    )
                                                }
                                                if (onAddIngredientsToShoppingList != null) {
                                                    val missingCount = remember(dish.ingredients, pantryKeys) {
                                                        val pantryCanonical = pantryKeys
                                                            .map { IngredientNameNormalizer.canonicalKey(it).ifBlank { it } }
                                                            .toSet()
                                                        dish.ingredients.count { ingredient ->
                                                            val cleanName = ingredient.name.trim()
                                                            if (cleanName.isEmpty() || ingredient.isBasic) {
                                                                false
                                                            } else {
                                                                val canonical = IngredientNameNormalizer.canonicalKey(cleanName)
                                                                ingredient.normalizedKey !in pantryKeys &&
                                                                    canonical !in pantryKeys &&
                                                                    canonical !in pantryCanonical
                                                            }
                                                        }
                                                    }
                                                    FilledTonalButton(
                                                        onClick = { onAddIngredientsToShoppingList(portionMultiplier) },
                                                        enabled = missingCount > 0,
                                                        shape = CircleShape,
                                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(42.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.AddShoppingCart,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(
                                                            text = if (missingCount > 0) {
                                                                "Zutaten auf Einkaufsliste ($missingCount)"
                                                            } else {
                                                                "Alle im Vorrat"
                                                            },
                                                            style = MaterialTheme.typography.labelLarge,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (steps.isNotEmpty()) {
                                val instructionsChevronRotation by animateFloatAsState(
                                    targetValue = if (instructionsExpanded) 180f else 0f,
                                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
                                    label = "DetailInstructionsChevron"
                                )
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize(
                                            animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)
                                        )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { instructionsExpanded = !instructionsExpanded },
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Zubereitung",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = if (instructionsExpanded) "Einklappen" else "Ausklappen",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .rotate(instructionsChevronRotation)
                                            )
                                        }

                                        AnimatedVisibility(visible = instructionsExpanded) {
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                steps.forEachIndexed { index, stepText ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                        verticalAlignment = Alignment.Top
                                                    ) {
                                                        Text(
                                                            text = "${index + 1}.",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                        Text(
                                                            text = stepText,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.weight(1f)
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

                    // Floating Craving Heart button on the hero/surface transition
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shadowElevation = 4.dp,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 250.dp, end = 20.dp)
                            .size(48.dp)
                    ) {
                        CravingHeartButton(
                            isCraved = dish.cravedBy.isNotEmpty(),
                            onClick = onToggleCraving,
                            buttonSize = 48.dp,
                            iconSize = 24.dp
                        )
                    }
                }
            }

            // Fixed bottom action bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onStartCooking(portionMultiplier) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Jetzt kochen",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    FilledTonalButton(
                        onClick = onEditClick,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = if (onScheduleClick != null) "Bearbeiten" else "Gericht bearbeiten",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    if (onScheduleClick != null) {
                        FilledTonalIconButton(
                            onClick = onScheduleClick,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Einplanen"
                            )
                        }
                    }
                }
            }
        }
}

@Composable
private fun DetailQuickStat(
    icon: ImageVector,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DetailIngredientPill(
    ingredient: IngredientItem,
    portionMultiplier: Double
) {
    val isLightSurface = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val pillColor = if (isLightSurface) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val quantityText = remember(ingredient.amount, ingredient.unit, portionMultiplier) {
        formatScaledQuantity(
            amount = ingredient.amount,
            unit = ingredient.unit,
            multiplier = portionMultiplier
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = pillColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = IngredientIconMapper.iconFor(ingredient.name),
                        fontSize = 16.sp
                    )
                }
            }

            Text(
                text = ingredient.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )

            if (ingredient.isBasic) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = "Vorrat",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.size(15.dp)
                )
            }

            if (quantityText.isNotEmpty()) {
                Text(
                    text = quantityText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

private fun formatScaledQuantity(
    amount: String,
    unit: String,
    multiplier: Double
): String {
    val cleanAmount = amount.trim()
    val cleanUnit = unit.trim()
    if (cleanAmount.isEmpty() && cleanUnit.isEmpty()) return ""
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
    return listOf(effectiveAmount, cleanUnit).filter { it.isNotEmpty() }.joinToString(" ")
}
