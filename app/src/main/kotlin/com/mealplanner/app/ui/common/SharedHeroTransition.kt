package com.mealplanner.app.ui.common

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

val LocalActiveHeroKey = compositionLocalOf<String?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
fun dishHeroBoundsTransform(animatorsEnabled: Boolean): BoundsTransform = BoundsTransform { _, _ ->
    if (animatorsEnabled) {
        spring(
            dampingRatio = 0.88f,
            stiffness = 380f
        )
    } else {
        snap()
    }
}

/**
 * Attaches a shared-element transition hook to a dish thumbnail/banner in list or card views.
 * Uses caller-managed visibility so the underlying list stays composed and keeps scroll state intact.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.dishSharedHeroSource(
    sharedKey: String?,
    cornerRadius: Dp = 14.dp
): Modifier {
    if (sharedKey.isNullOrBlank()) return this
    val sharedTransitionScope = LocalSharedTransitionScope.current ?: return this
    val activeHeroKey = LocalActiveHeroKey.current
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val boundsTransform = remember(animatorsEnabled) { dishHeroBoundsTransform(animatorsEnabled) }
    val overlayShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }

    return with(sharedTransitionScope) {
        this@dishSharedHeroSource.sharedElementWithCallerManagedVisibility(
            sharedContentState = rememberSharedContentState(key = sharedKey),
            visible = activeHeroKey != sharedKey,
            boundsTransform = boundsTransform,
            clipInOverlayDuringTransition = OverlayClip(overlayShape),
            renderInOverlayDuringTransition = true
        )
    }
}

/**
 * Attaches the matching destination shared-element modifier to the hero banner inside the fullscreen detail overlay.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.dishSharedHeroDestination(
    sharedKey: String?,
    animatedVisibilityScope: AnimatedVisibilityScope?
): Modifier {
    if (sharedKey.isNullOrBlank() || animatedVisibilityScope == null) return this
    val sharedTransitionScope = LocalSharedTransitionScope.current ?: return this
    val animatorsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    val boundsTransform = remember(animatorsEnabled) { dishHeroBoundsTransform(animatorsEnabled) }

    return with(sharedTransitionScope) {
        this@dishSharedHeroDestination.sharedElement(
            sharedContentState = rememberSharedContentState(key = sharedKey),
            animatedVisibilityScope = animatedVisibilityScope,
            boundsTransform = boundsTransform,
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(0.dp)),
            renderInOverlayDuringTransition = true
        )
    }
}
