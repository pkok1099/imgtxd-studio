package com.onlasdan.studio.ui.framework

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.onlasdan.studio.R
import com.onlasdan.studio.ui.theme.AppRadius
import com.onlasdan.studio.ui.theme.DockTopShape
import com.onlasdan.studio.ui.theme.Motion
import com.onlasdan.studio.ui.theme.animateColorFixed

data class ContextualDockItem(
    val id: String,
    val icon: ImageVector,
    val contentDescription: String,
    val isSelected: Boolean = false,
    val isEnabled: Boolean = true,
    val showDotBadge: Boolean = false,
    val label: String? = null,
    val onClick: () -> Unit
)

/**
 * The design's dock sits on the vermilion field: white icons, white bold active
 * item, no pill and no surface behind it. Labels are short destination names.
 */

// The dock entrance plays once per app process. The dock is re-created on
// every tab switch (each tab owns its own dock instance), so a remember()ed
// flag would reset and replay the entrance — the navbar would drop 24dp and
// spring back up on every switch. A process-level flag keeps it to the first
// appearance; later tabs get the dock instantly, no jump.
private var dockEntrancePlayed = false

@Composable
fun ContextualPillDock(
    items: List<ContextualDockItem>,
    modifier: Modifier = Modifier
) {
    val isKeyboardOpen = WindowInsets.ime.asPaddingValues().calculateBottomPadding() > 50.dp
    if (isKeyboardOpen || items.isEmpty()) return

    val displayItems = items.take(5)

    // First dock appearance plays the entrance; every later one (tab switch,
    // another screen) renders instantly. Plain var, not State: reading and
    // setting it here never triggers recomposition.
    val playEntrance = !dockEntrancePlayed
    if (playEntrance) dockEntrancePlayed = true

    if (playEntrance) {
        LembaranEntrance(
            delayMillis = 90,
            offsetY = 24.dp,
            spec = Motion.navSpringSpec(),
            modifier = modifier
        ) {
            DockBody(displayItems)
        }
    } else {
        DockBody(displayItems, modifier = modifier)
    }
}

@Composable
private fun DockBody(
    displayItems: List<ContextualDockItem>,
    modifier: Modifier = Modifier
) {
    Column(
        // Clip before background so the vermilion is cut to the shape; the
        // top padding keeps the icons below the shape's middle top edge (the
        // arch rises 24dp at the corners, so content starts below it).
        modifier = modifier
            .fillMaxWidth()
            .clip(DockTopShape(AppRadius.sheet))
            .background(MaterialTheme.colorScheme.primary)
            .padding(top = AppRadius.sheet)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top
        ) {
            displayItems.forEach { item ->
                DockItemButton(item = item, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DockItemButton(item: ContextualDockItem, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }

    val contentColor by animateColorFixed(
        targetValue = when {
            !item.isEnabled -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f)
            item.isSelected -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.68f)
        },
        animationSpec = Motion.quickSpec(),
        label = "dockContentColor"
    )

    Column(
        modifier = modifier
            .widthIn(min = 64.dp)
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(AppRadius.control))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                enabled = item.isEnabled,
                onClick = item.onClick
            )
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.contentDescription,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )

            // Marks the active file or an unsaved change on the field.
            if (item.showDotBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(7.dp)
                        .background(MaterialTheme.colorScheme.onPrimary, CircleShape)
                )
            }
        }

        Spacer(Modifier.size(4.dp))

        Text(
            text = item.label ?: defaultDockLabel(item.id),
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            fontWeight = if (item.isSelected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun defaultDockLabel(id: String): String = when (id) {
    "home" -> stringResource(R.string.dock_label_home)
    "archive" -> stringResource(R.string.dock_label_archive)
    "txd" -> stringResource(R.string.dock_label_txd)
    "history" -> stringResource(R.string.dock_label_history)
    "settings" -> stringResource(R.string.dock_label_settings)
    "search" -> stringResource(R.string.dock_label_search)
    "add" -> stringResource(R.string.dock_label_add)
    "import" -> stringResource(R.string.dock_label_import)
    "view" -> stringResource(R.string.dock_label_view)
    "save" -> stringResource(R.string.dock_label_save)
    "more" -> stringResource(R.string.dock_label_more)
    "export" -> stringResource(R.string.dock_label_export)
    "delete" -> stringResource(R.string.dock_label_delete)
    "select_all" -> stringResource(R.string.dock_label_select_all)
    "cancel" -> stringResource(R.string.dock_label_cancel)
    "export_selected" -> stringResource(R.string.dock_label_export)
    "delete_selected" -> stringResource(R.string.dock_label_delete)
    "add_textures" -> stringResource(R.string.dock_label_add)
    "auto_replace" -> stringResource(R.string.dock_label_replace)
    "cancel_selection" -> stringResource(R.string.dock_label_cancel)
    "mode" -> stringResource(R.string.dock_label_mode)
    "preview" -> stringResource(R.string.dock_label_preview)
    "apply_changes", "apply_original", "apply" -> stringResource(R.string.dock_label_apply)
    else -> id.replace('_', ' ')
}
