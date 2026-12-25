package com.mealplanner.app.ui.common

import android.animation.ValueAnimator
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.mealplanner.app.data.media.AiDishImageGenerator
import com.mealplanner.app.data.media.DishImageProcessor
import com.mealplanner.app.data.media.ImportedRecipe
import com.mealplanner.app.data.media.RecipeTextParser
import com.mealplanner.app.data.media.RecipeUrlImporter
import com.mealplanner.app.domain.model.DefaultDishTags
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.IngredientCategoryMapper
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.usecase.IngredientAmountUtils
import com.mealplanner.app.domain.usecase.IngredientIconMapper
import com.mealplanner.app.domain.usecase.IngredientParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun CravingHeartButton(
    isCraved: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 32.dp,
    iconSize: Dp = 18.dp,
    inactiveAlpha: Float = 0.65f
) {
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val haptic = LocalHapticFeedback.current
    var isBouncing by remember { mutableStateOf(false) }

    LaunchedEffect(isCraved, isBouncing) {
        if (isCraved && isBouncing && animatorsEnabled) {
            delay(130)
            isBouncing = false
        } else if (!isCraved) {
            isBouncing = false
        }
    }

    val heartScale by animateFloatAsState(
        targetValue = if (isBouncing) 1.35f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "CravingHeartScale"
    )

    IconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (!isCraved && animatorsEnabled) {
                isBouncing = true
            }
            onClick()
        },
        modifier = modifier.size(buttonSize)
    ) {
        Icon(
            imageVector = if (isCraved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Lust drauf",
            tint = if (isCraved) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = inactiveAlpha)
            },
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    scaleX = heartScale
                    scaleY = heartScale
                }
        )
    }
}

/**
 * Borderless fully-rounded tonal FilterChip matching Material 3 Expressive Pixel styling.
 */
