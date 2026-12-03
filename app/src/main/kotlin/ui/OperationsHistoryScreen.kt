package com.onlasdan.studio.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.onlasdan.studio.R
import com.onlasdan.studio.process.JobHistoryStore
import com.onlasdan.studio.process.OperationHistoryRecord
import com.onlasdan.studio.ui.framework.ContextualDockItem
import com.onlasdan.studio.ui.framework.DockTrailingSpace
import com.onlasdan.studio.ui.framework.LembaranEmptyState
import com.onlasdan.studio.ui.framework.LembaranRow
import com.onlasdan.studio.ui.framework.LembaranSectionHeader
import com.onlasdan.studio.ui.framework.ToolPageScaffold
import com.onlasdan.studio.ui.framework.dockInsetBottom
import com.onlasdan.studio.ui.theme.SemanticColors
import com.onlasdan.studio.ui.theme.Spacing
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dedicated Operations History Screen (TXD Tool parity). Displays finished
 * background operations as Lembaran Naik rows inside the rising sheet.
 */
@Composable
fun OperationsHistoryScreen(
    dockItems: List<ContextualDockItem>,
    isShizukuActive: Boolean,
    onShizukuClick: () -> Unit
) {
    val context = LocalContext.current
    var records by remember {
        JobHistoryStore.init(context)
        mutableStateOf(JobHistoryStore.load())
    }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")) }
    val subtitle = stringResource(R.string.operations_recorded_count, records.size)

    ToolPageScaffold(
        title = stringResource(R.string.operations_history_title),
        subtitle = subtitle,
        isShizukuActive = isShizukuActive,
        onShizukuClick = onShizukuClick,
        dockItems = dockItems,
        heroKicker = stringResource(R.string.lembaran_hero_history),
        heroValue = records.size.toString(),
        heroMeta = subtitle
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 24.dp,
                    end = 24.dp,
                    top = 4.dp,
                    bottom = dockInsetBottom()
                ),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                if (records.isNotEmpty()) {
                    item(key = "history_header_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = Spacing.m),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            LembaranSectionHeader(stringResource(R.string.recent_completed_tasks))
                            TextButton(
                                onClick = { showClearConfirmDialog = true },
                                shape = MaterialTheme.shapes.small,
                                contentPadding = PaddingValues(horizontal = Spacing.m, vertical = Spacing.xs)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteSweep,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(Spacing.s))
                                Text(
                                    text = stringResource(R.string.clear_all),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(records, key = { it.id }) { record ->
                        HistoryRecordRow(record = record, dateFormat = dateFormat)
                    }
                } else {
                    item(key = "history_empty_state") {
                        LembaranEmptyState(
                            title = stringResource(R.string.no_operations_yet),
                            description = stringResource(R.string.no_operations_desc),
                            thumbLabel = "HIS",
                            thumbColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                item(key = "history_trailing_space") {
                    Spacer(modifier = Modifier.height(DockTrailingSpace))
                }
            }
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            shape = MaterialTheme.shapes.large,
            icon = {
                Icon(
                    Icons.Outlined.DeleteSweep,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.clear_history_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.clear_history_dialog_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        JobHistoryStore.clear()
                        records = emptyList()
                        showClearConfirmDialog = false
                    },
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.clear_all))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearConfirmDialog = false },
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun HistoryRecordRow(
    record: OperationHistoryRecord,
    dateFormat: SimpleDateFormat
) {
    val (statusIcon, statusColor) = when (record.status) {
        "COMPLETED" -> Icons.Outlined.CheckCircle to SemanticColors.Success
        "FAILED" -> Icons.Outlined.Error to MaterialTheme.colorScheme.error
        else -> Icons.Outlined.Cancel to SemanticColors.Warning
    }
    val targetName = File(record.targetFile).name.ifBlank { record.targetFile }
    val failure = if (!record.message.isNullOrBlank() && record.status != "COMPLETED") {
        " · ${record.message}"
    } else {
        ""
    }
    val durationSec = record.durationMs / 1000.0

    LembaranRow(
        title = record.title,
        description = "$targetName$failure",
        meta = "${record.typeLabel} · ${dateFormat.format(Date(record.timestamp))} · " +
            String.format(Locale.US, "%.1f dtk", durationSec),
        icon = statusIcon,
        thumbColor = statusColor
    )
}
