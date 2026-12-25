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
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mealplanner.app.data.local.IngredientDto
import com.mealplanner.app.data.local.toDomain
import com.mealplanner.app.data.local.toDto
import com.mealplanner.app.data.media.AiDishImageGenerator
import com.mealplanner.app.data.media.DishImageProcessor
import com.mealplanner.app.data.media.ImportedJsonRecipe
import com.mealplanner.app.data.media.RecipeJsonImporter
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.SuggestedFridgeRecipe
import com.mealplanner.app.domain.usecase.SuggestDishTagsUseCase
import com.mealplanner.app.ui.common.DishFormFields
import com.mealplanner.app.ui.common.commitPendingDishInputs
import com.mealplanner.app.ui.cooking.CookingModeDialog
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val editorDraftJson = Json { ignoreUnknownKeys = true }

private val IngredientListSaver: Saver<SnapshotStateList<IngredientItem>, String> = Saver(
    save = { list ->
        editorDraftJson.encodeToString(
            ListSerializer(IngredientDto.serializer()),
            list.map { it.toDto() }
        )
    },
    restore = { raw ->
        val restored = runCatching {
            editorDraftJson.decodeFromString(ListSerializer(IngredientDto.serializer()), raw)
                .map { it.toDomain() }
        }.getOrDefault(emptyList())
        mutableStateListOf<IngredientItem>().apply { addAll(restored) }
    }
)

private val StringSetSaver: Saver<Set<String>, ArrayList<String>> = Saver(
    save = { ArrayList(it) },
    restore = { it.toSet() }
)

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

    // All text/form/pending inputs survive Process Death via rememberSaveable (no imageBase64 in Bundle!)
    var name by rememberSaveable {
        mutableStateOf(existingDish?.name ?: initialImportJson?.title ?: initialSuggestedRecipe?.title.orEmpty())
    }
    val ingredients = rememberSaveable(saver = IngredientListSaver) {
        mutableStateListOf<IngredientItem>().apply {
            addAll(existingDish?.ingredients ?: initialImportJson?.ingredients ?: initialSuggestedRecipe?.ingredients.orEmpty())
        }
    }
    var selectedTags by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(existingDish?.tags?.toSet() ?: initialAutoTags)
    }
    var manuallyDismissedTags by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(emptySet<String>())
    }
    var autoAppliedTags by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(initialAutoTags)
    }
    var allowAutoTagging by rememberSaveable {
        mutableStateOf(
            existingDish == null ||
                initialImportUrl != null ||
                initialImportText != null ||
                initialImportJson != null ||
                initialSuggestedRecipe != null
        )
    }
    var fallbackCategory by rememberSaveable {
        mutableStateOf(initialCategory)
    }
    var manualCategorySelected by rememberSaveable {
        mutableStateOf(existingDish != null)
    }
    var prepTimeMinutesText by rememberSaveable {
        mutableStateOf(
            (existingDish?.prepTimeMinutes ?: initialImportJson?.prepTimeMinutes ?: initialSuggestedRecipe?.prepTimeMinutes)
                ?.toString()
                .orEmpty()
        )
    }
    var kcalText by rememberSaveable {
        mutableStateOf(
            (existingDish?.kcal ?: initialImportJson?.kcal ?: initialSuggestedRecipe?.kcal)
                ?.toString()
                .orEmpty()
        )
    }
    var proteinGramsText by rememberSaveable {
        mutableStateOf(
            (existingDish?.proteinGrams ?: initialImportJson?.proteinGrams ?: initialSuggestedRecipe?.proteinGrams)
                ?.toString()
                .orEmpty()
        )
    }
    var recipeUrl by rememberSaveable {
        mutableStateOf(existingDish?.recipeUrl.orEmpty())
    }
    var instructions by rememberSaveable {
        mutableStateOf(
            existingDish?.instructions
                ?: initialImportJson?.instructions
                ?: initialSuggestedRecipe?.instructions.orEmpty()
        )
    }

    // Hoisted pending ingredient/tag & camera URI inputs (survive Process Death + auto-commit on Save)
    var ingredientInput by rememberSaveable { mutableStateOf("") }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var unitInput by rememberSaveable { mutableStateOf("") }
    var isBasicInput by rememberSaveable { mutableStateOf(false) }
    var customTagInput by rememberSaveable { mutableStateOf("") }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }

    // Image is NEVER placed in Bundle/SavedStateHandle — only its short draft cache file path is saved
    var draftImageFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var imageExplicitlyRemoved by rememberSaveable { mutableStateOf(false) }
    var imageBase64 by remember {
        mutableStateOf(if (imageExplicitlyRemoved) null else existingDish?.imageBase64)
    }

    LaunchedEffect(draftImageFilePath) {
        val path = draftImageFilePath
        if (!path.isNullOrBlank() && imageBase64 == null && !imageExplicitlyRemoved) {
            val restored = DishImageProcessor.readDraftBase64(path)
            if (restored != null) {
                imageBase64 = restored
            }
        }
    }

    LaunchedEffect(existingDish?.id) {
        if (existingDish != null && draftImageFilePath == null && !imageExplicitlyRemoved && imageBase64 == null) {
            imageBase64 = existingDish.imageBase64
        }
    }

    fun updateDraftImage(encoded: String?) {
        if (encoded.isNullOrBlank()) {
            imageBase64 = null
            imageExplicitlyRemoved = true
            DishImageProcessor.deleteDraftImageFile(draftImageFilePath)
            draftImageFilePath = null
        } else {
            imageBase64 = encoded
            imageExplicitlyRemoved = false
            val currentPath = draftImageFilePath
            scope.launch {
                val savedPath = DishImageProcessor.saveDraftBase64(context, encoded, currentPath)
                if (savedPath != null) {
                    draftImageFilePath = savedPath
                }
            }
        }
    }

    fun cleanupDraftAndDismiss() {
        DishImageProcessor.deleteDraftImageFile(draftImageFilePath)
        draftImageFilePath = null
        onDismiss()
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
    var isSubmitting by remember { mutableStateOf(false) }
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
                    updateDraftImage(encoded)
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
        onDismissRequest = ::cleanupDraftAndDismiss,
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
                    IconButton(onClick = ::cleanupDraftAndDismiss) {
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
                    onImageBase64Change = ::updateDraftImage,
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
                    onPendingCameraUriStringChange = { pendingCameraUriString = it },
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
                        enabled = !isSubmitting,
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
                        if (isSubmitting) return@Button
                        val trimmedName = name.trim()
                        if (trimmedName.isEmpty()) {
                            isSubmitting = false
                            return@Button
                        }
                        isSubmitting = true
                        val (finalIngredients, finalTags) = commitPendingDishInputs(
                            ingredients = ingredients.toList(),
                            selectedTags = selectedTags,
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
                        DishImageProcessor.deleteDraftImageFile(draftImageFilePath)
                        draftImageFilePath = null
                        onSave(
                            existingDish?.id,
                            trimmedName,
                            finalIngredients,
                            finalTags,
                            imageBase64,
                            fallbackCategory,
                            prepTimeMinutesText.toIntOrNull(),
                            kcalText.toIntOrNull(),
                            proteinGramsText.toIntOrNull(),
                            recipeUrl.trim().takeIf { it.isNotEmpty() },
                            instructions.trim()
                        )
                    },
                    enabled = name.isNotBlank() && !isSubmitting,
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
                        DishImageProcessor.deleteDraftImageFile(draftImageFilePath)
                        draftImageFilePath = null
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
