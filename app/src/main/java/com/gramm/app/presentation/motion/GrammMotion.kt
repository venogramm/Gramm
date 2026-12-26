package com.gramm.app.presentation.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

/**
 * Unified Motion Design System for Gramm 4.0.
 *
 * Principles:
 * - Fast, tactile micro-interactions (120–180 ms) for frequent actions (tabs, chips, presses).
 * - Smooth, decelerated transitions (240–360 ms) for screens, dialogs, and content swaps.
 * - Calibrated numerical & progress animations (380–460 ms) for calorie/macro/fluid readouts.
 * - Strictly respects Android's system reduced-motion preference (ANIMATOR_DURATION_SCALE == 0f).
 */
object GrammMotion {
    const val DURATION_MICRO = 120
    const val DURATION_FAST = 180
    const val DURATION_MEDIUM = 260
    const val DURATION_SLOW = 380
    const val DURATION_COUNTER = 440

    val EaseStandard: Easing = CubicBezierEasing(0.20f, 0.0f, 0.0f, 1.0f)
    val EaseDecelerate: Easing = CubicBezierEasing(0.05f, 0.70f, 0.10f, 1.0f)
    val EaseAccelerate: Easing = CubicBezierEasing(0.30f, 0.0f, 0.80f, 0.15f)
    val EaseEmphasized: Easing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

    fun isReducedMotionEnabled(context: Context): Boolean {
        return runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            )
            scale == 0f
        }.getOrDefault(false)
    }

    @Composable
    fun rememberReducedMotion(): Boolean {
        val context = LocalContext.current
        return remember(context) { isReducedMotionEnabled(context) }
    }

    fun <T> tweenStandard(durationMs: Int = DURATION_MEDIUM, reducedMotion: Boolean = false): TweenSpec<T> =
        tween(
            durationMillis = if (reducedMotion) 0 else durationMs,
            easing = EaseStandard
        )

    fun <T> tweenDecelerate(durationMs: Int = DURATION_SLOW, reducedMotion: Boolean = false): TweenSpec<T> =
        tween(
            durationMillis = if (reducedMotion) 0 else durationMs,
            easing = EaseDecelerate
        )

    fun <T> tweenEmphasized(durationMs: Int = DURATION_MEDIUM, reducedMotion: Boolean = false): TweenSpec<T> =
        tween(
            durationMillis = if (reducedMotion) 0 else durationMs,
            easing = EaseEmphasized
        )

    fun <T> springSnappy(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) snap()
        else spring(
            dampingRatio = 0.84f,
            stiffness = Spring.StiffnessMedium
        )

    fun <T> springTabPill(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) snap()
        else spring(
            dampingRatio = 0.86f,
            stiffness = 420f
        )

    fun <T> springGentle(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) snap()
        else spring(
            dampingRatio = 0.90f,
            stiffness = Spring.StiffnessMediumLow
        )

    fun screenEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) EnterTransition.None
        else fadeIn(tween(DURATION_MEDIUM, easing = EaseDecelerate)) +
            scaleIn(initialScale = 0.988f, animationSpec = tween(DURATION_MEDIUM, easing = EaseDecelerate))

    fun screenExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) ExitTransition.None
        else fadeOut(tween(DURATION_FAST, easing = EaseAccelerate))

    fun bannerEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) EnterTransition.None
        else fadeIn(tween(DURATION_FAST)) + slideInVertically(tween(DURATION_MEDIUM, easing = EaseDecelerate)) { -it / 2 }

    fun bannerExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) ExitTransition.None
        else fadeOut(tween(DURATION_FAST)) + slideOutVertically(tween(DURATION_FAST, easing = EaseAccelerate)) { -it / 2 }

    fun cardEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) EnterTransition.None
        else fadeIn(tween(DURATION_MEDIUM, easing = EaseDecelerate)) +
            scaleIn(initialScale = 0.975f, animationSpec = tween(DURATION_MEDIUM, easing = EaseDecelerate))

    fun cardExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) ExitTransition.None
        else fadeOut(tween(DURATION_FAST)) + scaleOut(targetScale = 0.975f, animationSpec = tween(DURATION_FAST))
}

/**
 * Tactile press micro-interaction using GPU-accelerated graphicsLayer (zero layout thrash).
 */
fun Modifier.grammPressScale(
    interactionSource: InteractionSource,
    reducedMotion: Boolean = false,
    pressedScale: Float = 0.968f
): Modifier = composed {
    if (reducedMotion) return@composed this
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = GrammMotion.springSnappy(reducedMotion = false),
        label = "gramm_press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
