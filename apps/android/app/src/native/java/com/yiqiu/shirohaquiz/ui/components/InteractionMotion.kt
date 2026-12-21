package com.yiqiu.shirohaquiz.ui.components

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.yiqiu.shirohaquiz.ui.theme.FlowMotionMode

internal val LocalFlowMotion = staticCompositionLocalOf { FlowMotionMode.STANDARD }

// The clickable remains outside this draw transform; feedback does not move the hit area.
@Composable
internal fun pressFeedback(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val mode = LocalFlowMotion.current
    val enabled = mode != FlowMotionMode.SIMPLE && ValueAnimator.areAnimatorsEnabled()
    val scale = animateFloatAsState(
        targetValue = if (pressed && enabled) mode.pressScale else 1f,
        animationSpec = if (enabled) tween(if (pressed) 85 else 135, easing = FastOutSlowInEasing) else snap(),
        label = "entryPress"
    )
    return if (enabled) Modifier.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    } else Modifier
}

@Composable
internal fun disclosureMotion(expanded: Boolean): Modifier {
    val mode = LocalFlowMotion.current
    val enabled = mode != FlowMotionMode.SIMPLE && ValueAnimator.areAnimatorsEnabled()
    val angle = animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = if (enabled) tween(mode.disclosureMs, easing = FastOutSlowInEasing) else snap(),
        label = "groupDisclosure"
    )
    return Modifier.graphicsLayer { rotationZ = angle.value }
}

// Animate only the incoming tab surface. Keep a single live screen and an unchanged wallpaper.
@Composable
internal fun rootEntryMotion(routeName: String, requested: Boolean, direction: Int = 1): Modifier {
    val slide = com.yiqiu.shirohaquiz.ui.screens.LocalLens.current.slide
    val mode = LocalFlowMotion.current
    val enabled = requested && mode.entryMs > 0 && ValueAnimator.areAnimatorsEnabled()
    val progress = remember(routeName, enabled, mode) { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(progress) {
        if (enabled) progress.animateTo(1f, tween(mode.entryMs, easing = FastOutSlowInEasing))
    }
    return if (enabled) Modifier.graphicsLayer {
        val remaining = 1f - progress.value
        alpha = 1f - (if (slide) .26f else .62f) * remaining
        translationX = if (slide) direction * 30.dp.toPx() * remaining else 0f
    } else Modifier
}
