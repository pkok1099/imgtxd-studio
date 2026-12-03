package com.onlasdan.studio.ui

import androidx.compose.animation.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.onlasdan.studio.R
import com.onlasdan.studio.ui.theme.Motion
import com.onlasdan.studio.ui.theme.Spacing

data class DockTabItem(
    val id: String,
    val icon: ImageVector,
    val contentDescription: String,
    val isSelected: Boolean = false,
    val onClick: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FloatingPillDock(
    items: List<DockTabItem>,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    isSelectionMode: Boolean = false,
    selectedCount: Int = 0,
    onExtractSelected: () -> Unit = {},
    onDeleteSelected: () -> Unit = {},
    onCancelSelection: () -> Unit = {}
) {
    val isImeVisible = WindowInsets.isImeVisible
    val actualVisible = visible && !isImeVisible

    AnimatedVisibility(
        visible = actualVisible,
        enter = fadeIn(animationSpec = Motion.standardSpec()) +
                slideInVertically(initialOffsetY = { it }, animationSpec = Motion.standardSpec()),
        exit = fadeOut(animationSpec = Motion.quickSpec()) +
               slideOutVertically(targetOffsetY = { it }, animationSpec = Motion.quickSpec()),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = Spacing.xxl)
                .padding(bottom = Spacing.l)
                .navigationBarsPadding()
                .height(64.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            AnimatedContent(
                targetState = isSelectionMode,
                transitionSpec = {
                    (fadeIn(animationSpec = Motion.quickSpec()) +
                            scaleIn(initialScale = 0.96f, animationSpec = Motion.quickSpec()))
                        .togetherWith(
                            fadeOut(animationSpec = Motion.quickSpec()) +
                                    scaleOut(targetScale = 0.96f, animationSpec = Motion.quickSpec())
                        )
                },
                label = "dockModeSwitch"
            ) { selecting ->
                if (selecting) {
                    // Selection actions
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = Spacing.l),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.dock_selected_count, selectedCount),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s)
                        ) {
                            Button(
                                onClick = onExtractSelected,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = Spacing.m, vertical = Spacing.xs)
                            ) {
                                Icon(
                                    Icons.Outlined.FileDownload,
                                    contentDescription = stringResource(R.string.dock_extract_selected),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(Spacing.xs))
                                Text(stringResource(R.string.extract), style = MaterialTheme.typography.labelMedium)
                            }

                            Button(
                                onClick = onDeleteSelected,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                contentPadding = PaddingValues(horizontal = Spacing.m, vertical = Spacing.xs)
                            ) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = stringResource(R.string.dock_delete_selected),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(Spacing.xs))
                                Text(stringResource(R.string.delete), style = MaterialTheme.typography.labelMedium)
                            }

                            IconButton(
                                onClick = onCancelSelection,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.dock_cancel_selection),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    // Normal navigation
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = Spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        items.forEach { item ->
                            DockTabButton(item = item)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockTabButton(item: DockTabItem) {
    val interactionSource = remember { MutableInteractionSource() }
    val isSelected = item.isSelected

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
        animationSpec = Motion.quickSpec(),
        label = "dockContainerColor"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else Color.Transparent,
        animationSpec = Motion.quickSpec(),
        label = "dockBorderColor"
    )

    val iconTint by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = Motion.quickSpec(),
        label = "dockIconTint"
    )

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(containerColor)
            .border(1.dp, borderColor, MaterialTheme.shapes.medium)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, radius = 24.dp),
                onClick = item.onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.contentDescription,
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )
    }
}
