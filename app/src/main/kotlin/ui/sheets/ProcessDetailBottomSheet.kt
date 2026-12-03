package com.onlasdan.studio.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.onlasdan.studio.R
import com.onlasdan.studio.process.AppProcess
import com.onlasdan.studio.process.ProcessStatus
import com.onlasdan.studio.ui.FloatingSheet
import com.onlasdan.studio.ui.components.ConfirmSheet
import com.onlasdan.studio.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProcessDetailBottomSheet(
    process: AppProcess,
    onDismissRequest: () -> Unit,
    onCancelProcess: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showConfirmCancel by remember { mutableStateOf(false) }

    FloatingSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.l)
        ) {
            Column {
                Text(
                    text = process.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = process.targetFile,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.l),
                    verticalArrangement = Arrangement.spacedBy(Spacing.m)
                ) {
                    val pct = (process.progress * 100).toInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = process.message ?: "Processing...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    LinearProgressIndicator(
                        progress = { process.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(MaterialTheme.shapes.extraSmall),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )

                    if (process.total > 0) {
                        Text(
                            text = stringResource(R.string.step_current_of_total, process.current, process.total),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (process.status == ProcessStatus.RUNNING || process.status == ProcessStatus.QUEUED) {
                OutlinedButton(
                    onClick = { showConfirmCancel = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Icon(Icons.Outlined.Cancel, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(Spacing.s))
                    Text(
                        text = stringResource(R.string.cancel_process),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }

    if (showConfirmCancel) {
        ConfirmSheet(
            title = stringResource(R.string.cancel_process_dialog_title),
            message = "Cancel this operation? Unfinished changes will be rolled back safely.",
            confirmLabel = stringResource(R.string.confirm_cancel_process),
            dismissLabel = stringResource(R.string.dismiss_continue_process),
            danger = true,
            onDismissRequest = { showConfirmCancel = false },
            onConfirm = {
                showConfirmCancel = false
                onCancelProcess(process.id)
                onDismissRequest()
            }
        )
    }
}
