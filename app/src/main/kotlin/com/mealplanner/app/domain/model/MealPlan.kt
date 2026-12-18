package com.mealplanner.app.domain.model

import androidx.annotation.Keep
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class MealSlotType(
    val labelDe: String,
    val shortLabelDe: String
) {
    BREAKFAST("Frühstück", "Frühstück"),
    LUNCH("Mittagessen", "Mittag"),
    DINNER("Abendessen", "Abendessen")
}

fun LocalDate.isWeekend(): Boolean =
    dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY

fun LocalDate.slotsForDay(): List<MealSlotType> =
    if (isWeekend()) {
        listOf(MealSlotType.BREAKFAST, MealSlotType.LUNCH, MealSlotType.DINNER)
    } else {
        listOf(MealSlotType.DINNER)
    }

fun LocalDate.startOfWeekMonday(): LocalDate =
    with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

@Keep
data class MealSlot(
    val dishId: String,
    val isLeftover: Boolean = false,
    val updatedByUserId: String? = null,
    val updatedByInitials: String? = null,
    val updatedAt: Long = 0L,
    val portionMultiplier: Double = 1.0
)

@Keep
data class DayPlan(
    val date: LocalDate,
    val slots: Map<MealSlotType, MealSlot> = emptyMap(),
    val updatedAt: Long = 0L,
    val updatedBy: String = "local"
) {
    fun dishIdFor(slotType: MealSlotType): String? = slots[slotType]?.dishId
    fun slotFor(slotType: MealSlotType): MealSlot? = slots[slotType]
}

fun resolveNextDayLeftoverSlot(
    nextDate: LocalDate,
    existingNextDaySlots: Map<MealSlotType, MealSlot>
): MealSlotType =
    if (nextDate.isWeekend()) {
        if (existingNextDaySlots[MealSlotType.LUNCH] == null) {
            MealSlotType.LUNCH
        } else {
            MealSlotType.DINNER
        }
    } else {
        MealSlotType.DINNER
    }

data class SlotRef(
    val date: LocalDate,
    val slotType: MealSlotType
)
