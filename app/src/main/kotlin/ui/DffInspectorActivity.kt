package com.onlasdan.studio.ui

import com.onlasdan.studio.Constants

import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.onlasdan.studio.R
import com.onlasdan.studio.core.NativeCore
import com.onlasdan.studio.util.ShizukuManager
import com.onlasdan.studio.ui.framework.ContextualDockItem
import com.onlasdan.studio.ui.framework.DockTrailingSpace
import com.onlasdan.studio.ui.framework.ToolPageScaffold
import com.onlasdan.studio.ui.framework.dockInsetBottom
import com.onlasdan.studio.ui.components.BusySheet
import com.onlasdan.studio.ui.components.BlockDivider
import com.onlasdan.studio.ui.components.InputSheet
import com.onlasdan.studio.ui.components.SectionLabel
import com.onlasdan.studio.ui.theme.ImgToolTheme
import com.onlasdan.studio.ui.theme.Spacing
import com.onlasdan.studio.ui.view3d.Dff3dMesh
import com.onlasdan.studio.ui.view3d.Dff3dViewport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * DFF inspector: RenderWare structure report (engine: Rust) plus per-texture
 * rename inside the DFF (F4 parity), with a pristine .dff.bak kept next to
 * the file. When the DFF came from a protected folder, it is staged locally
 * first and can be applied back from the top bar.
 */
class DffInspectorActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.onlasdan.studio.util.LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Android 16 (targetSdk 36) memaksa edge-to-edge tanpa opt-out;
        // panggil eksplisit agar tampilan system bar konsisten di API 31+.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra(EXTRA_FILE_PATH)
        val isShizuku = intent.getBooleanExtra(EXTRA_IS_SHIZUKU, false)
        setContent {
            ImgToolTheme {
                DffInspectorScreen(
                    sourcePath = path,
                    isShizuku = isShizuku,
                    onBack = { finish() }
                )
            }
        }
    }

    companion object {
        const val EXTRA_FILE_PATH = Constants.IntentExtra.DFF_FILE_PATH
        const val EXTRA_IS_SHIZUKU = Constants.IntentExtra.DFF_IS_SHIZUKU
    }
}

