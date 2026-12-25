package com.mealplanner.app.data.firestore

import com.mealplanner.app.domain.model.ChefProfile
import com.mealplanner.app.domain.model.DayPlan
import com.mealplanner.app.domain.model.Dish
import com.mealplanner.app.domain.model.DishCategory
import com.mealplanner.app.domain.model.IngredientCategory
import com.mealplanner.app.domain.model.IngredientCategoryMapper
import com.mealplanner.app.domain.model.IngredientItem
import com.mealplanner.app.domain.model.ManualShoppingItem
import com.mealplanner.app.domain.model.MealSlot
import com.mealplanner.app.domain.model.MealSlotType
import com.mealplanner.app.domain.model.PantryItem
import com.mealplanner.app.domain.model.SwipeSession
import com.mealplanner.app.domain.model.SwipeVote
import com.mealplanner.app.domain.model.startOfWeekMonday
import com.mealplanner.app.domain.usecase.IngredientNameNormalizer
import java.time.LocalDate
import java.util.Locale

data class ShoppingStateData(
    val checkedKeys: Set<String> = emptySet(),
    val checkedKeysByWeek: Map<String, Set<String>> = emptyMap(),
    val pantryKeys: Set<String> = emptySet(),
    val pantryItems: List<PantryItem> = emptyList(),
    val consumedMealSlots: Set<String> = emptySet(),
    val manualItems: List<ManualShoppingItem> = emptyList(),
    val recentManualExtras: List<String> = emptyList()
) {
    fun checkedKeysForWeek(
        weekStart: LocalDate,
        currentWeekStart: LocalDate = LocalDate.now().startOfWeekMonday()
    ): Set<String> {
        val weekIso = weekStart.toString()
        val weekSet = checkedKeysByWeek[weekIso]
        if (weekSet != null) return weekSet
        return if (checkedKeysByWeek.isEmpty() && weekStart == currentWeekStart) {
            checkedKeys
        } else {
            emptySet()
        }
    }

    fun resolvedPantryItems(): List<PantryItem> {
        val byKey = LinkedHashMap<String, PantryItem>()
        for (item in pantryItems) {
            val canonical = IngredientNameNormalizer.canonicalKey(item.key)
                .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                .ifBlank { item.key.trim().lowercase(Locale.GERMAN) }
            if (canonical.isNotBlank()) {
                byKey[canonical] = item.copy(key = canonical)
            }
        }
        for (rawKey in pantryKeys) {
            val canonical = IngredientNameNormalizer.canonicalKey(rawKey)
                .ifBlank { rawKey.trim().lowercase(Locale.GERMAN) }
            if (canonical.isNotBlank() && canonical !in byKey) {
                val displayName = rawKey.trim().replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.GERMAN) else ch.toString()
                }
                byKey[canonical] = PantryItem(
                    key = canonical,
                    name = displayName,
                    quantity = 1.0,
                    unit = "",
                    isStaple = true
                )
            }
        }
        return byKey.values.toList()
    }
}

object FirestorePaths {
    const val HOUSEHOLDS_COLLECTION = "households"
    const val SHARED_HOUSEHOLD_ID = "shared_household"
    const val DISHES_COLLECTION = "dishes"
    const val MEAL_PLANS_COLLECTION = "meal_plans"
    const val SHOPPING_STATE_COLLECTION = "shopping_state"
    const val SHOPPING_CURRENT_DOC = "current"
    const val SWIPE_SESSION_COLLECTION = "swipe_session"
    const val SWIPE_SESSION_CURRENT_DOC = "current"
    const val MEMBER_PROFILES_COLLECTION = "member_profiles"
}

object FirestoreMappers {

