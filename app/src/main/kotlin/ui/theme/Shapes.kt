package com.onlasdan.studio.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

// Lembaran Naik: controls use the design's 8dp/12dp radii; the sheet that
// rises over the field uses 24dp on all four corners. Its top edge mirrors
// the vermilion field; the dock's top edge (DockTopShape) mirrors it from
// below, so the field and the dock pinch the sheet.
val SheetShape = RoundedCornerShape(
    topStart = 24.dp,
    topEnd = 24.dp,
    bottomStart = 24.dp,
    bottomEnd = 24.dp
)

// Dock shape: the top edge is the vertical mirror of the sheet's rounded top
// corners. The vermilion dock bulges UP at the left/right edges (high at the
// corners, lower in the middle), so the dock and the field pinch the middle
// sheet from below and above. A standard RoundedCornerShape cannot express
// this (it can only cut corners away), so the outline is drawn explicitly:
// a rectangle whose top edge is a shallow arch that rises at the corners.
// Drawn counterclockwise with positive sweeps.
class DockTopShape(private val radius: Dp) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val r = with(density) { radius.toPx() }
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(0f, h)
            lineTo(w, h)
            lineTo(w, 0f)
            // Top-right corner: quarter circle centred at (w - r, 0),
            // from (w, 0) to (w - r, r).
            arcTo(
                rect = Rect(left = w - 2f * r, top = -r, right = w, bottom = r),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            lineTo(r, r)
            // Top-left corner: quarter circle centred at (r, 0),
            // from (r, r) to (0, 0).
            arcTo(
                rect = Rect(left = 0f, top = -r, right = 2f * r, bottom = r),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            close()
        }
        return Outline.Generic(path)
    }
}

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

// Flat sheets and rows get their depth from hairlines, not shadows.
object AppElevation {
    val card = 0.dp
    val menu = 0.dp
    val sheet = 0.dp
}

object AppRadius {
    val slice = 2.dp
    val control = 8.dp
    val button = 12.dp
    val card = 12.dp
    val panel = 16.dp
    val sheet = 24.dp
    val thumb = 8.dp
}