@Composable
private fun DffInspectorScreen(sourcePath: String?, isShizuku: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var localPath by remember { mutableStateOf<String?>(null) }
    var originalPath by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<String?>(null) }
    var textures by remember { mutableStateOf<List<String>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyText by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableStateOf(0) }
    var mesh3d by remember { mutableStateOf<Dff3dMesh?>(null) }
    var is3dViewMode by remember { mutableStateOf(true) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

    // Stage protected files locally (same pattern as the texdb browser).
    LaunchedEffect(sourcePath) {
        if (sourcePath == null) {
            error = context.getString(R.string.dff_file_not_provided)
            return@LaunchedEffect
        }
        val src = File(sourcePath)
        if (!isShizuku && src.canRead()) {
            localPath = sourcePath
            return@LaunchedEffect
        }
        busyText = context.getString(R.string.dff_copying_busy)
        val dest = File(context.cacheDir, "dff_stage/${src.name}")
        dest.parentFile?.mkdirs()
        val (code, _) = withContext(Dispatchers.IO) {
            ShizukuManager.exec("cp ${ShizukuManager.shellQuote(sourcePath)} ${ShizukuManager.shellQuote(dest.absolutePath)}")
        }
        busyText = null
        if (code == 0) {
            localPath = dest.absolutePath
            originalPath = sourcePath
        } else {
            error = context.getString(R.string.dff_shizuku_copy_failed, code)
        }
    }

    LaunchedEffect(localPath, tick) {
        val path = localPath ?: return@LaunchedEffect
        val result = withContext(Dispatchers.IO) { NativeCore.dffInspect(path) }
        when {
            result == null -> error = context.getString(R.string.dff_rust_unavailable)
            result.startsWith("OK") -> {
                val text = result.removePrefix("OK\n")
                report = text
                textures = text.lineSequence()
                    .map { it.trim() }
                    .filter { it.startsWith("- ") }
                    .map { it.removePrefix("- ") }
                    .distinct()
                    .toList()
                error = null
            }
            else -> error = result.removePrefix("ERROR ")
        }

        // Extract 3D Mesh in background
        withContext(Dispatchers.IO) {
            val meshBytes = NativeCore.dffExtractMesh(path)
            if (meshBytes != null) {
                mesh3d = Dff3dMesh.fromBytes(meshBytes)
            }
        }
    }

    fun applyToOriginal() {
        val from = localPath ?: return
        val to = originalPath ?: return
        busyText = context.getString(R.string.datalines_applying_busy)
        scope.launch {
            val (code, _) = withContext(Dispatchers.IO) {
                ShizukuManager.exec("cp ${ShizukuManager.shellQuote(from)} ${ShizukuManager.shellQuote(to)}")
            }
            busyText = null
            if (code == 0) toast(context.getString(R.string.dff_applied_success))
            else toast(context.getString(R.string.datalines_apply_failed, code))
        }
    }

    ToolPageScaffold(
        title = stringResource(R.string.dff_inspector_title),
        subtitle = sourcePath?.let { File(it).name } ?: stringResource(R.string.dff_structure_report),
        isShizukuActive = ShizukuManager.isShizukuAvailable() && ShizukuManager.hasPermission(),
        onShizukuClick = {
            if (!ShizukuManager.isShizukuAvailable()) {
                toast(context.getString(R.string.shizuku_not_detected_short))
            } else if (!ShizukuManager.hasPermission()) {
                ShizukuManager.requestPermission()
            }
        },
        dockItems = listOf(
            ContextualDockItem(
                id = "home",
                icon = Icons.Outlined.Home,
                contentDescription = stringResource(R.string.home),
                onClick = onBack
            ),
            ContextualDockItem(
                id = "mode",
                icon = if (is3dViewMode) Icons.Outlined.Info else Icons.Outlined.ViewInAr,
                contentDescription = if (is3dViewMode) stringResource(R.string.dff_dock_info_textures) else stringResource(R.string.dff_dock_viewport),
                onClick = { is3dViewMode = !is3dViewMode }
            ),
            ContextualDockItem(
                id = "apply",
                icon = Icons.Outlined.Save,
                contentDescription = stringResource(R.string.datalines_apply_original_desc),
                isEnabled = originalPath != null,
                onClick = { applyToOriginal() }
            )
        )
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (is3dViewMode) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(
                        start = Spacing.l,
                        end = Spacing.l,
                        top = Spacing.l,
                        bottom = dockInsetBottom()
                    )
                ) {
                    when {
                        mesh3d != null -> Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Dff3dViewport(
                                mesh = mesh3d,
                                modifier = Modifier.fillMaxSize().padding(Spacing.xs)
                            )
                        }
                        error != null -> InspectorMessageCard(
                            stringResource(R.string.dff_mesh_unavailable, error!!)
                        )
                        else -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = Spacing.l, end = Spacing.l, top = Spacing.l, bottom = dockInsetBottom() + DockTrailingSpace),
                    verticalArrangement = Arrangement.spacedBy(Spacing.l)
                ) {
                    when {
                        error != null -> InspectorMessageCard(
                            stringResource(R.string.dff_cannot_inspect, error!!)
                        )
                        report == null -> Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        }
                        else -> {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = report!!.substringBefore("Tekstur dirujuk"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(Spacing.l)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                                SectionLabel(
                                    stringResource(R.string.dff_referenced_textures, textures.size)
                                )
                                textures.forEach { name ->
                                    TextureRow(name = name, onClick = { renameTarget = name })
                                }
                            }
                            BlockDivider()
                            Text(
                                text = stringResource(R.string.dff_renaming_backup_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (busyText != null) {
        BusySheet(busyText!!)
    }

    renameTarget?.let { old ->
        InputSheet(
            title = stringResource(R.string.dff_rename_title),
            label = stringResource(R.string.dff_rename_label, old),
            initial = old,
            onDismissRequest = { renameTarget = null },
            onConfirm = { newName ->
                val path = localPath
                renameTarget = null
                if (newName != old && path != null) {
                    busyText = context.getString(R.string.dff_renaming_busy)
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            NativeCore.dffRenameTexture(path, old, newName)
                        }
                        busyText = null
                        when {
                            result == null -> toast(context.getString(R.string.dff_rust_unavailable))
                            result.startsWith("OK") -> {
                                toast(context.getString(R.string.dff_renamed_success, old, newName))
                                tick++
                            }
                            else -> toast(context.getString(R.string.dff_renamed_failed, result.removePrefix("ERROR ")))
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun TextureRow(name: String, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.dff_rename_title),
                onClick = onClick
            )
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m)
        )
    }
}

@Composable
private fun InspectorMessageCard(text: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(Spacing.l)
        )
    }
}
