package com.onlasdan.studio.ui.framework

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.onlasdan.studio.R

/**
 * The shared page frame for single-purpose tool pages: the Lembaran Naik field
 * header, a white hero over the vermilion field, then the sheet that carries
 * the page content. Every action still lives in the dock on the field.
 */
@Composable
fun ToolPageScaffold(
    title: String,
    subtitle: String,
    isShizukuActive: Boolean,
    onShizukuClick: () -> Unit,
    dockItems: List<ContextualDockItem>,
    scrollBehavior: PhysicsDockScrollBehavior? = null,
    heroKicker: String = title,
    heroValue: String? = null,
    heroMeta: String = subtitle,
    content: @Composable (PaddingValues) -> Unit
) {
    val density = LocalDensity.current
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val effectiveScrollBehavior = scrollBehavior ?: rememberPhysicsDockScrollBehavior(
        maxOffsetPx = with(density) { (navBarPadding + DockInset).toPx() }
    )

    val isIncoming = LocalSlotSheetRole.current == SlotSheetRole.INCOMING

    Scaffold(
        modifier = Modifier.nestedScroll(effectiveScrollBehavior.nestedScrollConnection),
        containerColor = if (isIncoming) Color.Transparent else MaterialTheme.colorScheme.primary
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (heroValue != null) {
                    FieldHero(
                        kicker = heroKicker,
                        value = heroValue,
                        meta = heroMeta,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primary)
                            .statusBarsPadding()
                    )
                } else {
                    LembaranCompactFieldTitle(
                        title = title,
                        meta = subtitle,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primary)
                            .statusBarsPadding()
                    )
                }

                LembaranSheet(modifier = Modifier.weight(1f)) {
                    content(PaddingValues())
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = effectiveScrollBehavior.offsetPx
                    }
            ) {
                ContextualPillDock(items = dockItems)
            }
        }
    }
}
