package com.onlasdan.studio.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.onlasdan.studio.R
import com.onlasdan.studio.ui.FloatingSheet
import com.onlasdan.studio.ui.components.BlockDivider
import com.onlasdan.studio.ui.components.SectionLabel
import com.onlasdan.studio.ui.components.SheetTitle
import com.onlasdan.studio.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TexdbMoreActionsBottomSheet(
    onDismissRequest: () -> Unit,
    folderName: String,
    onImportImages: () -> Unit,
    onImportTxd: () -> Unit,
    onRebuildCache: () -> Unit,
    onRepackDxt: () -> Unit,
    onRepackEtc: () -> Unit,
    onRepackRaw: () -> Unit,
    onCheckDff: () -> Unit,
    onApplyToGame: (() -> Unit)? = null,
    onCacheInfo: () -> Unit,
    onSelectCategory: (() -> Unit)? = null,
    categoryName: String? = null,
    sortMode: Int,
    onSetSortMode: (Int) -> Unit,
    onCloseCache: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    FloatingSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.l)
        ) {
            Column {
                SheetTitle(stringResource(R.string.texdb_options_title))
                Text(
                    text = folderName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                SectionLabel(stringResource(R.string.cache_operations_section))

                ActionGroup {
                    TexdbActionRow(
                        icon = Icons.Outlined.AddPhotoAlternate,
                        title = stringResource(R.string.import_from_images),
                        subtitle = stringResource(R.string.import_from_images_desc),
                        onClick = {
                            onDismissRequest()
                            onImportImages()
                        }
                    )
                    BlockDivider()
                    TexdbActionRow(
                        icon = Icons.Outlined.FolderZip,
                        title = stringResource(R.string.import_from_txd),
                        subtitle = stringResource(R.string.import_from_txd_desc),
                        onClick = {
                            onDismissRequest()
                            onImportTxd()
                        }
                    )
                    BlockDivider()
                    TexdbActionRow(
                        icon = Icons.Outlined.Build,
                        title = stringResource(R.string.rebuild_cache),
                        subtitle = stringResource(R.string.rebuild_cache_desc),
                        onClick = {
                            onDismissRequest()
                            onRebuildCache()
                        }
                    )
                    if (onApplyToGame != null) {
                        BlockDivider()
                        TexdbActionRow(
                            icon = Icons.Outlined.SaveAlt,
                            title = stringResource(R.string.apply_to_game),
                            subtitle = stringResource(R.string.apply_to_game_desc),
                            onClick = {
                                onDismissRequest()
                                onApplyToGame()
                            }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                SectionLabel(stringResource(R.string.format_integrity_section))

                ActionGroup {
                    TexdbActionRow(
                        icon = Icons.Outlined.AutoFixHigh,
                        title = stringResource(R.string.repack_to_dxt),
                        subtitle = stringResource(R.string.repack_to_dxt_desc),
                        onClick = {
                            onDismissRequest()
                            onRepackDxt()
                        }
                    )
                    BlockDivider()
                    TexdbActionRow(
                        icon = Icons.Outlined.AutoFixHigh,
                        title = stringResource(R.string.repack_to_etc),
                        subtitle = stringResource(R.string.repack_to_etc_desc),
                        onClick = {
                            onDismissRequest()
                            onRepackEtc()
                        }
                    )
                    BlockDivider()
                    TexdbActionRow(
                        icon = Icons.Outlined.AutoFixHigh,
                        title = stringResource(R.string.repack_to_raw),
                        subtitle = stringResource(R.string.repack_to_raw_desc),
                        onClick = {
                            onDismissRequest()
                            onRepackRaw()
                        }
                    )
                    BlockDivider()
                    TexdbActionRow(
                        icon = Icons.Outlined.Checklist,
                        title = stringResource(R.string.check_dff_textures),
                        subtitle = stringResource(R.string.check_dff_textures_desc),
                        onClick = {
                            onDismissRequest()
                            onCheckDff()
                        }
                    )
                    BlockDivider()
                    TexdbActionRow(
                        icon = Icons.Outlined.Info,
                        title = stringResource(R.string.cache_info),
                        subtitle = stringResource(R.string.cache_info_desc),
                        onClick = {
                            onDismissRequest()
                            onCacheInfo()
                        }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                SectionLabel(stringResource(R.string.view_sorting_section))

                ActionGroup {
                    if (onSelectCategory != null) {
                        TexdbActionRow(
                            icon = Icons.Outlined.Category,
                            title = stringResource(R.string.category_filter_format, categoryName ?: "All"),
                            subtitle = stringResource(R.string.filter_textures_desc),
                            onClick = {
                                onDismissRequest()
                                onSelectCategory()
                            }
                        )
                        BlockDivider()
                    }
                    TexdbActionRow(
                        icon = Icons.Outlined.SortByAlpha,
                        title = if (sortMode == 0) stringResource(R.string.sort_by_name_active) else stringResource(R.string.sort_by_name),
                        subtitle = stringResource(R.string.sort_alphabetical_desc),
                        onClick = {
                            onSetSortMode(0)
                            onDismissRequest()
                        }
                    )
                    BlockDivider()
                    TexdbActionRow(
                        icon = Icons.Outlined.Straighten,
                        title = if (sortMode == 1) stringResource(R.string.sort_by_size_active) else stringResource(R.string.sort_by_size),
                        subtitle = stringResource(R.string.sort_size_desc),
                        onClick = {
                            onSetSortMode(1)
                            onDismissRequest()
                        }
                    )
                    BlockDivider()
                    TexdbActionRow(
                        icon = Icons.Outlined.AspectRatio,
                        title = if (sortMode == 2) stringResource(R.string.sort_by_dimensions_active) else stringResource(R.string.sort_by_dimensions),
                        subtitle = stringResource(R.string.sort_dimensions_desc),
                        onClick = {
                            onSetSortMode(2)
                            onDismissRequest()
                        }
                    )
                }
            }

            if (onCloseCache != null) {
                ActionGroup {
                    TexdbActionRow(
                        icon = Icons.Outlined.Close,
                        title = stringResource(R.string.close_cache),
                        subtitle = stringResource(R.string.close_cache_desc),
                        onClick = {
                            onDismissRequest()
                            onCloseCache()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionGroup(content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun TexdbActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.l, vertical = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