@Composable
fun PillFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        leadingIcon = leadingIcon,
        shape = CircleShape,
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DishMetaBadgesRow(
    dish: Dish,
    modifier: Modifier = Modifier,
    portionMultiplier: Double = 1.0,
    showCalories: Boolean = false,
    showMacros: Boolean = true
) {
    val hasMultiplier = abs(portionMultiplier - 1.0) > 0.05
    val hasCravings = dish.cravedBy.isNotEmpty()
    val hasPrep = dish.prepTimeMinutes != null
    val hasKcal = showMacros && showCalories && dish.kcal != null
    val hasProtein = showMacros && dish.proteinGrams != null
    if (!hasMultiplier && !hasCravings && !hasPrep && !hasKcal && !hasProtein) return

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (hasMultiplier) {
            MiniMetaBadge(
                text = "${IngredientAmountUtils.formatNumber(portionMultiplier)}×",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
        dish.prepTimeMinutes?.let { mins ->
            MiniMetaBadge(
                text = "⏱ ${mins}m",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        if (showMacros && showCalories) {
            dish.kcal?.let { kcal ->
                MiniMetaBadge(
                    text = "$kcal kcal",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (showMacros) {
            dish.proteinGrams?.let { protein ->
                MiniMetaBadge(
                    text = "${protein}g P",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (hasCravings) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Lust drauf",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = dish.cravedBy.values.distinct().joinToString("·"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniMetaBadge(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = CircleShape,
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun DishImageLightboxDialog(
    dish: Dish,
    onDismiss: () -> Unit
) {
    val decodedBitmap = remember(dish.imageBase64) {
        DishImageProcessor.decodeBase64ToImageBitmap(dish.imageBase64)
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = dish.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Schließen")
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    if (decodedBitmap != null) {
                        Image(
                            bitmap = decodedBitmap,
                            contentDescription = dish.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    } else {
                        DishHeroBanner(
                            imageBase64 = null,
                            fallbackCategory = dish.fallbackCategory
                        )
                    }
                }
                DishMetaBadgesRow(dish = dish, showCalories = true)
            }
        }
    }
}

/**
 * Nested tonal "Zutaten" inner card with food-emoji ingredient icons, portion scaling & actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NestedIngredientsCard(
    dish: Dish,
    pantryKeys: Set<String>,
    onReplaceClick: () -> Unit,
    onRemoveClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    portionMultiplier: Double = 1.0,
    onPortionMultiplierChange: ((Double) -> Unit)? = null,
    onStartCooking: (() -> Unit)? = null,
    onEditDish: (() -> Unit)? = null,
    onSwapDay: (() -> Unit)? = null,
    showMacros: Boolean = true
) {
    val context = LocalContext.current
    val isLightSurface = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val resolvedContainerColor = containerColor ?: if (isLightSurface) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = resolvedContainerColor,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Zutaten",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Zuletzt: ${DateFormatting.relativeLastEaten(dish.lastEatenDate)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val nutritionSummary = remember(dish.prepTimeMinutes, dish.kcal, dish.proteinGrams, showMacros) {
                listOfNotNull(
                    dish.prepTimeMinutes?.let { "$it Min." },
                    if (showMacros) dish.kcal?.let { "$it kcal" } else null,
                    if (showMacros) dish.proteinGrams?.let { "$it g Protein" } else null
                ).joinToString(" · ")
            }
            if (nutritionSummary.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = nutritionSummary,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (onPortionMultiplierChange != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Portion:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            dish.recipeUrl?.takeIf { it.isNotBlank() }?.let { url ->
                Spacer(modifier = Modifier.height(6.dp))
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
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = Uri.parse(url).host?.removePrefix("www.") ?: "Rezept-Link",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (dish.ingredients.isEmpty()) {
                Text(
                    text = "Keine Zutaten hinterlegt",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    dish.ingredients.forEach { ingredient ->
                        val isInPantry = ingredient.normalizedKey in pantryKeys
                        val emoji = IngredientIconMapper.iconFor(ingredient.name)
                        val label = IngredientAmountUtils.formatScaledLabel(
                            name = ingredient.name,
                            amount = ingredient.amount,
                            unit = ingredient.unit,
                            multiplier = portionMultiplier
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = emoji,
                                fontSize = 15.sp
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isInPantry) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (isInPantry) {
                                Icon(
                                    imageVector = Icons.Rounded.Home,
                                    contentDescription = "Zuhause vorhanden",
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (onStartCooking != null) {
                    FilledTonalButton(
                        onClick = onStartCooking,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kochen", style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (onEditDish != null) {
                    TextButton(onClick = onEditDish) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Rezept", style = MaterialTheme.typography.labelLarge)
                    }
                }
                if (onSwapDay != null) {
                    TextButton(onClick = onSwapDay) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tauschen", style = MaterialTheme.typography.labelLarge)
                    }
                }
                TextButton(onClick = onReplaceClick) {
                    Text("Ändern", style = MaterialTheme.typography.labelLarge)
                }
                TextButton(onClick = onRemoveClick) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("Entfernen", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun DishStatusMiniIcons(
    dish: Dish,
    isLeftover: Boolean = false,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
) {
    val showMealPrep = isLeftover || dish.tags.any { it.equals("Meal-Prep", ignoreCase = true) }
    val showQuick = dish.prepTimeMinutes != null && dish.prepTimeMinutes <= 20
    if (!showMealPrep && !showQuick) return

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showMealPrep) {
            Icon(
                imageVector = Icons.Rounded.Inventory2,
                contentDescription = if (isLeftover) "Reste" else "Meal-Prep",
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
        }
        if (showQuick) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = "Schnell (${dish.prepTimeMinutes} Min.)",
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
fun PartnerInitialsPill(
    initials: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = modifier
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

internal fun parsePendingIngredientDraft(
    ingredientInput: String,
    amountInput: String,
    unitInput: String,
    isBasicInput: Boolean
): List<IngredientItem> {
    val raw = ingredientInput.trim()
    if (raw.isEmpty()) return emptyList()
    return if (amountInput.isBlank() && unitInput.isBlank()) {
        IngredientParser.parseSmartPaste(raw, isBasic = isBasicInput)
    } else {
        listOf(
            IngredientItem(
                name = raw,
                amount = amountInput.trim(),
                unit = unitInput.trim(),
                isBasic = isBasicInput,
                category = IngredientCategoryMapper.detectCategory(raw)
            )
        )
    }
}

internal fun commitPendingDishInputs(
    ingredients: List<IngredientItem>,
    selectedTags: Set<String>,
    ingredientInput: String,
    amountInput: String,
    unitInput: String,
    isBasicInput: Boolean,
    customTagInput: String
): Pair<List<IngredientItem>, List<String>> {
    val pendingIngredients = parsePendingIngredientDraft(
        ingredientInput = ingredientInput,
        amountInput = amountInput,
        unitInput = unitInput,
        isBasicInput = isBasicInput
    )
    val finalIngredients = if (pendingIngredients.isNotEmpty()) {
        ingredients + pendingIngredients
    } else {
        ingredients
    }
    val cleanedTag = customTagInput.trim()
    val finalTags = buildList {
        addAll(selectedTags)
        if (cleanedTag.isNotEmpty() && selectedTags.none { it.equals(cleanedTag, ignoreCase = true) }) {
            add(cleanedTag)
        }
    }
    return finalIngredients to finalTags
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DishFormFields(
    name: String,
    onNameChange: (String) -> Unit,
    ingredients: List<IngredientItem>,
    onAddIngredients: (List<IngredientItem>) -> Unit,
    onRemoveIngredient: (Int) -> Unit,
    selectedTags: Set<String>,
    onToggleTag: (String) -> Unit,
    imageBase64: String?,
    onImageBase64Change: (String?) -> Unit,
    fallbackCategory: String,
    onFallbackCategoryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    prepTimeMinutesText: String = "",
    onPrepTimeChange: (String) -> Unit = {},
    kcalText: String = "",
    onKcalChange: (String) -> Unit = {},
    proteinGramsText: String = "",
    onProteinChange: (String) -> Unit = {},
    onUpdateIngredientCategory: ((Int, IngredientCategory) -> Unit)? = null,
    recipeUrl: String = "",
    onRecipeUrlChange: (String) -> Unit = {},
    instructions: String = "",
    onInstructionsChange: (String) -> Unit = {},
    ingredientInput: String = "",
    onIngredientInputChange: ((String) -> Unit)? = null,
    amountInput: String = "",
    onAmountInputChange: ((String) -> Unit)? = null,
    unitInput: String = "",
    onUnitInputChange: ((String) -> Unit)? = null,
    isBasicInput: Boolean = false,
    onIsBasicInputChange: ((Boolean) -> Unit)? = null,
    customTagInput: String = "",
    onCustomTagInputChange: ((String) -> Unit)? = null,
    pendingCameraUriString: String? = null,
    onPendingCameraUriStringChange: ((String?) -> Unit)? = null,
    initialImportUrl: String? = null,
    initialImportText: String? = null,
    focusUrlImport: Boolean = false,
    showHeroHeader: Boolean = false,
    onStartCooking: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val urlFocusRequester = remember { FocusRequester() }

    var fallbackIngredientInput by rememberSaveable { mutableStateOf("") }
    var fallbackAmountInput by rememberSaveable { mutableStateOf("") }
    var fallbackUnitInput by rememberSaveable { mutableStateOf("") }
    var fallbackIsBasicInput by rememberSaveable { mutableStateOf(false) }
    var fallbackCustomTagInput by rememberSaveable { mutableStateOf("") }
    var fallbackPendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }

    val activeIngredientInput = if (onIngredientInputChange != null) ingredientInput else fallbackIngredientInput
    val setIngredientInput: (String) -> Unit = onIngredientInputChange ?: { fallbackIngredientInput = it }
    val activeAmountInput = if (onAmountInputChange != null) amountInput else fallbackAmountInput
    val setAmountInput: (String) -> Unit = onAmountInputChange ?: { fallbackAmountInput = it }
    val activeUnitInput = if (onUnitInputChange != null) unitInput else fallbackUnitInput
    val setUnitInput: (String) -> Unit = onUnitInputChange ?: { fallbackUnitInput = it }
    val activeIsBasicInput = if (onIsBasicInputChange != null) isBasicInput else fallbackIsBasicInput
    val setIsBasicInput: (Boolean) -> Unit = onIsBasicInputChange ?: { fallbackIsBasicInput = it }
    val activeCustomTagInput = if (onCustomTagInputChange != null) customTagInput else fallbackCustomTagInput
    val setCustomTagInput: (String) -> Unit = onCustomTagInputChange ?: { fallbackCustomTagInput = it }
    val activePendingCameraUriString =
        if (onPendingCameraUriStringChange != null) pendingCameraUriString else fallbackPendingCameraUriString
    val setPendingCameraUriString: (String?) -> Unit =
        onPendingCameraUriStringChange ?: { fallbackPendingCameraUriString = it }

    var isProcessingImage by remember { mutableStateOf(false) }
    var imageErrorMessage by remember { mutableStateOf<String?>(null) }
    var isImportingUrl by remember { mutableStateOf(false) }
    var importStatusMessage by remember { mutableStateOf<String?>(null) }
    var showTextImport by rememberSaveable { mutableStateOf(!initialImportText.isNullOrBlank()) }
    var rawRecipeText by rememberSaveable(initialImportText) { mutableStateOf(initialImportText.orEmpty()) }
    var isImportingText by remember { mutableStateOf(false) }
    var textImportStatusMessage by remember { mutableStateOf<String?>(null) }

    suspend fun applyImportedRecipe(imported: ImportedRecipe) {
        if (name.isBlank()) onNameChange(imported.name)
        if (ingredients.isEmpty() && imported.ingredients.isNotEmpty()) {
            onAddIngredients(imported.ingredients)
        } else if (imported.ingredients.isNotEmpty()) {
            val existingKeys = ingredients.map { it.normalizedKey }.toSet()
            val newOnes = imported.ingredients.filter { it.normalizedKey !in existingKeys }
            if (newOnes.isNotEmpty()) onAddIngredients(newOnes)
        }
        if (instructions.isBlank() && imported.instructions.isNotBlank()) {
            onInstructionsChange(imported.instructions)
        }
        if (prepTimeMinutesText.isBlank() && imported.prepTimeMinutes != null) {
            onPrepTimeChange(imported.prepTimeMinutes.toString())
        }
        if (kcalText.isBlank() && imported.kcal != null) {
            onKcalChange(imported.kcal.toString())
        }
        if (proteinGramsText.isBlank() && imported.proteinGrams != null) {
            onProteinChange(imported.proteinGrams.toString())
        }
        if (imageBase64.isNullOrBlank() && imported.imageUrl != null) {
            val compressed = RecipeUrlImporter.downloadAndCompressImage(imported.imageUrl)
            if (compressed != null) onImageBase64Change(compressed)
        }
    }

    fun triggerUrlImport(targetUrl: String) {
        val trimmed = targetUrl.trim()
        if (trimmed.isEmpty() || isImportingUrl) return
        isImportingUrl = true
        importStatusMessage = null
        scope.launch {
            RecipeUrlImporter.fetchRecipeFromUrl(trimmed)
                .onSuccess { imported ->
                    applyImportedRecipe(imported)
                    importStatusMessage = "Rezept importiert: ${imported.name}"
                }
                .onFailure { err ->
                    val message = err.localizedMessage ?: "Import fehlgeschlagen."
                    importStatusMessage = message
                    if (message.contains("Rezept-Text einfügen", ignoreCase = true)) {
                        showTextImport = true
                    }
                }
            isImportingUrl = false
        }
    }

    fun triggerTextImport(targetText: String, sourceUrl: String = recipeUrl.trim()) {
        val trimmed = targetText.trim()
        if (trimmed.isEmpty() || isImportingText) return
        isImportingText = true
        textImportStatusMessage = null
        scope.launch {
            val imported = RecipeTextParser.parseRecipeText(
                rawText = trimmed,
                sourceUrl = sourceUrl
            )
            if (imported != null) {
                applyImportedRecipe(imported)
                textImportStatusMessage = "Rezept erkannt: ${imported.name}"
            } else {
                textImportStatusMessage = "Im Text konnten keine Rezeptdaten erkannt werden."
            }
            isImportingText = false
        }
    }

    LaunchedEffect(initialImportUrl, initialImportText) {
        val url = initialImportUrl?.trim().orEmpty()
        val text = initialImportText?.trim().orEmpty()
        if (url.isNotEmpty()) {
            onRecipeUrlChange(url)
        }
        if (text.isNotEmpty()) {
            showTextImport = true
            rawRecipeText = text
            triggerTextImport(text, url)
        } else if (url.isNotEmpty()) {
            triggerUrlImport(url)
        }
    }

    LaunchedEffect(focusUrlImport) {
        if (focusUrlImport) {
            delay(250)
            runCatching { urlFocusRequester.requestFocus() }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriString = activePendingCameraUriString
        setPendingCameraUriString(null)
        val uri = uriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (success && uri != null) {
            isProcessingImage = true
            imageErrorMessage = null
            scope.launch {
                try {
                    val encoded = DishImageProcessor.compressUriToWebpBase64(context, uri)
                    if (encoded != null) {
                        onImageBase64Change(encoded)
                    } else {
                        imageErrorMessage = "Foto konnte nicht komprimiert werden."
                    }
                } finally {
                    DishImageProcessor.deleteTempCameraUri(context, uri)
                    isProcessingImage = false
                }
            }
        } else if (uri != null) {
            DishImageProcessor.deleteTempCameraUri(context, uri)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingImage = true
            imageErrorMessage = null
            scope.launch {
                val encoded = DishImageProcessor.compressUriToWebpBase64(context, uri)
                if (encoded != null) {
                    onImageBase64Change(encoded)
                } else {
                    imageErrorMessage = "Bild konnte nicht verarbeitet werden."
                }
                isProcessingImage = false
            }
        }
    }

    fun submitIngredient() {
        val items = parsePendingIngredientDraft(
            ingredientInput = activeIngredientInput,
            amountInput = activeAmountInput,
            unitInput = activeUnitInput,
            isBasicInput = activeIsBasicInput
        )
        if (items.isEmpty()) return
        onAddIngredients(items)
        setIngredientInput("")
        setAmountInput("")
        setUnitInput("")
        setIsBasicInput(false)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (showHeroHeader) {
            val heroSurface = MaterialTheme.colorScheme.surfaceContainerLow
            val heroCategory = DishCategory.fromKey(fallbackCategory)
            val heroMetadata = buildList {
                add(heroCategory.labelDe)
                prepTimeMinutesText.toIntOrNull()?.takeIf { it > 0 }?.let { add("$it Min.") }
                kcalText.toIntOrNull()?.takeIf { it > 0 }?.let { add("$it kcal") }
                proteinGramsText.toIntOrNull()?.takeIf { it > 0 }?.let { add("$it g Protein") }
                if (ingredients.isNotEmpty()) add("${ingredients.size} Zutaten")
            }.joinToString(" • ")

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                DishHeroBanner(
                    imageBase64 = imageBase64,
                    fallbackCategory = fallbackCategory,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.42f to Color.Transparent,
                                0.75f to heroSurface.copy(alpha = 0.78f),
                                1.0f to heroSurface
                            )
                        )
                )

                if (isProcessingImage) {
                    Surface(
                        color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                strokeWidth = 3.dp,
                                color = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = name.trim().ifEmpty { "Neues Gericht" },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (heroMetadata.isNotEmpty()) {
                        Text(
                            text = heroMetadata,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (onStartCooking != null) {
                Button(
                    onClick = onStartCooking,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Jetzt kochen",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 1. Bild & Kategorie
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!showHeroHeader) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            DishThumbnail(
                                imageBase64 = imageBase64,
                                fallbackCategory = fallbackCategory,
                                size = 84.dp,
                                cornerRadius = 18.dp
                            )
                            if (isProcessingImage) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f),
                                    modifier = Modifier.size(84.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.5.dp,
                                            color = Color.White,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Gericht-Bild",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (imageBase64.isNullOrBlank()) {
                                    "Ohne Foto wird eine passende Kategorie-Illustration gezeigt."
                                } else {
                                    "WebP-Foto komprimiert gespeichert (${imageBase64.length / 1024} KB)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            imageErrorMessage = null
                            val uri = DishImageProcessor.createTempCameraUri(context)
                            setPendingCameraUriString(uri.toString())
                            cameraLauncher.launch(uri)
                        },
                        enabled = !isProcessingImage,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Foto", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = {
                            imageErrorMessage = null
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessingImage,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Galerie", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = {
                            if (name.isBlank()) {
                                imageErrorMessage = "Bitte zuerst einen Gerichtnamen eingeben."
                                return@FilledTonalButton
                            }
                            isProcessingImage = true
                            imageErrorMessage = null
                            scope.launch {
                                AiDishImageGenerator.generateDishImageBase64(
                                    dishName = name,
                                    ingredients = ingredients,
                                    category = DishCategory.fromKey(fallbackCategory)
                                )
                                    .onSuccess { encoded ->
                                        onImageBase64Change(encoded)
                                    }
                                    .onFailure { err ->
                                        imageErrorMessage = err.localizedMessage
                                            ?: "KI-Bild konnte nicht geladen werden."
                                    }
                                isProcessingImage = false
                            }
                        },
                        enabled = !isProcessingImage,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("KI-Bild", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }

                imageErrorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (!imageBase64.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { onImageBase64Change(null) },
                            enabled = !isProcessingImage,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Foto entfernen", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Kategorie-Illustration",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DishCategory.entries) { category ->
                            PillFilterChip(
                                selected = DishCategory.fromKey(fallbackCategory) == category,
                                onClick = { onFallbackCategoryChange(category.key) },
                                label = category.labelDe
                            )
                        }
                    }
                }
            }
        }

        // 2. Basisdaten & Import
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text("Name des Gerichts") },
                    placeholder = { Text("z. B. Pad Thai mit Tofu") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = recipeUrl,
                    onValueChange = {
                        importStatusMessage = null
                        onRecipeUrlChange(it)
                    },
                    label = { Text("Rezept-URL (optional)") },
                    placeholder = { Text("https://...") },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                    trailingIcon = {
                        if (recipeUrl.isEmpty()) {
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                                    val clipText = clipboard?.primaryClip
                                        ?.takeIf { it.itemCount > 0 }
                                        ?.getItemAt(0)
                                        ?.coerceToText(context)
                                        ?.toString()
                                        ?.trim()
                                        .orEmpty()
                                    if (clipText.isNotEmpty()) {
                                        importStatusMessage = null
                                        onRecipeUrlChange(RecipeUrlImporter.normalizeRecipeUrl(clipText) ?: clipText)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = "URL aus Zwischenablage einfügen"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(urlFocusRequester)
                )
                FilledTonalButton(
                    onClick = { triggerUrlImport(recipeUrl) },
                    enabled = recipeUrl.isNotBlank() && !isImportingUrl,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    if (isImportingUrl) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Rezept importieren",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Import", style = MaterialTheme.typography.labelMedium)
                }
            }
            importStatusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (msg.startsWith("Rezept importiert")) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTextImport = !showTextImport },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Rezept-Text einfügen (z. B. Instagram-Caption)",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Icon(
                        imageVector = if (showTextImport) {
                            Icons.Rounded.ExpandLess
                        } else {
                            Icons.Rounded.ExpandMore
                        },
                        contentDescription = if (showTextImport) "Einklappen" else "Ausklappen"
                    )
                }

                AnimatedVisibility(visible = showTextImport) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = rawRecipeText,
                            onValueChange = {
                                textImportStatusMessage = null
                                rawRecipeText = it
                            },
                            label = { Text("Rezept-Text / Caption") },
                            placeholder = { Text("Caption mit Zutaten & Zubereitung hier einfügen...") },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                                        val clipText = clipboard?.primaryClip
                                            ?.takeIf { it.itemCount > 0 }
                                            ?.getItemAt(0)
                                            ?.coerceToText(context)
                                            ?.toString()
                                            ?.trim()
                                            .orEmpty()
                                        if (clipText.isNotEmpty()) {
                                            textImportStatusMessage = null
                                            rawRecipeText = clipText
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentPaste,
                                        contentDescription = "Aus Zwischenablage einfügen"
                                    )
                                }
                            },
                            singleLine = false,
                            minLines = 3,
                            maxLines = 7,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            FilledTonalButton(
                                onClick = { triggerTextImport(rawRecipeText) },
                                enabled = rawRecipeText.isNotBlank() && !isImportingText,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                if (isImportingText) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text("Text analysieren", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        textImportStatusMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (msg.startsWith("Rezept erkannt")) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                        }
                    }
                }
            }
        }
            }
        }

        // 3. Tags
        var customTags by rememberSaveable { mutableStateOf(emptyList<String>()) }
        var showCustomTagInput by rememberSaveable { mutableStateOf(activeCustomTagInput.isNotBlank()) }

        fun submitCustomTag() {
            val cleaned = activeCustomTagInput.trim()
            if (cleaned.isNotEmpty()) {
                if (cleaned !in DefaultDishTags.presets && cleaned !in customTags) {
                    customTags = customTags + cleaned
                }
                if (selectedTags.none { it.equals(cleaned, ignoreCase = true) }) {
                    onToggleTag(cleaned)
                }
                setCustomTagInput("")
                showCustomTagInput = false
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Tags",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val allTags = (DefaultDishTags.presets + customTags + selectedTags).distinct()
                    allTags.forEach { tag ->
                        PillFilterChip(
                            selected = tag in selectedTags,
                            onClick = { onToggleTag(tag) },
                            label = tag
                        )
                    }
                    PillFilterChip(
                        selected = showCustomTagInput,
                        onClick = { showCustomTagInput = !showCustomTagInput },
                        label = "+ Tag"
                    )
                }
                AnimatedVisibility(visible = showCustomTagInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = activeCustomTagInput,
                            onValueChange = setCustomTagInput,
                            label = { Text("Eigener Tag") },
                            placeholder = { Text("z. B. Sommer") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitCustomTag() }),
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalIconButton(
                            onClick = { submitCustomTag() },
                            enabled = activeCustomTagInput.isNotBlank()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Tag hinzufügen")
                        }
                    }
                }
            }
        }

        // 4. Zeit & Nährwerte
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Zeit & Nährwerte (optional)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = prepTimeMinutesText,
                    onValueChange = { onPrepTimeChange(it.filter { ch -> ch.isDigit() }.take(3)) },
                    label = { Text("Zeit (Min.)") },
                    placeholder = { Text("20") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = kcalText,
                    onValueChange = { onKcalChange(it.filter { ch -> ch.isDigit() }.take(4)) },
                    label = { Text("kcal") },
                    placeholder = { Text("550") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = proteinGramsText,
                    onValueChange = { onProteinChange(it.filter { ch -> ch.isDigit() }.take(3)) },
                    label = { Text("Protein (g)") },
                    placeholder = { Text("35") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            }
        }

        // 5. Zubereitung
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Zubereitung / Notizen (optional)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = onInstructionsChange,
                    placeholder = { Text("1. Zwiebeln anbraten...\n2. Sauce unterrühren...") },
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 6. Zutaten
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Zutaten (${ingredients.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = activeIngredientInput,
                    onValueChange = setIngredientInput,
                    label = { Text("Zutaten (Smart-Paste oder einzeln)") },
                    placeholder = { Text("z. B. 250 g Tomaten, Basilikum") },
                    singleLine = false,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitIngredient() }),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalIconButton(
                    onClick = { submitIngredient() },
                    enabled = activeIngredientInput.isNotBlank()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Zutat hinzufügen")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = activeAmountInput,
                    onValueChange = setAmountInput,
                    label = { Text("Menge") },
                    placeholder = { Text("250") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = activeUnitInput,
                    onValueChange = setUnitInput,
                    label = { Text("Einheit") },
                    placeholder = { Text("g / Stück") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 2.dp)
                ) {
                    Checkbox(
                        checked = activeIsBasicInput,
                        onCheckedChange = setIsBasicInput
                    )
                    Text(
                        text = "Vorrat",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (ingredients.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ingredients.forEachIndexed { index, item ->
                        var showCategoryMenu by remember(index, item.name) { mutableStateOf(false) }
                        Box {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                onClick = {
                                    if (onUpdateIngredientCategory != null) {
                                        showCategoryMenu = true
                                    }
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                                ) {
                                    Text(
                                        text = IngredientIconMapper.iconFor(item.name),
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    if (item.isBasic) {
                                        Icon(
                                            imageVector = Icons.Rounded.Home,
                                            contentDescription = "Vorrat",
                                            modifier = Modifier.size(12.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Column {
                                        Text(
                                            text = item.displayLabel(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (onUpdateIngredientCategory != null) {
                                            Text(
                                                text = item.category.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRemoveIngredient(index) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Entfernen",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }

                            if (onUpdateIngredientCategory != null) {
                                DropdownMenu(
                                    expanded = showCategoryMenu,
                                    onDismissRequest = { showCategoryMenu = false }
                                ) {
                                    IngredientCategory.entries.forEach { cat ->
                                        DropdownMenuItem(
                                            text = { Text(cat.label) },
                                            onClick = {
                                                onUpdateIngredientCategory(index, cat)
                                                showCategoryMenu = false
                                            }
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
}
}
