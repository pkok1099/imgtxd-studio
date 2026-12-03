package com.onlasdan.studio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.onlasdan.studio.ui.theme.AppRadius
import com.onlasdan.studio.ui.theme.Spacing

/**
 * Floating bottom sheet used by every popup in the app. The surface is a
 * 20dp panel with a hairline border and a short drag rule; content padding
 * leaves legroom for the nested card radius.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    stackDepth: Int = 0,
    content: @Composable ColumnScope.() -> Unit
) {
    val scaleFactor = (1f - (stackDepth.coerceAtLeast(0) * 0.045f)).coerceIn(0.85f, 1f)
    val verticalShiftDp = (stackDepth.coerceAtLeast(0) * 8).dp

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f)
    ) {
        val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.85f

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.m)
                .padding(bottom = Spacing.m + verticalShiftDp)
                .navigationBarsPadding()
                .imePadding()
                .heightIn(max = maxHeight)
                .graphicsLayer {
                    scaleX = scaleFactor
                    scaleY = scaleFactor
                },
            shape = RoundedCornerShape(AppRadius.sheet),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.l, vertical = Spacing.m)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.xxs, bottom = Spacing.m),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(32.dp)
                            .height(2.dp)
                            .background(
                                color = MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(AppRadius.slice)
                            )
                    )
                }

                content()
            }
        }
    }
}
