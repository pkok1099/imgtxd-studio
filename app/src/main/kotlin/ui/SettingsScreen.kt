package com.onlasdan.studio.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.onlasdan.studio.R
import com.onlasdan.studio.ui.framework.ContextualDockItem
import com.onlasdan.studio.ui.framework.DockTrailingSpace
import com.onlasdan.studio.ui.framework.LembaranLineRow
import com.onlasdan.studio.ui.framework.LembaranSectionHeader
import com.onlasdan.studio.ui.framework.LembaranSwitch
import com.onlasdan.studio.ui.framework.ToolPageScaffold
import com.onlasdan.studio.ui.framework.dockInsetBottom
import com.onlasdan.studio.ui.settings.RuntimeSettingsSheet
import com.onlasdan.studio.ui.sheets.AboutBottomSheet
import com.onlasdan.studio.ui.theme.SemanticColors
import com.onlasdan.studio.ui.theme.Spacing
import android.app.Activity
import com.onlasdan.studio.util.AppLanguage
import com.onlasdan.studio.util.AppSettings
import com.onlasdan.studio.util.ThemeMode
import com.onlasdan.studio.util.WindowMode
import kotlinx.coroutines.launch

/**
 * Settings as Lembaran Naik line rows inside the rising sheet. The theme
 * selector writes to AppSettings/DataStore and the whole app recomposes with
 * the chosen sheet palette immediately.
 */
