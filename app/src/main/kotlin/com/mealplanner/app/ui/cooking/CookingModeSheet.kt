package com.mealplanner.app.ui.cooking

import androidx.compose.runtime.staticCompositionLocalOf
import android.app.Activity
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.usecase.IngredientAmountUtils
import com.mealplanner.app.domain.usecase.IngredientIconMapper
import com.mealplanner.app.ui.common.DishMetaBadgesRow
import com.mealplanner.app.ui.common.DishThumbnail
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.math.abs

@Serializable
internal data class ActiveCookingTimer(
    val id: Long,
    val label: String,
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val isRunning: Boolean,
    val endEpochMillis: Long? = null
)

private val cookingTimerJson = Json { ignoreUnknownKeys = true }

private val ActiveCookingTimersSaver: Saver<List<ActiveCookingTimer>, String> = Saver(
    save = { list ->
        cookingTimerJson.encodeToString(ListSerializer(ActiveCookingTimer.serializer()), list)
    },
    restore = { raw ->
        runCatching {
            cookingTimerJson.decodeFromString(ListSerializer(ActiveCookingTimer.serializer()), raw)
        }.getOrDefault(emptyList())
    }
)

private val IntSetSaver: Saver<Set<Int>, ArrayList<Int>> = Saver(
    save = { ArrayList(it) },
    restore = { it.toSet() }
)

private val durationMinutesRegex = Regex("""(\d+)\s*(?:minuten|minute|min\.?)""", RegexOption.IGNORE_CASE)
private val durationHoursRegex = Regex("""(\d+)\s*(?:stunden|stunde|std\.?)""", RegexOption.IGNORE_CASE)

internal fun detectTimerMinutesInText(text: String): List<Int> {
    if (text.isBlank()) return emptyList()
    val found = linkedSetOf<Int>()
    durationMinutesRegex.findAll(text).forEach { match ->
        match.groupValues[1].toIntOrNull()?.takeIf { it in 1..240 }?.let(found::add)
    }
    durationHoursRegex.findAll(text).forEach { match ->
        match.groupValues[1].toIntOrNull()?.takeIf { it in 1..6 }?.let { found.add(it * 60) }
    }
    return found.toList()
}

private fun detectTimerMinutes(dish: Dish): List<Int> {
    val found = linkedSetOf<Int>()
    found.addAll(detectTimerMinutesInText(dish.instructions))
    dish.prepTimeMinutes?.takeIf { it in 1..240 }?.let(found::add)
    return found.toList()
}

internal fun parseInstructionSteps(raw: String): List<String> {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return emptyList()
    val byParagraph = trimmed.split(Regex("""\n\s*\n"""))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    return if (byParagraph.size >= 2) {
        byParagraph
    } else {
        trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
    }
}

internal fun computeTimerRemainingSeconds(
    endEpochMillis: Long?,
    pausedRemainingSeconds: Int,
    isRunning: Boolean,
    nowMillis: Long
): Int {
    if (!isRunning) return pausedRemainingSeconds.coerceAtLeast(0)
    if (endEpochMillis == null) return pausedRemainingSeconds.coerceAtLeast(0)
    val diffMillis = endEpochMillis - nowMillis
    if (diffMillis <= 0L) return 0
    return ((diffMillis + 999L) / 1_000L).toInt()
}

internal fun createRunningCookingTimer(
    id: Long,
    label: String,
    totalSeconds: Int,
    nowMillis: Long
): ActiveCookingTimer {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    return ActiveCookingTimer(
        id = id,
        label = label,
        totalSeconds = safeSeconds,
        remainingSeconds = safeSeconds,
        isRunning = safeSeconds > 0,
        endEpochMillis = if (safeSeconds > 0) nowMillis + safeSeconds * 1_000L else null
    )
}

