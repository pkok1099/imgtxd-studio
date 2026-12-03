package com.onlasdan.studio.ui.view3d

import android.opengl.GLSurfaceView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.onlasdan.studio.R
import com.onlasdan.studio.ui.theme.Spacing

enum class TouchInteractionMode {
    ROTATE,
    PAN
}

/**
 * GL viewport with overlaid interaction-mode, zoom, wireframe and reset
 * controls.
 */
@Composable
fun Dff3dViewport(
    mesh: Dff3dMesh?,
    modifier: Modifier = Modifier
) {
    var rotX by remember { mutableFloatStateOf(-20f) }
    var rotY by remember { mutableFloatStateOf(30f) }
    var scale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var wireframe by remember { mutableStateOf(false) }
    var activeMode by remember { mutableStateOf(TouchInteractionMode.ROTATE) }

    val renderer = remember { DffGlRenderer() }

    LaunchedEffect(mesh) {
        renderer.mesh = mesh
    }

    LaunchedEffect(rotX, rotY, scale, panX, panY, wireframe) {
        renderer.rotX = rotX
        renderer.rotY = rotY
        renderer.zoomScale = scale
        renderer.panX = panX
        renderer.panY = panY
        renderer.wireframe = wireframe
    }

    val overlayColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
    val overlayContent = MaterialTheme.colorScheme.onSurface
    val activeContainer = MaterialTheme.colorScheme.secondaryContainer
    val activeContent = MaterialTheme.colorScheme.onSecondaryContainer

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .pointerInput(activeMode) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    when (activeMode) {
                        TouchInteractionMode.ROTATE -> {
                            rotY += dragAmount.x * 0.45f
                            rotX = (rotX + dragAmount.y * 0.45f).coerceIn(-89f, 89f)
                        }
                        TouchInteractionMode.PAN -> {
                            panX += dragAmount.x * 0.4f
                            panY += dragAmount.y * 0.4f
                        }
                    }
                }
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                }
            },
            update = { _ ->
                renderer.mesh = mesh
                renderer.rotX = rotX
                renderer.rotY = rotY
                renderer.zoomScale = scale
                renderer.panX = panX
                renderer.panY = panY
                renderer.wireframe = wireframe
            }
        )

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = overlayColor,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = Spacing.l)
        ) {
            Row(
                modifier = Modifier.padding(Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = activeMode == TouchInteractionMode.ROTATE,
                    onClick = { activeMode = TouchInteractionMode.ROTATE },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Rotate90DegreesCcw,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.viewport_rotate_object)) },
                    shape = MaterialTheme.shapes.small
                )

                FilterChip(
                    selected = activeMode == TouchInteractionMode.PAN,
                    onClick = { activeMode = TouchInteractionMode.PAN },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.PanTool,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.viewport_pan_object)) },
                    shape = MaterialTheme.shapes.small
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FilledTonalIconButton(
                onClick = { scale = (scale * 1.25f).coerceAtMost(8.0f) },
                shape = MaterialTheme.shapes.small,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = overlayColor,
                    contentColor = overlayContent
                )
            ) {
                Icon(Icons.Outlined.ZoomIn, contentDescription = stringResource(R.string.viewport_zoom_in))
            }

            FilledTonalIconButton(
                onClick = { scale = (scale * 0.8f).coerceAtLeast(0.2f) },
                shape = MaterialTheme.shapes.small,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = overlayColor,
                    contentColor = overlayContent
                )
            ) {
                Icon(Icons.Outlined.ZoomOut, contentDescription = stringResource(R.string.viewport_zoom_out))
            }

            FilledTonalIconButton(
                onClick = { wireframe = !wireframe },
                shape = MaterialTheme.shapes.small,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = if (wireframe) activeContainer else overlayColor,
                    contentColor = if (wireframe) activeContent else overlayContent
                )
            ) {
                Icon(
                    imageVector = if (wireframe) Icons.Outlined.ViewInAr else Icons.Outlined.GridOn,
                    contentDescription = stringResource(R.string.viewport_toggle_wireframe)
                )
            }

            FilledTonalIconButton(
                onClick = {
                    rotX = -20f
                    rotY = 30f
                    scale = 1f
                    panX = 0f
                    panY = 0f
                },
                shape = MaterialTheme.shapes.small,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = overlayColor,
                    contentColor = overlayContent
                )
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.viewport_reset_camera))
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = Spacing.m, bottom = Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = overlayColor
            ) {
                Text(
                    text = if (activeMode == TouchInteractionMode.ROTATE) {
                        stringResource(R.string.viewport_hint_rotate)
                    } else {
                        stringResource(R.string.viewport_hint_pan)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = overlayContent,
                    modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs)
                )
            }

            if (mesh != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f)
                ) {
                    Text(
                        text = stringResource(
                            R.string.viewport_mesh_summary,
                            mesh.vertexCount,
                            mesh.indexCount / 3,
                            (scale * 100).toInt()
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xs)
                    )
                }
            }
        }
    }
}