@Composable
fun SettingsScreen(
    dockItems: List<ContextualDockItem>,
    isShizukuActive: Boolean,
    onShizukuClick: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentWindowMode by AppSettings.getWindowModeFlow(context).collectAsState(initial = AppSettings.cachedWindowMode)
    val currentThemeMode by AppSettings.getThemeModeFlow(context).collectAsState(initial = AppSettings.cachedThemeMode)
    val currentDynamicColor by AppSettings.getDynamicColorFlow(context).collectAsState(initial = AppSettings.cachedDynamicColor)
    val currentLanguage by AppSettings.getAppLanguageFlow(context).collectAsState(initial = AppSettings.cachedAppLanguage)

    var showRuntimeSettingsSheet by remember { mutableStateOf(false) }
    var showAboutSheet by remember { mutableStateOf(false) }

    ToolPageScaffold(
        title = stringResource(R.string.settings_title),
        subtitle = stringResource(R.string.settings_subtitle),
        isShizukuActive = isShizukuActive,
        onShizukuClick = onShizukuClick,
        dockItems = dockItems,
        heroKicker = stringResource(R.string.lembaran_hero_settings),
        heroValue = stringResource(R.string.app_version_short),
        heroMeta = stringResource(R.string.settings_subtitle)
    ) { _ ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = 0.dp,
                bottom = dockInsetBottom()
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl)
        ) {
            item(key = "settings_shizuku_layer") {
                SettingsLayer(label = stringResource(R.string.shizuku_system_access_section)) {
                    LembaranLineRow(
                        title = stringResource(R.string.shizuku_access_status),
                        subtitle = if (isShizukuActive) {
                            stringResource(R.string.shizuku_full_access)
                        } else {
                            stringResource(R.string.shizuku_not_granted_desc)
                        },
                        onClick = onShizukuClick,
                        trailing = {
                            Text(
                                text = if (isShizukuActive) {
                                    stringResource(R.string.shizuku_connected)
                                } else {
                                    stringResource(R.string.shizuku_state_not_granted)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isShizukuActive) SemanticColors.Success else SemanticColors.Warning
                            )
                        }
                    )
                }
            }

            item(key = "settings_theme_layer") {
                SettingsLayer(label = stringResource(R.string.theme_mode_title)) {
                    ThemeMode.entries.forEach { mode ->
                        val isSelected = mode == currentThemeMode
                        LembaranLineRow(
                            title = stringResource(
                                if (mode == ThemeMode.LIGHT) R.string.theme_light else R.string.theme_dark
                            ),
                            onClick = {
                                coroutineScope.launch {
                                    AppSettings.setThemeMode(context, mode)
                                }
                            },
                            showDivider = true,
                            trailing = {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = {
                                        coroutineScope.launch {
                                            AppSettings.setThemeMode(context, mode)
                                        }
                                    },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = MaterialTheme.colorScheme.primary,
                                        unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        )
                    }
                    LembaranLineRow(
                        title = stringResource(R.string.theme_dynamic_color),
                        onClick = {
                            coroutineScope.launch {
                                AppSettings.setDynamicColor(context, !currentDynamicColor)
                            }
                        },
                        showDivider = false,
                        trailing = {
                            LembaranSwitch(
                                checked = currentDynamicColor,
                                onCheckedChange = { enabled ->
                                    coroutineScope.launch {
                                        AppSettings.setDynamicColor(context, enabled)
                                    }
                                }
                            )
                        }
                    )
                }
            }

            item(key = "settings_language_layer") {
                SettingsLayer(label = stringResource(R.string.language_section)) {
                    AppLanguage.entries.forEachIndexed { index, lang ->
                        val isSelected = (lang == currentLanguage)
                        val titleRes = when (lang) {
                            AppLanguage.SYSTEM -> R.string.language_system
                            AppLanguage.INDONESIAN -> R.string.language_indonesian
                            AppLanguage.ENGLISH -> R.string.language_english
                        }
                        val onSelect = {
                            if (lang != currentLanguage) {
                                coroutineScope.launch {
                                    AppSettings.setAppLanguage(context, lang)
                                    (context as? Activity)?.recreate()
                                }
                            }
                        }
                        LembaranLineRow(
                            title = stringResource(titleRes),
                            onClick = onSelect,
                            showDivider = index != AppLanguage.entries.lastIndex,
                            trailing = {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = onSelect,
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = MaterialTheme.colorScheme.primary,
                                        unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        )
                    }
                }
            }

            item(key = "settings_window_mode_layer") {
                SettingsLayer(label = stringResource(R.string.window_mode_section)) {
                    WindowMode.entries.forEachIndexed { index, mode ->
                        val isSelected = (mode == currentWindowMode)
                        LembaranLineRow(
                            title = stringResource(mode.titleRes),
                            subtitle = stringResource(mode.descriptionRes),
                            onClick = {
                                coroutineScope.launch {
                                    AppSettings.setWindowMode(context, mode)
                                }
                            },
                            showDivider = index != WindowMode.entries.lastIndex,
                            trailing = {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = {
                                        coroutineScope.launch {
                                            AppSettings.setWindowMode(context, mode)
                                        }
                                    },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = MaterialTheme.colorScheme.primary,
                                        unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        )
                    }
                }
            }

            item(key = "settings_runtime_layer") {
                SettingsLayer(label = stringResource(R.string.runtime_settings_section)) {
                    LembaranLineRow(
                        title = stringResource(R.string.runtime_process_mem_budget),
                        subtitle = stringResource(R.string.runtime_process_mem_budget_desc),
                        onClick = { showRuntimeSettingsSheet = true },
                        trailing = {
                            Text(
                                text = "›",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                }
            }

            item(key = "settings_about_layer") {
                SettingsLayer(label = stringResource(R.string.app_info_section)) {
                    LembaranLineRow(
                        title = stringResource(R.string.about_app_item_title),
                        subtitle = stringResource(R.string.about_app_item_desc),
                        onClick = { showAboutSheet = true },
                        trailing = {
                            Text(
                                text = "›",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                }
            }

            item(key = "settings_trailing_space") {
                Spacer(modifier = Modifier.height(DockTrailingSpace))
            }
        }
    }

    if (showRuntimeSettingsSheet) {
        RuntimeSettingsSheet(onDismissRequest = { showRuntimeSettingsSheet = false })
    }

    if (showAboutSheet) {
        AboutBottomSheet(onDismissRequest = { showAboutSheet = false })
    }
}

@Composable
private fun SettingsLayer(
    label: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        LembaranSectionHeader(label)
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}
