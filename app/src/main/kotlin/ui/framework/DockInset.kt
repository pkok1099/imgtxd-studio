package com.onlasdan.studio.ui.framework

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// The dock surface is 64dp tall with 12dp margins, plus 24dp at the top for
// the DockTopShape arch (the vermilion bulges up at the corners). Content
// clears it plus a 24dp trailing spacer so the last row is fully visible
// at rest.
val DockInset = 144.dp
val DockTrailingSpace = 24.dp

@Composable
fun dockInsetBottom(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + DockInset
