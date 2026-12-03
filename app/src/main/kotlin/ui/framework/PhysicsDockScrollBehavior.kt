package com.onlasdan.studio.ui.framework

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.onlasdan.studio.ui.theme.Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

// Max offset change per scroll callback, in px. A very fast fling can deliver
// hundreds of px in a single callback; letting the dock follow 1:1 teleports
// it from visible to hidden in one frame. Capping the step keeps it moving
// smoothly (it still hides in ~10 frames) while normal scrolls (tens of px
// per callback) follow 1:1.
private const val MAX_OFFSET_STEP_PX = 40f

/**
 * State and physics-based nested scroll controller for floating docks and toolbars.
 *
 * Implements smooth continuous dragging, inertia, velocity-based flings, and
 * spring settling inspired by AndroidX FloatingToolbar exitAlwaysScrollBehavior.
 *
 * The offset is a synchronous float state, not an Animatable. The drag
 * callbacks (onPreScroll/onPostScroll) are NOT suspend, so the offset must be
 * written directly — Animatable.snapTo is suspend, and launching it from
 * those callbacks lagged a frame behind the finger, so the dock jumped to
 * catch up on every fast scroll down. The spring settle runs in onPostFling
 * (which IS suspend) via the top-level animate(), which reports each frame
 * into the same state. A settle in flight is cancelled the moment the user
 * drags again, so the finger always wins.
 *
 * @param maxOffsetPx Maximum distance in pixels the dock can translate downward (offscreen).
 * @param coroutineScope Scope for launching the settling animations.
 * @param snapAnimationSpec Spring spec used when settling to fully visible (0f) or hidden (maxOffsetPx).
 */
