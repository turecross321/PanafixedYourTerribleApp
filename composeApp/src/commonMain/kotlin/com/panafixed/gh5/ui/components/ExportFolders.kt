package com.panafixed.gh5.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.panafixed.gh5.protocol.exportFolders
import com.panafixed.gh5.protocol.openExportFolder
import com.panafixed.gh5.ui.theme.LocalStrings

@Composable
internal fun ExportFolders(
    modifier: Modifier = Modifier,
    trigger: (@Composable (open: () -> Unit) -> Unit)? = null
) {
    val paths = remember { exportFolders() }
    if (paths.isEmpty()) return
    val s = LocalStrings.current
    var show by remember { mutableStateOf(false) }
    if (trigger != null) {
        trigger { show = true }
    } else TextButton(onClick = { show = true }, modifier = modifier.heightIn(min = 48.dp)) {
        Icon(Icons.Outlined.FolderOpen, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(s.home.folders)
    }
    if (show) {
        var unavailable by remember { mutableStateOf(false) }
        TeslaDialog(title = s.home.folders, onDismiss = { show = false }, footer = {
            TextButton(onClick = { show = false }) { Text(s.cancel) }
        }) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val titles = listOf(s.home.originals, s.home.copies, "RAW")
                paths.forEachIndexed { index, path ->
                    Surface(onClick = {
                        unavailable = !openExportFolder(path)
                        if (!unavailable) show = false
                    }, color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text(titles[index], style = MaterialTheme.typography.titleMedium)
                            Text(path, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (unavailable) Text(s.home.missing, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
