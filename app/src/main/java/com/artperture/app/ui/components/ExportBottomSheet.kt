package com.artperture.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.artperture.app.model.ExportProgress
import com.artperture.app.model.JpegQuality
import com.artperture.app.ui.theme.ArtpertureColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportBottomSheet(
    safFolderName: String?,
    selectedQuality: JpegQuality,
    exportProgress: ExportProgress,
    originalWidth: Int,
    originalHeight: Int,
    onSelectQuality: (JpegQuality) -> Unit,
    onPickFolder: () -> Unit,
    onExportClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isBusy = exportProgress is ExportProgress.Preparing ||
        exportProgress is ExportProgress.Rendering ||
        exportProgress is ExportProgress.WritingExif ||
        exportProgress is ExportProgress.SavingToSaf
    val needsRepick = (exportProgress as? ExportProgress.Error)?.needsFolderRepick == true
    val sheetState = rememberModalBottomSheetState(confirmValueChange = { !isBusy })

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        containerColor = ArtpertureColors.SurfaceDark,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text(
                text = "Export Full Resolution",
                style = MaterialTheme.typography.titleMedium,
                color = ArtpertureColors.TextPrimary,
            )
            if (originalWidth > 0 && originalHeight > 0) {
                val longEdge = maxOf(originalWidth, originalHeight).coerceAtLeast(1)
                val scale = (4096f / longEdge.toFloat()).coerceAtMost(1f)
                val targetW = (originalWidth * scale).roundToInt().coerceAtLeast(1)
                val targetH = (originalHeight * scale).roundToInt().coerceAtLeast(1)
                Text(
                    text = "Target: ${targetW}×${targetH} JPEG (EXIF kept, GPS stripped)",
                    style = MaterialTheme.typography.bodySmall,
                    color = ArtpertureColors.TextSecondary,
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Destination Folder",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArtpertureColors.TextSecondary,
                    )
                    Text(
                        text = safFolderName ?: "Not selected (tap Choose)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (safFolderName != null) {
                            ArtpertureColors.TextPrimary
                        } else {
                            ArtpertureColors.AccentAmber
                        },
                    )
                }
                OutlinedButton(
                    onClick = onPickFolder,
                    enabled = !isBusy,
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (safFolderName != null) "Change" else "Choose")
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = "JPEG Quality",
                style = MaterialTheme.typography.labelMedium,
                color = ArtpertureColors.TextSecondary,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JpegQuality.entries.forEach { q ->
                    FilterChip(
                        selected = selectedQuality == q,
                        onClick = { if (!isBusy) onSelectQuality(q) },
                        label = { Text(q.label) },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            when (exportProgress) {
                ExportProgress.Preparing -> {
                    Text("Decoding full-res photo…", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is ExportProgress.Rendering -> {
                    Text(
                        "Rendering tile ${exportProgress.tileIndex} / ${exportProgress.totalTiles}…",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { exportProgress.tileIndex.toFloat() / exportProgress.totalTiles.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                ExportProgress.WritingExif -> {
                    Text("Preserving EXIF metadata…", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                ExportProgress.SavingToSaf -> {
                    Text("Writing JPEG to SD card / SAF folder…", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is ExportProgress.Error -> {
                    Text(
                        text = exportProgress.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = ArtpertureColors.AccentCrimson,
                    )
                }
                else -> Unit
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    if (safFolderName == null || needsRepick) {
                        onPickFolder()
                    } else {
                        onExportClick()
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (safFolderName == null || needsRepick) "Select SD / Output Folder" else "Render & Export JPEG"
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
