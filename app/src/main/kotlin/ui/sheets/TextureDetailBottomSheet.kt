package com.onlasdan.studio.ui.sheets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.onlasdan.studio.R
import com.onlasdan.studio.txd.TxdEntry
import com.onlasdan.studio.ui.FloatingSheet
import com.onlasdan.studio.ui.theme.Spacing
import com.onlasdan.studio.util.AppSettings
import com.onlasdan.studio.util.TxdBgColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextureDetailBottomSheet(
    entry: TxdEntry,
    onDismissRequest: () -> Unit,
    onReplaceTexture: () -> Unit,
    onExportTexture: () -> Unit,
    onRenameTexture: (() -> Unit)? = null,
    onDeleteTexture: (() -> Unit)? = null,
    onEditProperties: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var selectedBgColor by remember { mutableStateOf(AppSettings.cachedTxdBgColor) }

    val previewBg = if (selectedBgColor.argb != 0L) {
        Color(selectedBgColor.argb)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }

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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(previewBg),
                contentAlignment = Alignment.Center
            ) {
                val bmp = entry.bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = entry.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text(
                        text = stringResource(R.string.preview_not_available),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Background",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TxdBgColor.values().forEach { colorOpt ->
                    val isSelected = selectedBgColor == colorOpt
                    val chipColor = if (colorOpt.argb != 0L) Color(colorOpt.argb) else MaterialTheme.colorScheme.surfaceContainerHighest
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(chipColor)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = MaterialTheme.shapes.extraSmall
                            )
                            .clickable {
                                selectedBgColor = colorOpt
                                coroutineScope.launch {
                                    AppSettings.setTxdBgColor(context, colorOpt)
                                }
                            }
                    )
                }
            }

            Column {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    text = stringResource(R.string.texture_detail_format, entry.dimensionsLabel, entry.formatLabel, entry.depth),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m)
            ) {
                Button(
                    onClick = {
                        onDismissRequest()
                        onReplaceTexture()
                    },
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(Spacing.s))
                    Text(
                        text = stringResource(R.string.replace_texture),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = {
                        onDismissRequest()
                        onExportTexture()
                    },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileDownload,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(Spacing.s))
                    Text(
                        text = stringResource(R.string.export_png),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            if (onRenameTexture != null || onDeleteTexture != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s)
                ) {
                    if (onRenameTexture != null) {
                        OutlinedButton(
                            onClick = {
                                onDismissRequest()
                                onRenameTexture()
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(Spacing.s))
                            Text(
                                text = stringResource(R.string.rename),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    if (onDeleteTexture != null) {
                        OutlinedButton(
                            onClick = {
                                onDismissRequest()
                                onDeleteTexture()
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(Spacing.s))
                            Text(
                                text = stringResource(R.string.delete),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            if (onEditProperties != null) {
                OutlinedButton(
                    onClick = {
                        onDismissRequest()
                        onEditProperties()
                    },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(Spacing.s))
                    Text(
                        text = stringResource(R.string.txd_properties_btn),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
