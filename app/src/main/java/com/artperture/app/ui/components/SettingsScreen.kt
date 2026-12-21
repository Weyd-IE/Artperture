package com.artperture.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.artperture.app.BuildConfig
import com.artperture.app.io.GalleryAppOption
import com.artperture.app.io.GalleryAppPreference
import com.artperture.app.ui.theme.ArtpertureColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    safFolderName: String?,
    onBack: () -> Unit,
    onPickSafFolder: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val context = LocalContext.current
    val installedApps = remember(context) {
        GalleryAppPreference.queryInstalledGalleryApps(context)
    }
    var selectedPackage by remember {
        mutableStateOf(GalleryAppPreference.getSelectedPackage(context))
    }
    var showGalleryDialog by remember { mutableStateOf(false) }

    val selectedGalleryLabel = remember(selectedPackage, installedApps) {
        GalleryAppPreference.getDisplayName(selectedPackage, installedApps)
    }

    Scaffold(
        containerColor = ArtpertureColors.CanvasBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ArtpertureColors.SurfaceDark,
                    titleContentColor = ArtpertureColors.TextPrimary,
                    navigationIconContentColor = ArtpertureColors.TextPrimary,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                title = {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsSection(title = "Photo Picker") {
                SettingsRow(
                    icon = Icons.Default.PhotoLibrary,
                    title = "Gallery App",
                    subtitle = selectedGalleryLabel,
                    onClick = { showGalleryDialog = true },
                )
            }

            SettingsSection(title = "Storage") {
                SettingsRow(
                    icon = Icons.Default.FolderOpen,
                    title = "Export Folder",
                    subtitle = safFolderName ?: "Not set — tap to choose",
                    onClick = onPickSafFolder,
                )
            }

            SettingsSection(title = "App") {
                SettingsRow(
                    icon = Icons.Default.Info,
                    title = "About Artperture",
                    subtitle = "Version ${BuildConfig.VERSION_NAME}",
                    onClick = onOpenAbout,
                )
            }
        }
    }

    if (showGalleryDialog) {
        GalleryPickerDialog(
            selectedPackage = selectedPackage,
            installedApps = installedApps,
            onSelect = { pkg ->
                GalleryAppPreference.setSelectedPackage(context, pkg)
                selectedPackage = pkg
                showGalleryDialog = false
            },
            onDismiss = { showGalleryDialog = false },
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = ArtpertureColors.AccentAmber,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Surface(
            color = ArtpertureColors.SurfaceDark,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ArtpertureColors.AccentAmber,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = ArtpertureColors.TextPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ArtpertureColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = ArtpertureColors.TextSecondary,
        )
    }
}

@Composable
private fun GalleryPickerDialog(
    selectedPackage: String?,
    installedApps: List<GalleryAppOption>,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ArtpertureColors.SurfaceDark,
        title = { Text("Choose Gallery App", color = ArtpertureColors.TextPrimary) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
            ) {
                item {
                    GalleryOptionRow(
                        label = "System Default",
                        detail = "Use Android's default photo picker",
                        selected = selectedPackage == null,
                        onClick = { onSelect(null) },
                    )
                }
                item {
                    GalleryOptionRow(
                        label = "Always Ask",
                        detail = "Show app chooser every time",
                        selected = selectedPackage == GalleryAppPreference.ALWAYS_ASK_SENTINEL,
                        onClick = { onSelect(GalleryAppPreference.ALWAYS_ASK_SENTINEL) },
                    )
                }
                if (installedApps.isNotEmpty()) {
                    item {
                        HorizontalDivider(
                            color = ArtpertureColors.BorderSubtle,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    }
                    items(installedApps, key = { it.packageName }) { app ->
                        GalleryOptionRow(
                            label = app.label,
                            detail = app.packageName,
                            selected = selectedPackage == app.packageName,
                            onClick = { onSelect(app.packageName) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun GalleryOptionRow(
    label: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = ArtpertureColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = ArtpertureColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