internal fun toggleCookingTimerRunning(
    timer: ActiveCookingTimer,
    nowMillis: Long
): ActiveCookingTimer {
    if (timer.isRunning) {
        val currentRemaining = computeTimerRemainingSeconds(
            endEpochMillis = timer.endEpochMillis,
            pausedRemainingSeconds = timer.remainingSeconds,
            isRunning = true,
            nowMillis = nowMillis
        )
        return timer.copy(
            remainingSeconds = currentRemaining,
            isRunning = false,
            endEpochMillis = null
        )
    }
    if (timer.remainingSeconds <= 0) return timer
    return timer.copy(
        isRunning = true,
        endEpochMillis = nowMillis + timer.remainingSeconds * 1_000L
    )
}

internal fun resetCookingTimer(timer: ActiveCookingTimer): ActiveCookingTimer =
    timer.copy(
        remainingSeconds = timer.totalSeconds,
        isRunning = false,
        endEpochMillis = null
    )

internal fun reconcileActiveTimers(
    timers: List<ActiveCookingTimer>,
    nowMillis: Long
): Pair<List<ActiveCookingTimer>, Boolean> {
    var anyFinishedNow = false
    val updated = timers.map { timer ->
        if (timer.isRunning && timer.remainingSeconds > 0) {
            val nextRemaining = if (timer.endEpochMillis != null) {
                computeTimerRemainingSeconds(
                    endEpochMillis = timer.endEpochMillis,
                    pausedRemainingSeconds = timer.remainingSeconds,
                    isRunning = true,
                    nowMillis = nowMillis
                )
            } else {
                (timer.remainingSeconds - 1).coerceAtLeast(0)
            }
            if (nextRemaining == 0) anyFinishedNow = true
            timer.copy(
                remainingSeconds = nextRemaining,
                isRunning = nextRemaining > 0,
                endEpochMillis = if (nextRemaining > 0) timer.endEpochMillis else null
            )
        } else {
            timer
        }
    }
    return updated to anyFinishedNow
}

internal fun tickActiveTimers(
    timers: List<ActiveCookingTimer>,
    nowMillis: Long = System.currentTimeMillis()
): Pair<List<ActiveCookingTimer>, Boolean> = reconcileActiveTimers(timers, nowMillis)

