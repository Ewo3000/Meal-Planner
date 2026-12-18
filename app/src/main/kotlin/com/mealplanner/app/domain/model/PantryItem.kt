package com.mealplanner.app.domain.model

import androidx.annotation.Keep

@Keep
data class PantryItem(
    val key: String,
    val name: String,
    val quantity: Double = 1.0,
    val unit: String = "",
    val isStaple: Boolean = false
)
