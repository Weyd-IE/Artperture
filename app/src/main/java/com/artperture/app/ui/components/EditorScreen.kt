package com.artperture.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artperture.app.model.JpegQuality
import com.artperture.app.ui.EditorUiState
import com.artperture.app.ui.theme.ArtpertureColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    state: EditorUiState,
    workspaceCallbacks: WorkspaceCallbacks,
    onPickPhoto: () -> Unit,
    onPickSafFolder: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExportSheet: () -> Unit,
    onDismissExportSheet: () -> Unit,
    onSelectExportQuality: (JpegQuality) -> Unit,
    onStartExport: () -> Unit,
    onComparingChanged: (Boolean) -> Unit,
    onToggleHandles: () -> Unit,
    onAddSwirlAnchor: (Float, Float) -> Unit,
    onMoveSwirlAnchor: (Int, Float, Float) -> Unit,
    onRemoveSwirlAnchor: (Int) -> Unit,
    onMoveFocalPoint: (Float, Float) -> Unit,
    onSelectClothPoint: (Int) -> Unit,
    onAddClothPoint: (Float, Float) -> Unit,
    onMoveClothPoint: (Int, Boolean, Float, Float) -> Unit,
    onRemoveClothPoint: (Int) -> Unit,
    onBeginMaskStroke: () -> Unit,
    onPaintMaskSegment: (Float, Float, Float, Float) -> Unit,
    onAddPolygonPoint: (Float, Float) -> Unit,
    onApplyPolygon: () -> Unit,
    canvasExtraCallbacks: CanvasExtraCallbacks,
    onConfirmReplaceShare: () -> Unit,
    onDismissReplaceShare: () -> Unit,
    onDownloadUpdate: (String) -> Unit,
    onDismissUpdate: () -> Unit,
    onSnackbarShown: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onSnackbarShown()
    }

    Scaffold(
        containerColor = ArtpertureColors.CanvasBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ArtpertureColors.SurfaceDark,
                    titleContentColor = ArtpertureColors.TextPrimary,
                ),
                title = {
                    Column {
                        Text(
                            text = "Artperture",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (state.displayName.isNotEmpty()) {
                            Text(
                                text = state.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = ArtpertureColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onPickPhoto) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = "Open photo",
                        )
                    }
                    TextButton(onClick = onPickSafFolder) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "Select output folder",
                            tint = ArtpertureColors.TextSecondary,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = state.safFolderName ?: "Folder",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (state.safFolderName != null) {
                                ArtpertureColors.TextPrimary
                            } else {
                                ArtpertureColors.AccentAmber
                            },
                        )
                    }
                    if (state.previewBitmap != null) {
                        FilledTonalButton(
                            onClick = onOpenExportSheet,
                            modifier = Modifier.padding(end = 4.dp),
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Export")
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            state.availableUpdate?.let { update ->
                Surface(
                    color = ArtpertureColors.AccentAmber.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = ArtpertureColors.AccentAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Update ${update.versionTag} available",
                            style = MaterialTheme.typography.labelMedium,
                            color = ArtpertureColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onDownloadUpdate(update.downloadUrl) }) {
                            Text("Download", color = ArtpertureColors.AccentAmber)
                        }
                        TextButton(onClick = onDismissUpdate) {
                            Text("Later", color = ArtpertureColors.TextSecondary)
                        }
                    }
                }
            }

            if (state.previewBitmap == null && !state.isLoadingImage) {
                EmptyPhotoView(
                    onPickPhoto = onPickPhoto,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    PreviewCanvasView(
                        bitmap = state.previewBitmap,
                        secondaryBitmap = state.shatterBackdropBitmap,
                        maskData = state.maskData,
                        overlayMaskData = state.overlayMaskData,
                        layerMapData = state.layerMapData,
                        appliedStages = state.appliedStages,
                        effects = state.effects,
                        selectedClothPointIndex = state.selectedClothPointIndex,
                        maskTool = state.maskTool,
                        maskAddMode = state.maskAddMode,
                        brushSize = state.brushSize,
                        overlayColor = state.maskConfig.overlayColor,
                        showMaskOverlay = state.showMaskOverlay,
                        polygonPoints = state.polygonPoints,
                        isComparingOriginal = state.isComparingOriginal,
                        showHandles = state.showHandles,
                        onComparingChanged = onComparingChanged,
                        onToggleHandles = onToggleHandles,
                        onAddSwirlAnchor = onAddSwirlAnchor,
                        onMoveSwirlAnchor = onMoveSwirlAnchor,
                        onRemoveSwirlAnchor = onRemoveSwirlAnchor,
                        onMoveFocalPoint = onMoveFocalPoint,
                        onSelectClothPoint = onSelectClothPoint,
                        onAddClothPoint = onAddClothPoint,
                        onMoveClothPoint = onMoveClothPoint,
                        onRemoveClothPoint = onRemoveClothPoint,
                        onBeginMaskStroke = onBeginMaskStroke,
                        onPaintMaskSegment = onPaintMaskSegment,
                        onAddPolygonPoint = onAddPolygonPoint,
                        onApplyPolygon = onApplyPolygon,
                        extraCallbacks = canvasExtraCallbacks,
                    )
                    if (state.isLoadingImage) {
                        CircularProgressIndicator(color = ArtpertureColors.AccentAmber)
                    }
                }

                EditorWorkspacePanel(
                    state = state,
                    callbacks = workspaceCallbacks,
                )
            }
        }
    }

    if (state.exportSheetVisible) {
        ExportBottomSheet(
            safFolderName = state.safFolderName,
            selectedQuality = state.exportQuality,
            exportProgress = state.exportProgress,
            originalWidth = state.originalWidth,
            originalHeight = state.originalHeight,
            onSelectQuality = onSelectExportQuality,
            onPickFolder = onPickSafFolder,
            onExportClick = onStartExport,
            onDismiss = onDismissExportSheet,
        )
    }

    if (state.pendingIncomingShareUri != null) {
        AlertDialog(
            onDismissRequest = onDismissReplaceShare,
            title = { Text("Replace current photo?") },
            text = { Text("You have unsaved edits on the current photo. Load the newly shared photo instead?") },
            confirmButton = {
                TextButton(onClick = onConfirmReplaceShare) {
                    Text("Replace")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissReplaceShare) {
                    Text("Keep Current")
                }
            },
        )
    }
}

@Composable
private fun EmptyPhotoView(
    onPickPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Offline Computational Art Studio",
            style = MaterialTheme.typography.headlineSmall,
            color = ArtpertureColors.TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Open any photo from your device or SD card, or share an image into Artperture.",
            style = MaterialTheme.typography.bodyMedium,
            color = ArtpertureColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onPickPhoto) {
            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Open Photo")
        }
    }
}
