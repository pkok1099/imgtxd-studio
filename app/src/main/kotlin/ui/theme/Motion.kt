package com.onlasdan.studio.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.withContext

// Motion is physics: elements settle with a spring, not a fixed tween.
// One spring for movement (a slight overshoot so the settle reads as
// physical, never a bounce), one tween kept only for colors — a color
// cross-fade must not overshoot its target.
object Motion {
    const val quick = 140
    const val standard = 220
    val easeOut = FastOutSlowInEasing
    fun <T> quickSpec() = tween<T>(durationMillis = quick, easing = easeOut)
    fun <T> standardSpec() = tween<T>(durationMillis = standard, easing = easeOut)

    // The spring every moving element uses: stiff enough to settle fast,
    // underdamped just enough to feel alive.
    fun <T> springSpec() = spring<T>(dampingRatio = 0.8f, stiffness = 400f)

    // The spring for navigation (the dock): critically damped, so it settles
    // with physics but never overshoots — nav must not bounce.
    fun <T> navSpringSpec() = spring<T>(dampingRatio = 1f, stiffness = 400f)

    // Fixed 1x duration scale that ignores the system animator setting.
    // Compose reads MotionDurationScale from the coroutine context of the
    // animation (SuspendAnimation.kt: coroutineContext.durationScale), and
    // on Android the Recomposer's context carries the system's scale —
    // Settings.Global.ANIMATOR_DURATION_SCALE, set to 0 by "Remove
    // animations", battery saver, or animator scale 0 — which makes every
    // animation snap to its end in one frame. A CompositionLocal cannot
    // override it (nothing reads the scale from a local), so the scale has
    // to be put in the coroutine context that runs the animation. That is
    // what animateFloatFixed / animateColorFixed below do.
    object FixedDurationScale : MotionDurationScale {
        override val scaleFactor: Float = 1f
    }
}

// Drop-in replacement for animateFloatAsState that always plays at full
// speed, even when the system has animations off. Same signature, same
// behavior, except the animation runs under Motion.FixedDurationScale.
@Composable
fun animateFloatFixed(
    targetValue: Float,
    animationSpec: AnimationSpec<Float>,
    label: String = ""
): State<Float> {
    val animatable = remember { Animatable(targetValue) }
    LaunchedEffect(targetValue) {
        withContext(Motion.FixedDurationScale) {
            animatable.animateTo(targetValue, animationSpec)
        }
    }
    return animatable.asState()
}

// The color converter animateColorAsState uses internally, spelled out
// because Color.VectorConverter does not resolve in this module.
private val colorConverter = TwoWayConverter<Color, AnimationVector4D>(
    convertToVector = { color ->
        AnimationVector4D(color.red, color.green, color.blue, color.alpha)
    },
    convertFromVector = { vector ->
        Color(vector.v1, vector.v2, vector.v3, vector.v4)
    }
)

// Drop-in replacement for animateColorAsState that always plays at full
// speed, even when the system has animations off. Same signature, same
// behavior, except the animation runs under Motion.FixedDurationScale.
@Composable
fun animateColorFixed(
    targetValue: Color,
    animationSpec: AnimationSpec<Color>,
    label: String = ""
): State<Color> {
    val animatable = remember { Animatable(targetValue, colorConverter) }
    LaunchedEffect(targetValue) {
        withContext(Motion.FixedDurationScale) {
            animatable.animateTo(targetValue, animationSpec)
        }
    }
    return animatable.asState()
}
