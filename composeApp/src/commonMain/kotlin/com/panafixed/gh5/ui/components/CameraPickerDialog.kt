package com.panafixed.gh5.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.panafixed.gh5.protocol.SavedCameraProfile
import com.panafixed.gh5.ui.theme.LocalStrings

@Composable
fun CameraPickerDialog(
    cameras: List<SavedCameraProfile>,
    activeCameraId: String?,
    onSelectCamera: (SavedCameraProfile) -> Unit,
    onRenameCamera: (cameraId: String, newNickname: String) -> Unit,
    onDeleteCamera: (cameraId: String) -> Unit,
    onAddCamera: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var renamingCamera by remember { mutableStateOf<SavedCameraProfile?>(null) }

    renamingCamera?.let { target ->
        var draftName by remember(target.id) { mutableStateOf(target.displayName) }
        TeslaDialog(
            title = s.renameCamera,
            onDismiss = { renamingCamera = null },
            footer = {
                OutlinedButton(
                    onClick = { renamingCamera = null },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.cancel)
                }
                Button(
                    onClick = {
                        if (draftName.isNotBlank()) {
                            onRenameCamera(target.id, draftName.trim())
                        }
                        renamingCamera = null
                    },
                    enabled = draftName.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.save)
                }
            }
        ) {
            OutlinedTextField(
                value = draftName,
                onValueChange = { draftName = it },
                label = { Text(s.cameraNickname) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        return
    }

    TeslaDialog(
        title = s.savedCamerasTitle,
        onDismiss = onDismiss,
        footer = {
            Button(
                onClick = onAddCamera,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  ${s.addCamera}")
            }
        }
    ) {
        if (cameras.isEmpty()) {
            Text(
                text = s.noSavedCameras,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cameras.forEach { cam ->
                    val isActive = cam.id == activeCameraId
                    Surface(
                        color = if (isActive) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectCamera(cam)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isActive) Icons.Outlined.CheckCircle else Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cam.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val sub = listOf(cam.modelName, cam.ssid.ifBlank { cam.lastIp })
                                    .filter { it.isNotBlank() }
                                    .distinct()
                                    .joinToString(" · ")
                                if (sub.isNotEmpty()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { renamingCamera = cam },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = s.renameCamera,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteCamera(cam.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = "Remove",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