val LocalOnCookingSessionCompleted = staticCompositionLocalOf<() -> Unit> { {} }

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CookingModeDialog(
    dish: Dish,
    initialPortionMultiplier: Double = 1.0,
    onEditDish: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val onCookingSessionCompleted = LocalOnCookingSessionCompleted.current

    // Keep Pixel screen awake during cooking
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var portionMultiplier by rememberSaveable(dish.id, initialPortionMultiplier) {
        mutableStateOf(initialPortionMultiplier.takeIf { it > 0.0 } ?: 1.0)
    }
    var checkedIngredientIndices by rememberSaveable(dish.id, stateSaver = IntSetSaver) {
        mutableStateOf(setOf<Int>())
    }
    var completedStepIndices by rememberSaveable(dish.id, stateSaver = IntSetSaver) {
        mutableStateOf(setOf<Int>())
    }
    var isFocusMode by rememberSaveable(dish.id) { mutableStateOf(false) }
    var activeStepIndex by rememberSaveable(dish.id) { mutableIntStateOf(0) }
    var showIngredientsSheet by remember(dish.id) { mutableStateOf(false) }

    val timerCandidates = remember(dish.id, dish.instructions, dish.prepTimeMinutes) {
        detectTimerMinutes(dish)
    }
    val steps = remember(dish.id, dish.instructions) {
        parseInstructionSteps(dish.instructions)
    }

    // Parallel wall-clock countdown timers surviving background freeze & Process Death
    var activeTimers by rememberSaveable(dish.id, stateSaver = ActiveCookingTimersSaver) {
        mutableStateOf<List<ActiveCookingTimer>>(emptyList())
    }
    var nextTimerId by rememberSaveable(dish.id) { mutableLongStateOf(1L) }

    fun notifyTimerFinished() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            val tone = runCatching {
                ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            }.getOrNull()
            if (tone != null) {
                try {
                    runCatching { tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 450) }
                    delay(500)
                } finally {
                    runCatching { tone.release() }
                }
            }
        }
    }

    fun syncTimersWithClock(nowMillis: Long = System.currentTimeMillis()) {
        if (activeTimers.none { it.isRunning && it.remainingSeconds > 0 }) return
        val (updated, anyFinishedNow) = reconcileActiveTimers(activeTimers, nowMillis)
        if (updated != activeTimers) {
            activeTimers = updated
        }
        if (anyFinishedNow) {
            notifyTimerFinished()
        }
    }

    // Immediately reconcile timers on restore (Process Death / rotation) and on ON_RESUME after background
    LaunchedEffect(dish.id) {
        syncTimersWithClock()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                syncTimersWithClock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val hasRunningTimer = activeTimers.any { it.isRunning && it.remainingSeconds > 0 }
    LaunchedEffect(hasRunningTimer) {
        while (hasRunningTimer) {
            delay(250L)
            syncTimersWithClock()
            if (activeTimers.none { it.isRunning && it.remainingSeconds > 0 }) break
        }
    }

    fun startInAppTimer(minutes: Int, customLabel: String? = null) {
        val secs = minutes * 60
        val label = customLabel ?: "$minutes Min."
        val id = nextTimerId++
        activeTimers = activeTimers + createRunningCookingTimer(
            id = id,
            label = label,
            totalSeconds = secs,
            nowMillis = System.currentTimeMillis()
        )
    }

    fun toggleTimerRunning(id: Long) {
        val now = System.currentTimeMillis()
        activeTimers = activeTimers.map { timer ->
            if (timer.id == id) {
                toggleCookingTimerRunning(timer, now)
            } else {
                timer
            }
        }
    }

    fun resetTimer(id: Long) {
        activeTimers = activeTimers.map { timer ->
            if (timer.id == id) resetCookingTimer(timer) else timer
        }
    }

    fun removeTimer(id: Long) {
        activeTimers = activeTimers.filterNot { it.id == id }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        DishThumbnail(
                            imageBase64 = dish.imageBase64,
                            fallbackCategory = dish.fallbackCategory,
                            size = 44.dp,
                            cornerRadius = 12.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kochmodus",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = dish.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    dish.recipeUrl?.takeIf { it.isNotBlank() }?.let { url ->
                        IconButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "Rezept im Browser öffnen"
                            )
                        }
                    }
                    IconButton(onClick = onEditDish) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Gericht bearbeiten"
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Kochmodus schließen"
                        )
                    }
                }

                // Segmented Toggle: Übersicht / Fokus
                CookingModeSegmentedToggle(
                    isFocusMode = isFocusMode,
                    onSelectMode = { focus -> isFocusMode = focus },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )

                // Parallel Active Timers Bar
                AnimatedVisibility(visible = activeTimers.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(activeTimers, key = { it.id }) { timer ->
                            ActiveCookingTimerCard(
                                timer = timer,
                                singleTimer = activeTimers.size == 1,
                                onToggleRun = { toggleTimerRunning(timer.id) },
                                onReset = { resetTimer(timer.id) },
                                onDismiss = { removeTimer(timer.id) },
                                modifier = if (activeTimers.size == 1) {
                                    Modifier.fillParentMaxWidth()
                                } else {
                                    Modifier.width(248.dp)
                                }
                            )
                        }
                    }
                }

                if (isFocusMode) {
                    CookingFocusContent(
                        dish = dish,
                        steps = steps,
                        activeStepIndex = activeStepIndex,
                        completedStepIndices = completedStepIndices,
                        onSelectStepIndex = { activeStepIndex = it },
                        onToggleStepCompleted = { idx ->
                            completedStepIndices = if (idx in completedStepIndices) {
                                completedStepIndices - idx
                            } else {
                                completedStepIndices + idx
                            }
                        },
                        onMarkStepCompleted = { idx ->
                            completedStepIndices = completedStepIndices + idx
                        },
                        onOpenIngredientsSheet = { showIngredientsSheet = true },
                        onStartInAppTimer = { mins, label -> startInAppTimer(mins, label) },
                        onOpenEditSteps = {
                            onDismiss()
                            onEditDish()
                        },
                        onFinishCooking = {
                            onCookingSessionCompleted()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DishMetaBadgesRow(
                                    dish = dish,
                                    portionMultiplier = portionMultiplier,
                                    showCalories = true
                                )
                                PortionMultiplierRow(
                                    portionMultiplier = portionMultiplier,
                                    onSelectMultiplier = { portionMultiplier = it }
                                )
                            }
                        }

                        if (timerCandidates.isNotEmpty()) {
                            item {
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
                                            text = "Schnell-Timer",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            timerCandidates.forEach { mins ->
                                                FilledTonalButton(
                                                    onClick = { startInAppTimer(mins) },
                                                    shape = CircleShape,
                                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Timer,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("$mins Min.")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Zutaten (${dish.ingredients.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (dish.ingredients.isEmpty()) {
                            item {
                                Text(
                                    text = "Keine Zutaten hinterlegt.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            itemsIndexed(dish.ingredients) { index, ingredient ->
                                CookingIngredientRow(
                                    ingredient = ingredient,
                                    portionMultiplier = portionMultiplier,
                                    isChecked = index in checkedIngredientIndices,
                                    onToggle = {
                                        checkedIngredientIndices = if (index in checkedIngredientIndices) {
                                            checkedIngredientIndices - index
                                        } else {
                                            checkedIngredientIndices + index
                                        }
                                    }
                                )
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Zubereitung",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (steps.isEmpty()) {
                            item {
                                EmptyStepsCard(
                                    onEditSteps = {
                                        onDismiss()
                                        onEditDish()
                                    }
                                )
                            }
                        } else {
                            itemsIndexed(steps) { index, stepText ->
                                val isDone = index in completedStepIndices
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (isDone) {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable {
                                            completedStepIndices = if (isDone) {
                                                completedStepIndices - index
                                            } else {
                                                completedStepIndices + index
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isDone) {
                                                Icons.Rounded.CheckCircle
                                            } else {
                                                Icons.Rounded.RadioButtonUnchecked
                                            },
                                            contentDescription = null,
                                            tint = if (isDone) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(20.dp)
                                        )
                                        Text(
                                            text = stepText,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = if (isDone) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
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

    if (showIngredientsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showIngredientsSheet = false },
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
                        text = "Zutaten (${dish.ingredients.size})",
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = { showIngredientsSheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Schließen")
                    }
                }

                PortionMultiplierRow(
                    portionMultiplier = portionMultiplier,
                    onSelectMultiplier = { portionMultiplier = it }
                )

                if (dish.ingredients.isEmpty()) {
                    Text(
                        text = "Keine Zutaten hinterlegt.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(dish.ingredients) { index, ingredient ->
                            CookingIngredientRow(
                                ingredient = ingredient,
                                portionMultiplier = portionMultiplier,
                                isChecked = index in checkedIngredientIndices,
                                onToggle = {
                                    checkedIngredientIndices = if (index in checkedIngredientIndices) {
                                        checkedIngredientIndices - index
                                    } else {
                                        checkedIngredientIndices + index
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CookingModeSegmentedToggle(
    isFocusMode: Boolean,
    onSelectMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(false to "Übersicht", true to "Fokus").forEach { (focusOption, label) ->
                val selected = isFocusMode == focusOption
                Surface(
                    shape = CircleShape,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable { onSelectMode(focusOption) }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveCookingTimerCard(
    timer: ActiveCookingTimer,
    singleTimer: Boolean,
    onToggleRun: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mins = timer.remainingSeconds / 60
    val secs = timer.remainingSeconds % 60
    val timeLabel = String.format("%02d:%02d", mins, secs)
    val isDone = timer.remainingSeconds == 0
    val containerColor = if (isDone) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isDone) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .then(if (isDone) Modifier.clickable(onClick = onDismiss) else Modifier)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = timer.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isDone) "Fertig!" else timeLabel,
                            style = if (singleTimer) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            fontWeight = FontWeight.Bold,
                            color = contentColor
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isDone) {
                        IconButton(
                            onClick = onToggleRun,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (timer.isRunning) "Pause" else "Start",
                                tint = contentColor
                            )
                        }
                    }
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Zurücksetzen",
                            tint = contentColor
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Timer schließen",
                            tint = contentColor
                        )
                    }
                }
            }
            if (timer.totalSeconds > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                val progress = 1f - (timer.remainingSeconds.toFloat() / timer.totalSeconds.toFloat())
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CookingFocusContent(
    dish: Dish,
    steps: List<String>,
    activeStepIndex: Int,
    completedStepIndices: Set<Int>,
    onSelectStepIndex: (Int) -> Unit,
    onToggleStepCompleted: (Int) -> Unit,
    onMarkStepCompleted: (Int) -> Unit,
    onOpenIngredientsSheet: () -> Unit,
    onStartInAppTimer: (Int, String?) -> Unit,
    onOpenEditSteps: () -> Unit,
    onFinishCooking: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (steps.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStepsCard(onEditSteps = onOpenEditSteps)
        }
        return
    }

    val safeIndex = activeStepIndex.coerceIn(0, steps.lastIndex)
    val currentStepText = steps[safeIndex]
    val isStepDone = safeIndex in completedStepIndices
    val isLastStep = safeIndex == steps.lastIndex
    val stepTimers = remember(safeIndex, currentStepText) {
        detectTimerMinutesInText(currentStepText)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Schritt ${safeIndex + 1} von ${steps.size}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            FilledTonalButton(
                onClick = onOpenIngredientsSheet,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FormatListBulleted,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Zutaten (${dish.ingredients.size})")
            }
        }

        LinearProgressIndicator(
            progress = { (safeIndex + 1).toFloat() / steps.size.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = if (isStepDone) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .clickable { onToggleStepCompleted(safeIndex) }
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isStepDone) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            tint = if (isStepDone) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = if (isStepDone) "Erledigt" else "Tippen zum Abhaken",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isStepDone) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Text(
                        text = currentStepText,
                        style = MaterialTheme.typography.headlineSmall,
                        lineHeight = 34.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (stepTimers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Timer in diesem Schritt",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        stepTimers.forEach { mins ->
                            FilledTonalButton(
                                onClick = {
                                    onStartInAppTimer(mins, "Schritt ${safeIndex + 1} · $mins Min.")
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("$mins Min. starten")
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { onSelectStepIndex((safeIndex - 1).coerceAtLeast(0)) },
                enabled = safeIndex > 0,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
            ) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Zurück")
            }

            Button(
                onClick = {
                    onMarkStepCompleted(safeIndex)
                    if (isLastStep) {
                        onFinishCooking()
                    } else {
                        onSelectStepIndex(safeIndex + 1)
                    }
                },
                shape = CircleShape,
                modifier = Modifier
                    .weight(1.3f)
                    .height(54.dp)
            ) {
                Text(if (isLastStep) "Fertig" else "Nächster Schritt")
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (isLastStep) Icons.Rounded.CheckCircle else Icons.Rounded.ChevronRight,
                    contentDescription = null
                )
            }
        }
    }
}

@Composable
private fun PortionMultiplierRow(
    portionMultiplier: Double,
    onSelectMultiplier: (Double) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Portionen:",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        listOf(0.5, 1.0, 1.5, 2.0).forEach { factor ->
            val selected = abs(portionMultiplier - factor) < 0.05
            Surface(
                shape = CircleShape,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onSelectMultiplier(factor) }
            ) {
                Text(
                    text = "${IngredientAmountUtils.formatNumber(factor)}×",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun CookingIngredientRow(
    ingredient: com.mealplanner.app.domain.model.IngredientItem,
    portionMultiplier: Double,
    isChecked: Boolean,
    onToggle: () -> Unit
) {
    val label = IngredientAmountUtils.formatScaledLabel(
        name = ingredient.name,
        amount = ingredient.amount,
        unit = ingredient.unit,
        multiplier = portionMultiplier
    )
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isChecked) {
            MaterialTheme.colorScheme.surfaceContainerLowest
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isChecked,
                onCheckedChange = { onToggle() }
            )
            Text(
                text = IngredientIconMapper.iconFor(ingredient.name),
                fontSize = 18.sp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (isChecked) TextDecoration.LineThrough else null,
                color = if (isChecked) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun EmptyStepsCard(onEditSteps: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Noch keine Zubereitungsschritte gespeichert.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onEditSteps,
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Schritte ergänzen")
            }
        }
    }
}
