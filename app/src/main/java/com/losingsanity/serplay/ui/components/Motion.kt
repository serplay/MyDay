package com.losingsanity.serplay.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.losingsanity.serplay.data.Category

/*
 * The app's motion vocabulary. Everything runs on Compose's animation clock, so the system
 * "remove animations" setting switches all of it off.
 */

/** Fast start, long soft landing. */
val Glide = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

fun <T> bouncy() = spring<T>(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow)

private val CardShape = RoundedCornerShape(20.dp)
private val ShadowTint = Color(0xFF3A7348)

/** Shrinks slightly while pressed and springs back. */
@Composable
fun Modifier.pressScale(source: InteractionSource, pressedScale: Float = 0.96f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, bouncy(), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Rises into place the first time it appears; later items follow earlier ones. */
@Composable
fun Modifier.popIn(index: Int): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!shown) {
            shown = true
            progress.animateTo(1f, tween(480, delayMillis = index.coerceAtMost(7) * 45, easing = Glide))
        }
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1 - p) * 28.dp.toPx()
        val scale = 0.94f + 0.06f * p
        scaleX = scale
        scaleY = scale
    }
}

/** White card with a soft, green-tinted shadow that reacts to touch. */
@Composable
fun SoftCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable BoxScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    Surface(
        modifier
            .then(if (onClick != null) Modifier.pressScale(source) else Modifier)
            .shadow(6.dp, CardShape, ambientColor = ShadowTint.copy(alpha = 0.25f), spotColor = ShadowTint.copy(alpha = 0.25f)),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
    ) {
        val click = if (onClick != null) Modifier.clickable(source, LocalIndication.current, onClick = onClick) else Modifier
        Box(click, content = content)
    }
}

/** Selectable category; its colour square hops when it is picked. */
@Composable
fun CategoryChip(category: Category, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val swatch by animateFloatAsState(if (selected) 1.25f else 1f, bouncy(), label = "swatch")
    FilterChip(
        selected = selected,
        enabled = enabled,
        onClick = {
            haptics.performHapticFeedback(if (selected) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
            onClick()
        },
        label = { Text(category.name) },
        leadingIcon = {
            Swatch(category.composeColor, 18.dp, Modifier.graphicsLayer {
                scaleX = swatch
                scaleY = swatch
                rotationZ = (swatch - 1f) * 40f
            })
        },
        modifier = Modifier.pressScale(source, 0.92f),
        interactionSource = source,
    )
}

/** Swaps content sideways: forward slides in from the right, back from the left. */
@Composable
fun <T> SlideSwap(target: T, forward: Boolean, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val direction = if (forward) 1 else -1
    AnimatedContent(
        target,
        modifier,
        transitionSpec = {
            (slideInHorizontally(tween(320, easing = Glide)) { it / 5 * direction } + fadeIn(tween(220))) togetherWith
                (slideOutHorizontally(tween(320, easing = Glide)) { -it / 5 * direction } + fadeOut(tween(120)))
        },
        label = "swap",
    ) { content(it) }
}
