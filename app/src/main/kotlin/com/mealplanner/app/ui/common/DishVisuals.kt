package com.mealplanner.app.ui.common

import android.animation.ValueAnimator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RamenDining
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RiceBowl
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mealplanner.app.data.media.DishImageProcessor
import com.mealplanner.app.domain.model.DishCategory
import java.util.Locale

@Composable
fun DishThumbnail(
    imageBase64: String?,
    fallbackCategory: String,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    cornerRadius: Dp = 14.dp
) {
    val cachedBitmap = remember(imageBase64) {
        DishImageProcessor.getCachedImageBitmap(imageBase64)
    }
    val wasCached = remember(imageBase64) { cachedBitmap != null }
    val decodedBitmap by produceState<ImageBitmap?>(initialValue = cachedBitmap, key1 = imageBase64) {
        if (value == null && !imageBase64.isNullOrBlank()) {
            value = DishImageProcessor.decodeBase64ToImageBitmapAsync(imageBase64)
        }
    }
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val imageAlpha by animateFloatAsState(
        targetValue = if (decodedBitmap != null) 1f else 0f,
        animationSpec = tween(durationMillis = if (wasCached || !animatorsEnabled) 0 else 180),
        label = "DishThumbnailFadeIn"
    )
    val shape = RoundedCornerShape(cornerRadius)
    val category = remember(fallbackCategory) { DishCategory.fromKey(fallbackCategory) }
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val style = categoryVisualStyle(category, isLight)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(style.startColor, style.endColor)
                )
            )
    ) {
        if (decodedBitmap == null) {
            Icon(
                imageVector = style.icon,
                contentDescription = category.labelDe,
                tint = style.iconTint,
                modifier = Modifier.size(size * 0.48f)
            )
        }
        decodedBitmap?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (wasCached) 1f else imageAlpha)
            )
        }
    }
}

@Composable
fun DishHeroBanner(
    imageBase64: String?,
    fallbackCategory: String,
    modifier: Modifier = Modifier
) {
    val cachedBitmap = remember(imageBase64) {
        DishImageProcessor.getCachedImageBitmap(imageBase64)
    }
    val wasCached = remember(imageBase64) { cachedBitmap != null }
    val decodedBitmap by produceState<ImageBitmap?>(initialValue = cachedBitmap, key1 = imageBase64) {
        if (value == null && !imageBase64.isNullOrBlank()) {
            value = DishImageProcessor.decodeBase64ToImageBitmapAsync(imageBase64)
        }
    }
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val imageAlpha by animateFloatAsState(
        targetValue = if (decodedBitmap != null) 1f else 0f,
        animationSpec = tween(durationMillis = if (wasCached || !animatorsEnabled) 0 else 180),
        label = "DishHeroFadeIn"
    )
    val category = remember(fallbackCategory) { DishCategory.fromKey(fallbackCategory) }
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val style = categoryVisualStyle(category, isLight)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(style.startColor, style.endColor)
                )
            )
    ) {
        if (decodedBitmap == null) {
            Icon(
                imageVector = style.icon,
                contentDescription = category.labelDe,
                tint = style.iconTint.copy(alpha = 0.42f),
                modifier = Modifier.size(64.dp)
            )
        }
        decodedBitmap?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (wasCached) 1f else imageAlpha)
            )
        }
    }
}

@Composable
fun cravingMatchBorder(): BorderStroke {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val borderColor = if (isLight) {
        Color(0xFFD67A68).copy(alpha = 0.72f)
    } else {
        Color(0xFFE08B7B).copy(alpha = 0.72f)
    }
    return BorderStroke(1.dp, borderColor)
}