    fun dishToFirestoreMap(dish: Dish): Map<String, Any?> = mapOf(
        "id" to dish.id,
        "name" to dish.name.trim(),
        "ingredients" to dish.ingredients.map { item ->
            mapOf(
                "name" to item.name.trim(),
                "amount" to item.amount.trim(),
                "unit" to item.unit.trim(),
                "isBasic" to item.isBasic,
                "category" to item.category.name
            )
        },
        "tags" to dish.tags.distinct(),
        "lastEatenDate" to dish.lastEatenDate?.toString(),
        "imageBase64" to dish.imageBase64?.takeIf { it.isNotBlank() },
        "fallbackCategory" to DishCategory.fromKey(dish.fallbackCategory).key,
        "updatedAt" to dish.updatedAt,
        "updatedBy" to dish.updatedBy,
        "prepTimeMinutes" to dish.prepTimeMinutes,
        "kcal" to dish.kcal,
        "proteinGrams" to dish.proteinGrams,
        "recipeUrl" to dish.recipeUrl?.trim()?.takeIf { it.isNotEmpty() },
        "instructions" to dish.instructions.trim(),
        "cravedBy" to dish.cravedBy
    )

    fun dishFromFirestoreMap(docId: String, data: Map<String, Any?>): Dish? {
        val name = (data["name"] as? String)?.trim().orEmpty()
        if (name.isEmpty()) return null

        val rawIngredients = data["ingredients"] as? List<*> ?: emptyList<Any?>()
        val ingredients = rawIngredients.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val ingName = (map["name"] as? String)?.trim().orEmpty()
            if (ingName.isEmpty()) return@mapNotNull null
            val rawIngCat = (map["category"] as? String)?.takeIf { it.isNotBlank() }
            val category = if (rawIngCat != null) {
                IngredientCategory.fromKey(rawIngCat)
            } else {
                IngredientCategoryMapper.detectCategory(ingName)
            }
            IngredientItem(
                name = ingName,
                amount = (map["amount"] as? String)?.trim().orEmpty(),
                unit = (map["unit"] as? String)?.trim().orEmpty(),
                isBasic = (map["isBasic"] as? Boolean) ?: false,
                category = category
            )
        }

        val rawTags = data["tags"] as? List<*> ?: emptyList<Any?>()
        val tags = rawTags.mapNotNull { (it as? String)?.trim() }.filter { it.isNotEmpty() }

        val lastEatenDate = (data["lastEatenDate"] as? String)
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        val imageBase64 = (data["imageBase64"] as? String)?.takeIf { it.isNotBlank() }
        val rawCategory = (data["fallbackCategory"] as? String)?.takeIf { it.isNotBlank() }
        val fallbackCategory = if (rawCategory != null) {
            DishCategory.fromKey(rawCategory).key
        } else {
            DishCategory.inferFrom(name, tags).key
        }