@Stable
class PhysicsDockScrollBehavior(
    var maxOffsetPx: Float,
    private val coroutineScope: CoroutineScope,
    private val snapAnimationSpec: AnimationSpec<Float> = Motion.navSpringSpec()
) {
    // Synchronous offset: written directly by the drag callbacks, read by the
    // dock's graphicsLayer. No Animatable here — see the class doc.
    private val offsetState = mutableFloatStateOf(0f)

    // The settle animation in flight, if any. Cancelled when the user drags.
    private var settleJob: Job? = null

    /**
     * Current translation Y in pixels (0f = fully visible, maxOffsetPx = hidden below viewport).
     */
    val offsetPx: Float
        get() = offsetState.floatValue

    /**
     * Fraction of collapse from 0f (fully visible) to 1f (fully hidden).
     */
    val collapseFraction: Float
        get() = if (maxOffsetPx > 0f) (offsetState.floatValue / maxOffsetPx).coerceIn(0f, 1f) else 0f

    private fun cancelSettle() {
        settleJob?.cancel()
        settleJob = null
    }

    private fun startSettle(targetOffset: Float, initialVelocity: Float = 0f) {
        cancelSettle()
        settleJob = coroutineScope.launch(Motion.FixedDurationScale) {
            // The settle runs under a fixed 1x duration scale so it ignores
            // the system animator setting (see Motion.FixedDurationScale).
            // animate() reports each frame into offsetState, so the dock
            // follows the spring with no jump at the start.
            animate(
                initialValue = offsetState.floatValue,
                targetValue = targetOffset,
                initialVelocity = initialVelocity,
                animationSpec = snapAnimationSpec
            ) { value, _ ->
                offsetState.floatValue = value
            }
            offsetState.floatValue = targetOffset
        }
    }

    /**
     * NestedScrollConnection that intercepts scroll and fling gestures from scrollable containers.
     */
    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (maxOffsetPx <= 0f) return Offset.Zero

            // When scrolling down (content moves up, available.y < 0):
            // toolbar translates downward toward maxOffsetPx (exits).
            if (available.y < 0f) {
                // The user took over: stop any settle, then move in the same
                // frame as the finger. No coroutine, no lag, no jump.
                cancelSettle()
                val prevValue = offsetState.floatValue
                val desired = (prevValue - available.y).coerceIn(0f, maxOffsetPx)
                // Rate-limit: never move more than one step per callback, or
                // a very fast fling teleports the dock in a single frame.
                // The consumed amount is the capped step, so the content
                // gets the rest of the scroll.
                val newValue = minOf(desired, prevValue + MAX_OFFSET_STEP_PX)
                val consumedY = prevValue - newValue // negative or zero
                offsetState.floatValue = newValue
                return Offset(0f, consumedY)
            }

            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            if (maxOffsetPx <= 0f) return Offset.Zero

            // When scrolling up / pulling down (content moves down, available.y > 0):
            // toolbar reverses movement and re-enters immediately.
            if (available.y > 0f) {
                // Same as onPreScroll: cancel the settle, move this frame,
                // rate-limited so a very fast fling up does not teleport
                // the dock back in a single frame either.
                cancelSettle()
                val prevValue = offsetState.floatValue
                val desired = (prevValue - available.y).coerceIn(0f, maxOffsetPx)
                val newValue = maxOf(desired, prevValue - MAX_OFFSET_STEP_PX)
                val consumedY = prevValue - newValue // positive or zero
                offsetState.floatValue = newValue
                return Offset(0f, consumedY)
            }

            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (maxOffsetPx <= 0f) return Velocity.Zero

            val velocityY = available.y
            // Settle according to fling velocity or current offset midpoint
            val targetOffset = when {
                velocityY < -350f -> maxOffsetPx // fast scroll down -> hide dock smoothly
                velocityY > 350f -> 0f            // fast scroll up -> reveal dock smoothly
                offsetState.floatValue > (maxOffsetPx * 0.45f) -> maxOffsetPx
                else -> 0f
            }

            // Already there: no settle. On a very fast fling down the dock is
            // usually already hidden here; animating from the target to
            // itself with the fling's huge velocity would overshoot and snap
            // back — a visible jump.
            if (abs(offsetState.floatValue - targetOffset) < 1f) {
                offsetState.floatValue = targetOffset
                return Velocity.Zero
            }

            // Clamp the fling velocity to the dock's own range. The content
            // flings thousands of px/s, but the dock only travels
            // maxOffsetPx; feeding the raw velocity into the settle
            // teleports the dock the remaining distance in under a frame.
            // Cap it so the settle reads as motion, never a teleport.
            val maxVelocity = maxOffsetPx * 3f
            val clampedVelocity = (-velocityY).coerceIn(-maxVelocity, maxVelocity)

            startSettle(targetOffset, initialVelocity = clampedVelocity)
            // Wait for the settle (or for a drag to cancel it) before the
            // fling is considered handled.
            settleJob?.join()

            return Velocity.Zero
        }
    }

    /**
     * Instantly or smoothly resets the dock to fully visible.
     */
    fun show(animate: Boolean = true) {
        if (animate) {
            startSettle(0f)
        } else {
            cancelSettle()
            offsetState.floatValue = 0f
        }
    }

    /**
     * Updates maxOffsetPx dynamically when density or container insets change.
     */
    fun updateMaxOffset(newMaxOffsetPx: Float) {
        if (maxOffsetPx != newMaxOffsetPx) {
            maxOffsetPx = newMaxOffsetPx
            if (offsetState.floatValue > newMaxOffsetPx && newMaxOffsetPx > 0f) {
                // The settle was aiming at the old max; stop it, then clamp.
                cancelSettle()
                offsetState.floatValue = newMaxOffsetPx
            }
        }
    }
}

/**
 * Creates and remembers a [PhysicsDockScrollBehavior] with natural inertia and eased settling.
 *
 * @param maxOffsetPx Maximum translation distance in pixels.
 */
@Composable
fun rememberPhysicsDockScrollBehavior(
    maxOffsetPx: Float = 300f
): PhysicsDockScrollBehavior {
    val coroutineScope = rememberCoroutineScope()
    val behavior = remember {
        PhysicsDockScrollBehavior(
            maxOffsetPx = maxOffsetPx,
            coroutineScope = coroutineScope
        )
    }
    behavior.updateMaxOffset(maxOffsetPx)
    return behavior
}