@Composable
fun CravingMatchBadge(
    initials: Collection<String>,
    modifier: Modifier = Modifier
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val containerColor = if (isLight) Color(0xFFD67A68) else Color(0xFF6B3229)
    val contentColor = if (isLight) Color.White else Color(0xFFFFCFC6)
    val label = initials
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(" & ")
    val text = if (label.isNotEmpty()) "Match! · $label" else "Match!"

    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .size(width = 18.dp, height = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = contentColor.copy(alpha = 0.8f),
                    modifier = Modifier
                        .size(11.dp)
                        .align(Alignment.CenterStart)
                )
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier
                        .size(12.dp)
                        .offset(x = 6.dp)
                        .align(Alignment.CenterStart)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PastelTagChip(
    tag: String,
    modifier: Modifier = Modifier
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val (bg, fg) = pastelTagColors(tag = tag, isLight = isLight)

    Surface(
        shape = CircleShape,
        color = bg,
        modifier = modifier
    ) {
        Text(
            text = tag,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

private data class CategoryVisualStyle(
    val startColor: Color,
    val endColor: Color,
    val iconTint: Color,
    val icon: ImageVector
)

private fun categoryVisualStyle(category: DishCategory, isLight: Boolean): CategoryVisualStyle =
    if (isLight) {
        when (category) {
            DishCategory.PASTA -> CategoryVisualStyle(
                Color(0xFFFFE4C4), Color(0xFFFFCC99), Color(0xFF9C4B00), Icons.Rounded.DinnerDining
            )
            DishCategory.BOWL -> CategoryVisualStyle(
                Color(0xFFDDF3D5), Color(0xFFBBE3AE), Color(0xFF2D6A2E), Icons.Rounded.RiceBowl
            )
            DishCategory.CURRY -> CategoryVisualStyle(
                Color(0xFFFFECC2), Color(0xFFFFD584), Color(0xFF8C5300), Icons.Rounded.SoupKitchen
            )
            DishCategory.SALAT -> CategoryVisualStyle(
                Color(0xFFD2F4EA), Color(0xFFA7E8D4), Color(0xFF0E6852), Icons.Rounded.Eco
            )
            DishCategory.SUPPE -> CategoryVisualStyle(
                Color(0xFFFFDCD6), Color(0xFFFFBEB3), Color(0xFF962E22), Icons.Rounded.RamenDining
            )
            DishCategory.PFANNE -> CategoryVisualStyle(
                Color(0xFFE8DEF8), Color(0xFFD0BCFF), Color(0xFF4F378B), Icons.Rounded.LocalFireDepartment
            )
            DishCategory.FRUEHSTUECK -> CategoryVisualStyle(
                Color(0xFFFCE1F1), Color(0xFFF7C3E0), Color(0xFF88245B), Icons.Rounded.BakeryDining
            )
            DishCategory.DEFAULT -> CategoryVisualStyle(
                Color(0xFFE3EEDB), Color(0xFFC8DEC0), Color(0xFF3E6334), Icons.Rounded.Restaurant
            )
        }
    } else {
        when (category) {
            DishCategory.PASTA -> CategoryVisualStyle(
                Color(0xFF3D2A18), Color(0xFF52371D), Color(0xFFFFCC99), Icons.Rounded.DinnerDining
            )
            DishCategory.BOWL -> CategoryVisualStyle(
                Color(0xFF1D3521), Color(0xFF28482D), Color(0xFFBBE3AE), Icons.Rounded.RiceBowl
            )
            DishCategory.CURRY -> CategoryVisualStyle(
                Color(0xFF3D2E14), Color(0xFF54401A), Color(0xFFFFD584), Icons.Rounded.SoupKitchen
            )
            DishCategory.SALAT -> CategoryVisualStyle(
                Color(0xFF15362E), Color(0xFF1C4A3F), Color(0xFFA7E8D4), Icons.Rounded.Eco
            )
            DishCategory.SUPPE -> CategoryVisualStyle(
                Color(0xFF3E201D), Color(0xFF542B27), Color(0xFFFFBEB3), Icons.Rounded.RamenDining
            )
            DishCategory.PFANNE -> CategoryVisualStyle(
                Color(0xFF2C2340), Color(0xFF3B2F56), Color(0xFFD0BCFF), Icons.Rounded.LocalFireDepartment
            )
            DishCategory.FRUEHSTUECK -> CategoryVisualStyle(
                Color(0xFF3D1E31), Color(0xFF542843), Color(0xFFF7C3E0), Icons.Rounded.BakeryDining
            )
            DishCategory.DEFAULT -> CategoryVisualStyle(
                Color(0xFF213022), Color(0xFF2B402D), Color(0xFFC8DEC0), Icons.Rounded.Restaurant
            )
        }
    }

private fun pastelTagColors(tag: String, isLight: Boolean): Pair<Color, Color> {
    val key = tag.trim().lowercase(Locale.GERMAN)
    return if (isLight) {
        when {
            "schnell" in key -> Color(0xFFFFE5CC) to Color(0xFF8A4500)
            "high-protein" in key || "protein" in key -> Color(0xFFD6EAFF) to Color(0xFF0A4B8A)
            "meal-prep" in key || "prep" in key -> Color(0xFFE7DCFA) to Color(0xFF512D8A)
            "vegetarisch" in key || "vegan" in key -> Color(0xFFD9F3D8) to Color(0xFF1E6324)
            "one-pot" in key -> Color(0xFFFFDDD8) to Color(0xFF8E2B20)
            "wochenende" in key -> Color(0xFFFADAE9) to Color(0xFF862254)
            "low-carb" in key -> Color(0xFFD0F2EE) to Color(0xFF0D5E57)
            "grill" in key || "bbq" in key -> Color(0xFFFFD8C4) to Color(0xFF9A3412)
            "frühstück" in key || "fruehstueck" in key -> Color(0xFFFFF0C2) to Color(0xFF8A5A00)
            else -> Color(0xFFE6EAD8) to Color(0xFF3F4D26)
        }
    } else {
        when {
            "schnell" in key -> Color(0xFF472E16) to Color(0xFFFFCFA3)
            "high-protein" in key || "protein" in key -> Color(0xFF193552) to Color(0xFFB3D8FF)
            "meal-prep" in key || "prep" in key -> Color(0xFF35264E) to Color(0xFFD7C2FF)
            "vegetarisch" in key || "vegan" in key -> Color(0xFF1C3B22) to Color(0xFFB5E8B9)
            "one-pot" in key -> Color(0xFF47221E) to Color(0xFFFFBFB7)
            "wochenende" in key -> Color(0xFF452035) to Color(0xFFF7B9D7)
            "low-carb" in key -> Color(0xFF163B38) to Color(0xFFA6E8E1)
            "grill" in key || "bbq" in key -> Color(0xFF4D2719) to Color(0xFFFFC1A6)
            "frühstück" in key || "fruehstueck" in key -> Color(0xFF4A3B14) to Color(0xFFFFE08A)
            else -> Color(0xFF283324) to Color(0xFFCDE0BF)
        }
    }
}