        val updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
        val updatedBy = (data["updatedBy"] as? String) ?: "firestore"
        val prepTimeMinutes = (data["prepTimeMinutes"] as? Number)?.toInt()
        val kcal = (data["kcal"] as? Number)?.toInt()
        val proteinGrams = (data["proteinGrams"] as? Number)?.toInt()
        val recipeUrl = (data["recipeUrl"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
        val instructions = (data["instructions"] as? String)?.trim().orEmpty()
        val rawCraved = data["cravedBy"] as? Map<*, *>
        val cravedBy = rawCraved?.entries
            ?.mapNotNull { (k, v) ->
                val uid = (k as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val initials = (v as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                uid to initials
            }
            ?.toMap()
            .orEmpty()

        return Dish(
            id = (data["id"] as? String)?.takeIf { it.isNotBlank() } ?: docId,
            name = name,
            ingredients = ingredients,
            tags = tags,
            lastEatenDate = lastEatenDate,
            imageBase64 = imageBase64,
            fallbackCategory = fallbackCategory,
            updatedAt = updatedAt,
            updatedBy = updatedBy,
            prepTimeMinutes = prepTimeMinutes,
            kcal = kcal,
            proteinGrams = proteinGrams,
            recipeUrl = recipeUrl,
            instructions = instructions,
            cravedBy = cravedBy
        )
    }

    fun mealSlotToFirestoreMap(slot: MealSlot): Map<String, Any?> = mapOf(
        "dishId" to slot.dishId,
        "isLeftover" to slot.isLeftover,
        "updatedByUserId" to slot.updatedByUserId,
        "updatedByInitials" to slot.updatedByInitials,
        "updatedAt" to slot.updatedAt,
        "portionMultiplier" to slot.portionMultiplier
    )

    fun dayPlanSlotPatchMap(
        date: LocalDate,
        slotType: MealSlotType,
        mealSlot: MealSlot,
        updatedAt: Long,
        updatedBy: String
    ): Map<String, Any?> = mapOf(
        "date" to date.toString(),
        "slots" to mapOf(slotType.name to mealSlot.dishId),
        "slotMeta" to mapOf(slotType.name to mealSlotToFirestoreMap(mealSlot)),
        "updatedAt" to updatedAt,
        "updatedBy" to updatedBy
    )

    fun dayPlanToFirestoreMap(dayPlan: DayPlan): Map<String, Any?> = mapOf(
        "date" to dayPlan.date.toString(),
        "slots" to dayPlan.slots.entries.associate { (type, slot) -> type.name to slot.dishId },
        "slotMeta" to dayPlan.slots.entries.associate { (type, slot) ->
            type.name to mealSlotToFirestoreMap(slot)
        },
        "updatedAt" to dayPlan.updatedAt,
        "updatedBy" to dayPlan.updatedBy
    )

    fun dayPlanFromFirestoreMap(docId: String, data: Map<String, Any?>): DayPlan? {
        val dateStr = (data["date"] as? String)?.takeIf { it.isNotBlank() } ?: docId
        val parsedDate = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return null

        val docUpdatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
        val updatedBy = (data["updatedBy"] as? String) ?: "firestore"

        val rawSlotMeta = data["slotMeta"] as? Map<*, *> ?: emptyMap<Any?, Any?>()
        val parsedMeta = buildMap {
            for ((k, v) in rawSlotMeta) {
                val keyStr = k as? String ?: continue
                val slotType = runCatching { MealSlotType.valueOf(keyStr) }.getOrNull() ?: continue
                val metaMap = v as? Map<*, *> ?: continue
                val dishId = (metaMap["dishId"] as? String)?.takeIf { it.isNotBlank() } ?: continue
                put(
                    slotType,
                    MealSlot(
                        dishId = dishId,
                        isLeftover = (metaMap["isLeftover"] as? Boolean) ?: false,
                        updatedByUserId = (metaMap["updatedByUserId"] as? String)?.takeIf { it.isNotBlank() },
                        updatedByInitials = (metaMap["updatedByInitials"] as? String)?.takeIf { it.isNotBlank() },
                        updatedAt = (metaMap["updatedAt"] as? Number)?.toLong() ?: docUpdatedAt,
                        portionMultiplier = (metaMap["portionMultiplier"] as? Number)?.toDouble()?.takeIf { it > 0.0 } ?: 1.0
                    )
                )
            }
        }

        val rawSlots = data["slots"] as? Map<*, *> ?: emptyMap<Any?, Any?>()
        val parsedSlots = buildMap {
            putAll(parsedMeta)
            for ((k, v) in rawSlots) {
                val keyStr = k as? String ?: continue
                val slotType = runCatching { MealSlotType.valueOf(keyStr) }.getOrNull() ?: continue
                if (containsKey(slotType)) continue
                when (v) {
                    is String -> {
                        val dishId = v.takeIf { it.isNotBlank() } ?: continue
                        put(
                            slotType,
                            MealSlot(
                                dishId = dishId,
                                isLeftover = false,
                                updatedAt = docUpdatedAt
                            )
                        )
                    }
                    is Map<*, *> -> {
                        val dishId = (v["dishId"] as? String)?.takeIf { it.isNotBlank() } ?: continue
                        put(
                            slotType,
                            MealSlot(
                                dishId = dishId,
                                isLeftover = (v["isLeftover"] as? Boolean) ?: false,
                                updatedByUserId = (v["updatedByUserId"] as? String)?.takeIf { it.isNotBlank() },
                                updatedByInitials = (v["updatedByInitials"] as? String)?.takeIf { it.isNotBlank() },
                                updatedAt = (v["updatedAt"] as? Number)?.toLong() ?: docUpdatedAt,
                                portionMultiplier = (v["portionMultiplier"] as? Number)?.toDouble()?.takeIf { it > 0.0 } ?: 1.0
                            )
                        )
                    }
                }
            }
        }

        return DayPlan(
            date = parsedDate,
            slots = parsedSlots,
            updatedAt = docUpdatedAt,
            updatedBy = updatedBy
        )
    }

    fun pantryItemToFirestoreMap(item: PantryItem): Map<String, Any?> = mapOf(
        "key" to item.key.trim(),
        "name" to item.name.trim(),
        "quantity" to item.quantity.coerceAtLeast(0.0),
        "unit" to item.unit.trim(),
        "isStaple" to item.isStaple
    )

    fun manualShoppingItemToFirestoreMap(item: ManualShoppingItem): Map<String, Any?> = mapOf(
        "id" to item.id,
        "name" to item.name.trim(),
        "amount" to item.amount.trim(),
        "isChecked" to item.isChecked,
        "category" to item.category.name
    )

    fun hasLegacyManualItems(data: Map<String, Any?>?): Boolean =
        data != null && data.containsKey("manualItems")

    fun hasLegacyPantryItems(data: Map<String, Any?>?): Boolean =
        data != null && data.containsKey("pantryItems")

    fun parseLegacyManualItemsOnly(data: Map<String, Any?>?): List<ManualShoppingItem> {
        val raw = data?.get("manualItems") as? List<*> ?: return emptyList()
        return raw.mapNotNull { entry -> parseManualItemEntry(fallbackId = null, rawEntry = entry) }
    }

    fun parseManualItemsMapKeys(data: Map<String, Any?>?): Set<String> {
        val raw = data?.get("manualItemsMap") as? Map<*, *> ?: return emptySet()
        return raw.keys.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }.toSet()
    }

    fun parseLegacyPantryItemsOnly(data: Map<String, Any?>?): List<PantryItem> {
        val raw = data?.get("pantryItems") as? List<*> ?: return emptyList()
        return raw.mapNotNull { entry -> parsePantryItemEntry(fallbackKey = null, rawEntry = entry) }
    }

    fun parsePantryItemsMapKeys(data: Map<String, Any?>?): Set<String> {
        val raw = data?.get("pantryItemsMap") as? Map<*, *> ?: return emptySet()
        return raw.keys.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }.toSet()
    }

    fun shoppingStateToFirestoreMap(
        state: ShoppingStateData,
        updatedAt: Long,
        updatedBy: String
    ): Map<String, Any?> {
        val pantryMap = LinkedHashMap<String, Map<String, Any?>>()
        for (item in state.pantryItems) {
            val mapKey = IngredientNameNormalizer.canonicalKey(item.key)
                .ifBlank { IngredientNameNormalizer.canonicalKey(item.name) }
                .ifBlank { item.key.trim().lowercase(Locale.GERMAN) }
            if (mapKey.isNotBlank()) {
                pantryMap[mapKey] = pantryItemToFirestoreMap(item.copy(key = mapKey))
            }
        }
        val manualMap = LinkedHashMap<String, Map<String, Any?>>()
        for (item in state.manualItems) {
            val id = item.id.trim()
            if (id.isNotEmpty()) {
                manualMap[id] = manualShoppingItemToFirestoreMap(item.copy(id = id))
            }
        }
        return mapOf(
            "checkedKeys" to state.checkedKeys.sorted(),
            "checkedKeysByWeek" to state.checkedKeysByWeek.entries.associate { (week, keys) ->
                week to keys.sorted()
            },
            "pantryKeys" to state.pantryKeys.sorted(),
            "pantryItemsMap" to pantryMap,
            "consumedMealSlots" to state.consumedMealSlots.sorted(),
            "manualItemsMap" to manualMap,
            "recentManualExtras" to state.recentManualExtras.distinct().take(12),
            "updatedAt" to updatedAt,
            "updatedBy" to updatedBy
        )
    }

    fun shoppingStateFromFirestoreMap(data: Map<String, Any?>?): ShoppingStateData {
        if (data == null) return ShoppingStateData()

        val checkedKeys = (data["checkedKeys"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            ?: emptySet()

        val rawByWeek = data["checkedKeysByWeek"] as? Map<*, *>
        val checkedKeysByWeek = rawByWeek?.entries
            ?.mapNotNull { (k, v) ->
                val week = (k as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val list = (v as? List<*>)
                    ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                    ?.toSet()
                    ?: emptySet()
                week to list
            }
            ?.toMap()
            ?: emptyMap()

        val pantryKeys = (data["pantryKeys"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            ?: emptySet()

        val pantryByKey = LinkedHashMap<String, PantryItem>()
        (data["pantryItems"] as? List<*>)?.forEach { entry ->
            val parsed = parsePantryItemEntry(fallbackKey = null, rawEntry = entry) ?: return@forEach
            pantryByKey[parsed.key] = parsed
        }
        (data["pantryItemsMap"] as? Map<*, *>)?.forEach { (rawMapKey, rawEntry) ->
            val fallbackKey = (rawMapKey as? String)?.trim()?.takeIf { it.isNotEmpty() }
            val parsed = parsePantryItemEntry(fallbackKey = fallbackKey, rawEntry = rawEntry) ?: return@forEach
            pantryByKey[parsed.key] = parsed
        }
        val pantryItems = pantryByKey.values.toList()

        val consumedMealSlots = (data["consumedMealSlots"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
            ?.toSet()
            ?: emptySet()

        val manualById = LinkedHashMap<String, ManualShoppingItem>()
        (data["manualItems"] as? List<*>)?.forEach { entry ->
            val parsed = parseManualItemEntry(fallbackId = null, rawEntry = entry) ?: return@forEach
            manualById[parsed.id] = parsed
        }
        (data["manualItemsMap"] as? Map<*, *>)?.forEach { (rawMapId, rawEntry) ->
            val fallbackId = (rawMapId as? String)?.trim()?.takeIf { it.isNotEmpty() }
            val parsed = parseManualItemEntry(fallbackId = fallbackId, rawEntry = rawEntry) ?: return@forEach
            manualById[parsed.id] = parsed
        }
        val manualItems = manualById.values.toList()

        val recentManualExtras = (data["recentManualExtras"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
            ?.distinct()
            ?.take(12)
            ?: emptyList()

        return ShoppingStateData(
            checkedKeys = checkedKeys,
            checkedKeysByWeek = checkedKeysByWeek,
            pantryKeys = pantryKeys,
            pantryItems = pantryItems,
            consumedMealSlots = consumedMealSlots,
            manualItems = manualItems,
            recentManualExtras = recentManualExtras
        )
    }

    private fun parsePantryItemEntry(fallbackKey: String?, rawEntry: Any?): PantryItem? {
        val map = rawEntry as? Map<*, *> ?: return null
        val rawKey = (map["key"] as? String)?.trim().orEmpty().ifEmpty { fallbackKey.orEmpty() }
        val rawName = (map["name"] as? String)?.trim().orEmpty()
        if (rawKey.isEmpty() && rawName.isEmpty()) return null
        val canonicalKey = IngredientNameNormalizer.canonicalKey(rawKey.ifEmpty { rawName })
            .ifBlank { rawKey.ifEmpty { rawName }.lowercase(Locale.GERMAN) }
        val displayName = rawName.ifEmpty {
            rawKey.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.GERMAN) else ch.toString()
            }
        }
        val quantity = ((map["quantity"] as? Number)?.toDouble() ?: 1.0).coerceAtLeast(0.0)
        val unit = (map["unit"] as? String)?.trim().orEmpty()
        val isStaple = (map["isStaple"] as? Boolean) ?: false
        return PantryItem(
            key = canonicalKey,
            name = displayName,
            quantity = quantity,
            unit = unit,
            isStaple = isStaple
        )
    }

    private fun parseManualItemEntry(fallbackId: String?, rawEntry: Any?): ManualShoppingItem? {
        val map = rawEntry as? Map<*, *> ?: return null
        val id = (map["id"] as? String)?.trim().orEmpty().ifEmpty { fallbackId.orEmpty() }
        val name = (map["name"] as? String)?.trim().orEmpty()
        if (id.isEmpty() || name.isEmpty()) return null
        val rawCat = (map["category"] as? String)?.takeIf { it.isNotBlank() }
        val category = if (rawCat != null) {
            IngredientCategory.fromKey(rawCat)
        } else {
            IngredientCategoryMapper.detectCategory(name)
        }
        return ManualShoppingItem(
            id = id,
            name = name,
            amount = (map["amount"] as? String)?.trim().orEmpty(),
            isChecked = (map["isChecked"] as? Boolean) ?: false,
            category = category
        )
    }

    fun swipeSessionToFirestoreMap(session: SwipeSession): Map<String, Any?> = mapOf(
        "sessionId" to session.sessionId,
        "startedAt" to session.startedAt,
        "votes" to session.votes.entries.associate { (uid, dishVotes) ->
            uid to dishVotes.entries.associate { (dishId, vote) -> dishId to vote.name }
        },
        "participantInitials" to session.participantInitials,
        "updatedAt" to session.updatedAt,
        "updatedBy" to session.updatedBy
    )

    fun swipeSessionFromFirestoreMap(data: Map<String, Any?>?): SwipeSession {
        if (data == null) return SwipeSession()

        val sessionId = (data["sessionId"] as? String)?.trim().orEmpty()
        val startedAt = (data["startedAt"] as? Number)?.toLong() ?: 0L
        val updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
        val updatedBy = (data["updatedBy"] as? String)?.trim().orEmpty()

        val rawVotes = data["votes"] as? Map<*, *>
        val votes = rawVotes?.entries
            ?.mapNotNull { (uidKey, dishMapVal) ->
                val uid = (uidKey as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val rawDishMap = dishMapVal as? Map<*, *> ?: return@mapNotNull null
                val parsedDishVotes = rawDishMap.entries
                    .mapNotNull { (dishKey, voteVal) ->
                        val dishId = (dishKey as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                        val voteStr = (voteVal as? String)?.trim() ?: return@mapNotNull null
                        val vote = runCatching { SwipeVote.valueOf(voteStr) }.getOrNull() ?: return@mapNotNull null
                        dishId to vote
                    }
                    .toMap()
                uid to parsedDishVotes
            }
            ?.toMap()
            ?: emptyMap()

        val rawInitials = data["participantInitials"] as? Map<*, *>
        val participantInitials = rawInitials?.entries
            ?.mapNotNull { (k, v) ->
                val uid = (k as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val initials = (v as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                uid to initials
            }
            ?.toMap()
            ?: emptyMap()

        return SwipeSession(
            sessionId = sessionId,
            startedAt = startedAt,
            votes = votes,
            updatedAt = updatedAt,
            updatedBy = updatedBy,
            participantInitials = participantInitials
        )
    }

    fun chefProfileToFirestoreMap(profile: ChefProfile): Map<String, Any?> = mapOf(
        "uid" to profile.uid,
        "displayName" to profile.displayName.trim(),
        "email" to profile.email.trim(),
        "xp" to profile.xp.coerceAtLeast(0),
        "mealsPlannedCount" to profile.mealsPlannedCount.coerceAtLeast(0),
        "leftoversSavedCount" to profile.leftoversSavedCount.coerceAtLeast(0),
        "matchesCount" to profile.matchesCount.coerceAtLeast(0),
        "recipesCreatedCount" to profile.recipesCreatedCount.coerceAtLeast(0),
        "shoppingItemsCheckedCount" to profile.shoppingItemsCheckedCount.coerceAtLeast(0),
        "cookingSessionsCompletedCount" to profile.cookingSessionsCompletedCount.coerceAtLeast(0),
        "unlockedBadgeIds" to profile.unlockedBadgeIds.distinct(),
        "updatedAt" to profile.updatedAt
    )

    fun chefProfileFromFirestoreMap(docId: String, data: Map<String, Any?>): ChefProfile {
        val uid = (data["uid"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: docId
        val unlockedBadgeIds = (data["unlockedBadgeIds"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
            ?.distinct()
            ?: emptyList()
        return ChefProfile(
            uid = uid,
            displayName = (data["displayName"] as? String)?.trim().orEmpty(),
            email = (data["email"] as? String)?.trim().orEmpty(),
            xp = ((data["xp"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            mealsPlannedCount = ((data["mealsPlannedCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            leftoversSavedCount = ((data["leftoversSavedCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            matchesCount = ((data["matchesCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            recipesCreatedCount = ((data["recipesCreatedCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            shoppingItemsCheckedCount = ((data["shoppingItemsCheckedCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            cookingSessionsCompletedCount = ((data["cookingSessionsCompletedCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
            unlockedBadgeIds = unlockedBadgeIds,
            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0L
        )
    }
}
