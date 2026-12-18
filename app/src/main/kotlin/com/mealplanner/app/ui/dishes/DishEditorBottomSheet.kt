package com.mealplanner.app.ui.dishes

import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mealplanner.app.data.media.AiDishImageGenerator
import com.mealplanner.app.data.media.ImportedJsonRecipe
import com.mealplanner.app.data.media.RecipeJsonImporter
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.SuggestedFridgeRecipe
import com.mealplanner.app.domain.usecase.SuggestDishTagsUseCase
import com.mealplanner.app.ui.common.DishFormFields
import com.mealplanner.app.ui.cooking.CookingModeDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DishEditorBottomSheet(
    existingDish: Dish?,
    initialImportUrl: String? = null,
    initialImportText: String? = null,
    initialImportJson: ImportedJsonRecipe? = null,
    initialSuggestedRecipe: SuggestedFridgeRecipe? = null,
    focusUrlImport: Boolean = false,
    onSave: (
        id: String?,
        name: String,
        ingredients: List<IngredientItem>,
        tags: List<String>,
        imageBase64: String?,
        fallbackCategory: String,
        prepTimeMinutes: Int?,
        kcal: Int?,
        proteinGrams: Int?,
        recipeUrl: String?,
        instructions: String
    ) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val suggestTags = remember { SuggestDishTagsUseCase() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val initialCategory = remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        existingDish?.fallbackCategory
            ?: initialImportJson?.let { DishCategory.inferFrom(it.title, it.tags).key }
            ?: initialSuggestedRecipe?.let { DishCategory.inferFrom(it.title).key }
            ?: DishCategory.DEFAULT.key
    }
    val initialAutoTags = remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        if (existingDish == null && initialImportJson != null) {
            initialImportJson.tags.toSet()
        } else if (existingDish == null && initialSuggestedRecipe != null) {
            suggestTags(
                dishName = initialSuggestedRecipe.title,
                ingredients = initialSuggestedRecipe.ingredients,
                fallbackCategory = initialCategory,
                prepTimeMinutes = initialSuggestedRecipe.prepTimeMinutes,
                proteinGrams = initialSuggestedRecipe.proteinGrams
            )
        } else {
            emptySet()
        }
    }

    var name by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(existingDish?.name ?: initialImportJson?.title ?: initialSuggestedRecipe?.title.orEmpty())
    }
    val ingredients = remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateListOf<IngredientItem>().apply {
            addAll(existingDish?.ingredients ?: initialImportJson?.ingredients ?: initialSuggestedRecipe?.ingredients.orEmpty())
        }
    }
    var selectedTags by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(existingDish?.tags?.toSet() ?: initialAutoTags)
    }
    var manuallyDismissedTags by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(emptySet<String>())
    }
    var autoAppliedTags by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(initialAutoTags)
    }
    var allowAutoTagging by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(
            existingDish == null ||
                initialImportUrl != null ||
                initialImportText != null ||
                initialImportJson != null ||
                initialSuggestedRecipe != null
        )
    }
    var imageBase64 by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(existingDish?.imageBase64)
    }
    var fallbackCategory by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(initialCategory)
    }
    var manualCategorySelected by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(existingDish != null)
    }
    var prepTimeMinutesText by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(
            (existingDish?.prepTimeMinutes ?: initialImportJson?.prepTimeMinutes ?: initialSuggestedRecipe?.prepTimeMinutes)
                ?.toString()
                .orEmpty()
        )
    }
    var kcalText by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(
            (existingDish?.kcal ?: initialImportJson?.kcal ?: initialSuggestedRecipe?.kcal)
                ?.toString()
                .orEmpty()
        )
    }
    var proteinGramsText by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(
            (existingDish?.proteinGrams ?: initialImportJson?.proteinGrams ?: initialSuggestedRecipe?.proteinGrams)
                ?.toString()
                .orEmpty()
        )
    }
    var recipeUrl by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(existingDish?.recipeUrl.orEmpty())
    }
    var instructions by remember(existingDish?.id, initialImportUrl, initialImportText, initialImportJson, initialSuggestedRecipe) {
        mutableStateOf(
            existingDish?.instructions
                ?: initialImportJson?.instructions
                ?: initialSuggestedRecipe?.instructions.orEmpty()
        )
    }
    var jsonImportStatusMessage by remember(existingDish?.id, initialImportJson) {
        mutableStateOf<String?>(null)
    }
    var jsonImportIsError by remember(existingDish?.id, initialImportJson) {
        mutableStateOf(false)
    }
    var isGeneratingJsonImage by remember(existingDish?.id, initialImportJson) {
        mutableStateOf(false)
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCookingMode by remember { mutableStateOf(false) }

    fun triggerImageGenerationFromPrompt(
        prompt: String,
        dishName: String,
        dishIngredients: List<IngredientItem>,
        categoryKey: String
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() || !imageBase64.isNullOrBlank() || isGeneratingJsonImage) return
        isGeneratingJsonImage = true
        scope.launch {
            AiDishImageGenerator.generateDishImageBase64(
                dishName = dishName,
                ingredients = dishIngredients,
                category = DishCategory.fromKey(categoryKey),
                customPrompt = cleanPrompt
            ).onSuccess { encoded ->
                if (imageBase64.isNullOrBlank()) {
                    imageBase64 = encoded
                }
            }.onFailure { err ->
                jsonImportStatusMessage = err.localizedMessage ?: "KI-Bild konnte nicht generiert werden."
                jsonImportIsError = true
            }
            isGeneratingJsonImage = false
        }
    }

    fun applyJsonRecipe(imported: ImportedJsonRecipe) {
        allowAutoTagging = true
        name = imported.title
        ingredients.clear()
        ingredients.addAll(imported.ingredients)
        selectedTags = imported.tags.toSet()
        autoAppliedTags = emptySet()
        manuallyDismissedTags = emptySet()
        val resolvedCategory = if (manualCategorySelected) {
            fallbackCategory
        } else {
            DishCategory.inferFrom(imported.title, imported.tags).key
        }
        fallbackCategory = resolvedCategory
        prepTimeMinutesText = imported.prepTimeMinutes?.toString().orEmpty()
        kcalText = imported.kcal?.toString().orEmpty()
        proteinGramsText = imported.proteinGrams?.toString().orEmpty()
        instructions = imported.instructions
        jsonImportIsError = false
        jsonImportStatusMessage = "KI-Rezept geladen: ${imported.title}"
        val prompt = imported.imagePrompt
        if (!prompt.isNullOrBlank() && imageBase64.isNullOrBlank()) {
            triggerImageGenerationFromPrompt(
                prompt = prompt,
                dishName = imported.title,
                dishIngredients = imported.ingredients,
                categoryKey = resolvedCategory
            )
        }
    }

    LaunchedEffect(initialImportJson) {
        val imported = initialImportJson ?: return@LaunchedEffect
        jsonImportIsError = false
        jsonImportStatusMessage = "KI-Rezept geladen: ${imported.title}"
        val prompt = imported.imagePrompt
        if (!prompt.isNullOrBlank() && imageBase64.isNullOrBlank()) {
            triggerImageGenerationFromPrompt(
                prompt = prompt,
                dishName = imported.title,
                dishIngredients = imported.ingredients,
                categoryKey = fallbackCategory
            )
        }
    }

    LaunchedEffect(
        allowAutoTagging,
        name,
        ingredients.size,
        ingredients.toList(),
        fallbackCategory,
        prepTimeMinutesText,
        proteinGramsText
    ) {
        if (!allowAutoTagging) return@LaunchedEffect
        val suggested = suggestTags(
            dishName = name,
            ingredients = ingredients.toList(),
            fallbackCategory = fallbackCategory,
            prepTimeMinutes = prepTimeMinutesText.toIntOrNull(),
            proteinGrams = proteinGramsText.toIntOrNull()
        )
        val toAdd = suggested - manuallyDismissedTags - selectedTags
        val toRemove = autoAppliedTags - suggested
        if (toAdd.isNotEmpty() || toRemove.isNotEmpty()) {
            selectedTags = (selectedTags - toRemove) + toAdd
            autoAppliedTags = (autoAppliedTags - toRemove) + toAdd
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (existingDish == null) "Neues Gericht" else "Gericht bearbeiten",
                    style = MaterialTheme.typography.titleLarge
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (existingDish == null) {
                        FilledTonalButton(
                            onClick = {
                                val clipboard = context.getSystemService(ClipboardManager::class.java)
                                val clipText = clipboard?.primaryClip
                                    ?.takeIf { it.itemCount > 0 }
                                    ?.getItemAt(0)
                                    ?.coerceToText(context)
                                    ?.toString()
                                    .orEmpty()
                                val imported = RecipeJsonImporter.parse(clipText)
                                if (imported != null) {
                                    applyJsonRecipe(imported)
                                } else {
                                    jsonImportIsError = true
                                    jsonImportStatusMessage = if (clipText.isBlank()) {
                                        "Zwischenablage ist leer."
                                    } else {
                                        "Kein gültiges MealPlanner-Rezept-JSON in der Zwischenablage gefunden."
                                    }
                                }
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("KI-JSON einfügen", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Schließen")
                    }
                }
            }

            if (isGeneratingJsonImage || jsonImportStatusMessage != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isGeneratingJsonImage) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = if (isGeneratingJsonImage) {
                            "KI-Bild wird aus imagePrompt generiert…"
                        } else {
                            jsonImportStatusMessage.orEmpty()
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (jsonImportIsError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                DishFormFields(
                    name = name,
                    onNameChange = { updated ->
                        allowAutoTagging = true
                        name = updated
                        if (!manualCategorySelected) {
                            fallbackCategory = DishCategory.inferFrom(updated, selectedTags.toList()).key
                        }
                    },
                    ingredients = ingredients,
                    onAddIngredients = {
                        allowAutoTagging = true
                        ingredients.addAll(it)
                    },
                    onRemoveIngredient = { index ->
                        allowAutoTagging = true
                        ingredients.removeAt(index)
                    },
                    selectedTags = selectedTags,
                    onToggleTag = { tag ->
                        if (tag in selectedTags) {
                            selectedTags = selectedTags - tag
                            manuallyDismissedTags = manuallyDismissedTags + tag
                            autoAppliedTags = autoAppliedTags - tag
                        } else {
                            selectedTags = selectedTags + tag
                            manuallyDismissedTags = manuallyDismissedTags - tag
                            autoAppliedTags = autoAppliedTags - tag
                        }
                    },
                    imageBase64 = imageBase64,
                    onImageBase64Change = { imageBase64 = it },
                    fallbackCategory = fallbackCategory,
                    onFallbackCategoryChange = {
                        allowAutoTagging = true
                        manualCategorySelected = true
                        fallbackCategory = it
                    },
                    prepTimeMinutesText = prepTimeMinutesText,
                    onPrepTimeChange = {
                        allowAutoTagging = true
                        prepTimeMinutesText = it
                    },
                    kcalText = kcalText,
                    onKcalChange = { kcalText = it },
                    proteinGramsText = proteinGramsText,
                    onProteinChange = {
                        allowAutoTagging = true
                        proteinGramsText = it
                    },
                    onUpdateIngredientCategory = { index, category ->
                        if (index in ingredients.indices) {
                            ingredients[index] = ingredients[index].copy(category = category)
                        }
                    },
                    recipeUrl = recipeUrl,
                    onRecipeUrlChange = { recipeUrl = it },
                    instructions = instructions,
                    onInstructionsChange = { instructions = it },
                    initialImportUrl = initialImportUrl,
                    initialImportText = initialImportText,
                    focusUrlImport = focusUrlImport,
                    showHeroHeader = true,
                    onStartCooking = if (existingDish != null) {
                        { showCookingMode = true }
                    } else {
                        null
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existingDish != null) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        shape = CircleShape,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Löschen")
                    }
                }

                Button(
                    onClick = {
                        onSave(
                            existingDish?.id,
                            name,
                            ingredients.toList(),
                            selectedTags.toList(),
                            imageBase64,
                            fallbackCategory,
                            prepTimeMinutesText.toIntOrNull(),
                            kcalText.toIntOrNull(),
                            proteinGramsText.toIntOrNull(),
                            recipeUrl.trim().takeIf { it.isNotEmpty() },
                            instructions.trim()
                        )
                    },
                    enabled = name.isNotBlank(),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(if (existingDish == null) "Gericht speichern" else "Änderungen speichern")
                }
            }
        }
    }

    if (showDeleteConfirm && existingDish != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Gericht löschen?") },
            text = {
                Text("„${existingDish.name}“ wird dauerhaft gelöscht und aus allen geplanten Tagen entfernt.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existingDish.id)
                    }
                ) {
                    Text("Löschen", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }

    if (showCookingMode && existingDish != null) {
        val liveDish = existingDish.copy(
            name = name.trim().ifEmpty { existingDish.name },
            ingredients = ingredients.toList(),
            tags = selectedTags.toList(),
            imageBase64 = imageBase64,
            fallbackCategory = fallbackCategory,
            prepTimeMinutes = prepTimeMinutesText.toIntOrNull(),
            kcal = kcalText.toIntOrNull(),
            proteinGrams = proteinGramsText.toIntOrNull(),
            recipeUrl = recipeUrl.trim().takeIf { it.isNotEmpty() },
            instructions = instructions.trim()
        )
        CookingModeDialog(
            dish = liveDish,
            onEditDish = { showCookingMode = false },
            onDismiss = { showCookingMode = false }
        )
    }
}
