package com.onlasdan.studio.ui.framework

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.onlasdan.studio.R
import com.onlasdan.studio.process.AppProcess
import com.onlasdan.studio.ui.theme.LembaranFieldHairline
import com.onlasdan.studio.ui.theme.Spacing

@Composable
fun <T> ArchiveScreen(
    title: String,
    subtitle: String,
    isShizukuActive: Boolean,
    onShizukuClick: () -> Unit,
    items: List<T>,
    keyExtractor: (T) -> String,
    itemContent: @Composable (item: T) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    heroKicker: String = title,
    heroValue: String = items.size.toString(),
    heroMeta: String = subtitle,
    emptyTitle: String = "No files",
    emptyDescription: String = "No entries loaded in this archive yet.",
    emptyThumbLabel: String = "IMG",
    emptyThumbColor: Color = MaterialTheme.colorScheme.primary,
    emptyActionLabel: String? = null,
    onEmptyAction: (() -> Unit)? = null,
    isSearching: Boolean = false,
    searchQuery: String = "",
    searchPlaceholder: String = "Cari entri...",
    onSearchQueryChange: (String) -> Unit = {},
    onCloseSearch: () -> Unit = {},
    activeProcess: AppProcess? = null,
    isLoading: Boolean = false,
    onProcessPillClick: () -> Unit = {},
    gridColumns: Int = 1,
    scrollBehavior: PhysicsDockScrollBehavior? = null,
    dockContent: @Composable () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    val density = LocalDensity.current
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val effectiveScrollBehavior = scrollBehavior ?: rememberPhysicsDockScrollBehavior(
        maxOffsetPx = with(density) { (navBarPadding + DockInset).toPx() }
    )
    val bottomInset = dockInsetBottom()

    Scaffold(
        modifier = Modifier.nestedScroll(effectiveScrollBehavior.nestedScrollConnection),
        snackbarHost = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 96.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .padding(horizontal = Spacing.xl)
                            .wrapContentWidth()
                    ) {
                        Text(
                            text = data.visuals.message,
                            modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        topBar = {
            if (isSearching) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = Spacing.l, vertical = Spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s)
                    ) {
                        IconButton(onClick = onCloseSearch) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.archive_close_search),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = {
                                Text(
                                    searchPlaceholder,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                                )
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = MaterialTheme.colorScheme.onPrimary,
                                unfocusedTextColor = MaterialTheme.colorScheme.onPrimary,
                                cursorColor = MaterialTheme.colorScheme.onPrimary,
                                focusedBorderColor = LembaranFieldHairline,
                                unfocusedBorderColor = LembaranFieldHairline,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedPlaceholderColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
                                unfocusedPlaceholderColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                            ),
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.archive_clear_search),
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        )
                    }
                }
            }
        },
        containerColor = if (LocalSlotSheetRole.current == SlotSheetRole.INCOMING) Color.Transparent else MaterialTheme.colorScheme.primary
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding())
            ) {
                FieldHero(
                    kicker = heroKicker,
                    value = heroValue,
                    meta = heroMeta,
                    modifier = if (isSearching) {
                        Modifier.background(MaterialTheme.colorScheme.primary)
                    } else {
                        Modifier
                            .background(MaterialTheme.colorScheme.primary)
                            .statusBarsPadding()
                    }
                )

                LembaranSheet(modifier = Modifier.weight(1f)) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Immediate busy feedback: visible from the same frame
                        // the action is tapped, long before the background
                        // process indicator registers.
                        if (isLoading) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .zIndex(1f),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainer
                            )
                        }

                        if (items.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = bottomInset),
                                contentAlignment = Alignment.Center
                            ) {
                                LembaranEmptyState(
                                    title = emptyTitle,
                                    description = emptyDescription,
                                    thumbLabel = emptyThumbLabel,
                                    thumbColor = emptyThumbColor,
                                    actionLabel = emptyActionLabel,
                                    onAction = onEmptyAction
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 24.dp,
                                    end = 24.dp,
                                    top = 0.dp,
                                    bottom = bottomInset
                                ),
                                verticalArrangement = if (gridColumns > 1) {
                                    Arrangement.spacedBy(Spacing.xxs)
                                } else {
                                    Arrangement.spacedBy(0.dp)
                                }
                            ) {
                                item(key = "sheet_header", contentType = "header") {
                                    LembaranSectionHeader("$title · $subtitle")
                                }

                                if (gridColumns > 1) {
                                    val chunked = items.chunked(gridColumns)
                                    items(
                                        items = chunked,
                                        key = { row -> row.joinToString("#") { keyExtractor(it) } },
                                        contentType = { "slab_row" }
                                    ) { rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)
                                        ) {
                                            for (item in rowItems) {
                                                Box(modifier = Modifier.weight(1f)) {
                                                    itemContent(item)
                                                }
                                            }
                                            if (rowItems.size < gridColumns) {
                                                repeat(gridColumns - rowItems.size) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    items(
                                        items = items,
                                        key = keyExtractor,
                                        contentType = { "entry_band" }
                                    ) { item ->
                                        itemContent(item)
                                    }
                                }

                                item(key = "dock_trailing_space", contentType = "spacer") {
                                    Spacer(modifier = Modifier.height(DockTrailingSpace))
                                }
                            }
                        }

                        // Floating progress indicator, sits just above the dock
                        activeProcess?.let { process ->
                            val pct = (process.progress * 100).toInt()
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .graphicsLayer {
                                        translationY = effectiveScrollBehavior.offsetPx
                                    }
                                    .navigationBarsPadding()
                                    .padding(bottom = 96.dp)
                                    .clickable(onClick = onProcessPillClick)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.s)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${process.title} ($pct%)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Dock slot (synchronized with the physics scroll behavior)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = effectiveScrollBehavior.offsetPx
                    }
            ) {
                dockContent()
            }
        }
    }
}
