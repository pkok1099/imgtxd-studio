package com.onlasdan.studio.ui.framework

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.onlasdan.studio.ui.theme.Motion
import com.onlasdan.studio.ui.theme.animateFloatFixed
import kotlinx.coroutines.delay

/**
 * Entrances that have already played, keyed by component ("hero", "sheet",
 * "title"). The entrance is the app's first-launch reveal, not a per-tab
 * effect: it plays once, for the first screen shown, and every later tab
 * appears instantly. Keying it per tab made the first switch to a tab replay
 * the entrance from invisible (a blank while the old tab faded out) and the
 * second switch lose the animation entirely — the tab transition itself is
 * the M3 fade through, which plays identically on every switch.
 */
private val playedEntranceKeys = mutableSetOf<String>()

/**
 * One-time entrance for the Lembaran Naik theme: content settles into place
 * from below and fades in, on a spring — physics, not a fixed tween. The
 * spring has no delay parameter, so the stagger is the state change itself:
 * the hero starts at 0ms, the sheet at 40ms, the dock at 90ms.
 *
 * Layout is untouched (graphicsLayer only), so the entrance never moves
 * siblings and never replays on scroll — the visible state is remembered
 * and stays true once the screen has opened. Pass Motion.navSpringSpec()
 * for navigation so it settles without overshoot — nav must not bounce.
 */
@Composable
fun LembaranEntrance(
    delayMillis: Int = 0,
    offsetY: Dp = 48.dp,
    spec: AnimationSpec<Float> = Motion.springSpec(),
    modifier: Modifier = Modifier,
    component: String = "",
    content: @Composable () -> Unit
) {
    val entranceKey = component
    var visible by remember { mutableStateOf(playedEntranceKeys.contains(entranceKey)) }
    LaunchedEffect(Unit) {
        if (!visible) {
            if (delayMillis > 0) delay(delayMillis.toLong())
            visible = true
            playedEntranceKeys.add(entranceKey)
        }
    }
    val alpha by animateFloatFixed(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spec,
        label = "lembaranEntranceAlpha"
    )
    val offsetYPx = with(LocalDensity.current) { offsetY.toPx() }
    val translationY by animateFloatFixed(
        targetValue = if (visible) 0f else offsetYPx,
        animationSpec = spec,
        label = "lembaranEntranceOffsetY"
    )
    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            this.translationY = translationY
        }
    ) { content() }
}
