package com.onlasdan.studio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.onlasdan.studio.R
import com.onlasdan.studio.ui.framework.LembaranFieldHeader
import com.onlasdan.studio.ui.framework.LembaranStatusRow
import com.onlasdan.studio.ui.theme.SemanticColors
import com.onlasdan.studio.ui.theme.Spacing

/**
 * Field header used by the archive and tool pages: app identity on the
 * vermilion field, with the Shizuku state as the design's permit row.
 */
@Composable
fun BlockHeader(
    isShizukuActive: Boolean,
    onShizukuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LembaranFieldHeader(modifier = modifier) {
        LembaranStatusRow(
            label = stringResource(R.string.shizuku_access_status),
            actionLabel = stringResource(
                if (isShizukuActive) R.string.shizuku_connected else R.string.shizuku_connect
            ),
            onAction = onShizukuClick,
            indicatorColor = if (isShizukuActive) SemanticColors.Success else SemanticColors.Warning
        )
    }
}

/**
 * Home navigation: one flat isometric block whose four faces are the four
 * primary tools. Flat fills and 1dp grooves, no perspective or lighting.
 */
@Composable
fun ArchiveBlockNav(
    openImgLabel: String,
    txdLabel: String,
    texdbLabel: String,
    dffLabel: String,
    onOpenImg: () -> Unit,
    onOpenTxd: () -> Unit,
    onOpenTexdb: () -> Unit,
    onInspectDff: () -> Unit,
    modifier: Modifier = Modifier
) {
    val topFace = MaterialTheme.colorScheme.surfaceContainerHighest
    val leftFace = MaterialTheme.colorScheme.surfaceContainerHigh
    val rightFace = MaterialTheme.colorScheme.surfaceContainer
    val line = MaterialTheme.colorScheme.outlineVariant
    val paper = MaterialTheme.colorScheme.onSurface

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.1f)
    ) {
        val h = maxHeight
        val w = maxWidth

        Canvas(modifier = Modifier.matchParentSize()) {
            drawArchiveBlock(topFace, leftFace, rightFace, line)
            val slab = blockPath(
                0.24f to 0.86f, 0.76f to 0.86f, 0.82f to 0.97f, 0.18f to 0.97f
            )
            drawPath(slab, leftFace)
            drawPath(slab, line, style = Stroke(width = 1.dp.toPx()))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(h * 0.42f)
                .align(Alignment.TopCenter)
                .clickable(role = Role.Button, onClick = onOpenImg),
            contentAlignment = Alignment.Center
        ) {
            BlockFaceLabel(openImgLabel, paper, marker = true)
        }

        Box(
            modifier = Modifier
                .width(w / 2)
                .height(h * 0.44f)
                .align(Alignment.TopStart)
                .offset(y = h * 0.40f)
                .clickable(role = Role.Button, onClick = onOpenTxd),
            contentAlignment = Alignment.Center
        ) {
            BlockFaceLabel(txdLabel, paper)
        }

        Box(
            modifier = Modifier
                .width(w / 2)
                .height(h * 0.44f)
                .align(Alignment.TopEnd)
                .offset(y = h * 0.40f)
                .clickable(role = Role.Button, onClick = onOpenTexdb),
            contentAlignment = Alignment.Center
        ) {
            BlockFaceLabel(texdbLabel, paper)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(h * 0.16f)
                .align(Alignment.BottomCenter)
                .clickable(role = Role.Button, onClick = onInspectDff),
            contentAlignment = Alignment.Center
        ) {
            BlockFaceLabel(dffLabel, paper)
        }
    }
}

@Composable
private fun BlockFaceLabel(text: String, color: Color, marker: Boolean = false) {
    Row(
        modifier = Modifier.padding(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s)
    ) {
        if (marker) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 2,
            textAlign = TextAlign.Center
        )
    }
}

/** The launcher block at small size: identity for empty states only. */
@Composable
fun BlockMark(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val topFace = MaterialTheme.colorScheme.surfaceContainerHighest
    val leftFace = MaterialTheme.colorScheme.surfaceContainerHigh
    val rightFace = MaterialTheme.colorScheme.surfaceContainer
    val line = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier.size(size)) {
        drawArchiveBlock(topFace, leftFace, rightFace, line)
    }
}

private fun DrawScope.drawArchiveBlock(
    topFace: Color,
    leftFace: Color,
    rightFace: Color,
    line: Color
) {
    drawPath(blockPath(0.5f to 0.02f, 0.92f to 0.26f, 0.5f to 0.50f, 0.08f to 0.26f), topFace)
    drawPath(blockPath(0.08f to 0.26f, 0.5f to 0.50f, 0.5f to 0.82f, 0.08f to 0.58f), leftFace)
    drawPath(blockPath(0.5f to 0.50f, 0.92f to 0.26f, 0.92f to 0.58f, 0.5f to 0.82f), rightFace)

    val stroke = 1.dp.toPx()
    listOf(0.38f to 0.62f, 0.48f to 0.72f).forEach { (topY, bottomY) ->
        drawLine(line, Offset(0.08f * size.width, topY * size.height), Offset(0.5f * size.width, bottomY * size.height), strokeWidth = stroke)
        drawLine(line, Offset(0.92f * size.width, topY * size.height), Offset(0.5f * size.width, bottomY * size.height), strokeWidth = stroke)
    }
}

private fun DrawScope.blockPath(vararg points: Pair<Float, Float>): Path {
    val w = size.width
    val h = size.height
    return Path().apply {
        points.forEachIndexed { index, (x, y) ->
            if (index == 0) moveTo(x * w, y * h) else lineTo(x * w, y * h)
        }
        close()
    }
}

/** The design's permit row for storage access, on the vermilion field. */
@Composable
fun StorageAccessRow(
    onGrant: () -> Unit,
    modifier: Modifier = Modifier
) {
    LembaranStatusRow(
        label = stringResource(R.string.storage_permission_title),
        actionLabel = stringResource(R.string.grant_permission),
        onAction = onGrant,
        modifier = modifier
    )
}

/** Sentence-case section label in mono; no rule, no tracking, no caps. */
@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = color
    )
}

@Composable
fun BlockDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outlineVariant
) {
    HorizontalDivider(modifier = modifier, thickness = 1.dp, color = color)
}
