package com.onlasdan.studio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onlasdan.studio.txd.TextureImportOptions
import com.onlasdan.studio.txd.TxdEntry
import com.onlasdan.studio.ui.theme.ImgToolTheme
import com.onlasdan.studio.ui.theme.Spacing
import java.io.File

@Composable
fun TxdViewerDialog(
    txdName: String,
    textures: List<TxdEntry>,
    isLoading: Boolean,
    statusMessage: String? = null,
    errorMessage: String? = null,
    onDismissRequest: () -> Unit,
    onExportSingle: (entry: TxdEntry, destDir: File) -> Unit,
    onExportAll: (destDir: File) -> Unit,
    onReplaceTexture: (entry: TxdEntry, imagePath: String, isShizuku: Boolean, options: TextureImportOptions) -> Unit,
    onAutoReplace: (matches: List<Pair<TxdEntry, String>>, isShizuku: Boolean, options: TextureImportOptions) -> Unit,
    onClearMessages: (() -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ImgToolTheme {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(Spacing.s),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                TxdEditorScreen(
                    txdName = txdName,
                    textures = textures,
                    isLoading = isLoading,
                    statusMessage = statusMessage,
                    errorMessage = errorMessage,
                    onClose = onDismissRequest,
                    onExportSingle = onExportSingle,
                    onExportAll = onExportAll,
                    onReplaceTexture = onReplaceTexture,
                    onAutoReplace = onAutoReplace,
                    onClearMessages = onClearMessages
                )
            }
        }
    }
}
