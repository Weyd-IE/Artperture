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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.artperture.app.BuildConfig
import com.artperture.app.io.AppUpdateInfo
import com.artperture.app.ui.theme.ArtpertureColors

private const val GITHUB_REPO_URL = "https://github.com/Weyd-IE/Artperture"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    availableUpdate: AppUpdateInfo?,
    snackbarMessage: String?,
    onBack: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onSnackbarShown: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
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
                        text = "About",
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
            Surface(
                color = ArtpertureColors.SurfaceDark,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = ArtpertureColors.AccentAmber,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Artperture",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ArtpertureColors.TextPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Offline Computational Art Studio",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ArtpertureColors.AccentAmber,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArtpertureColors.TextSecondary,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "GPU-accelerated computational art, stylized photo filters, and selective masking powered by OpenGL ES 3.0 and on-device segmentation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ArtpertureColors.TextSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Surface(
                color = ArtpertureColors.SurfaceDark,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    AboutActionRow(
                        icon = Icons.Default.SystemUpdate,
                        title = if (availableUpdate != null) {
                            "Update ${availableUpdate.versionTag} available"
                        } else {
                            "Check for Updates"
                        },
                        subtitle = if (availableUpdate != null) {
                            "Tap to open release download"
                        } else {
                            "Check GitHub Releases for a newer version"
                        },
                        trailingExternal = availableUpdate != null,
                        onClick = {
                            if (availableUpdate != null) {
                                onOpenUrl(availableUpdate.downloadUrl)
                            } else {
                                onCheckForUpdates()
                            }
                        },
                    )
                    HorizontalDivider(color = ArtpertureColors.BorderSubtle)
                    AboutActionRow(
                        icon = Icons.Default.Code,
                        title = "Source Code",
                        subtitle = "github.com/Weyd-IE/Artperture",
                        trailingExternal = true,
                        onClick = { onOpenUrl(GITHUB_REPO_URL) },
                    )
                    HorizontalDivider(color = ArtpertureColors.BorderSubtle)
                    AboutInfoRow(
                        icon = Icons.Default.Lock,
                        title = "Privacy",
                        subtitle = "100% offline processing. Your photos never leave your device.",
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingExternal: Boolean,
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
            )
        }
        if (trailingExternal) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = ArtpertureColors.TextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun AboutInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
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
            )
        }
    }
}
