package com.artperture.app

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.ui.EditorViewModel
import com.artperture.app.ui.components.EditorScreen
import com.artperture.app.ui.components.WorkspaceCallbacks
import com.artperture.app.ui.theme.ArtpertureTheme

class MainActivity : ComponentActivity() {
    private val viewModel: EditorViewModel by viewModels()

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.loadImage(uri, fromShareIntent = false)
        }
    }

    private val safFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onSafFolderPicked(uri)
        }
    }

    private val customLutLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onCustomLutPicked(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            handleShareIntent(intent)
        }

        setContent {
            ArtpertureTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val workspaceCallbacks = remember(viewModel) {
                    WorkspaceCallbacks(
                        onSelectTab = viewModel::selectTab,
                        onToggleExpanded = viewModel::togglePanelExpanded,
                        onSelectCategory = viewModel::selectStyleCategory,
                        onSelectStyle = viewModel::selectStyle,
                        onSelectPreset = viewModel::selectPreset,
                        onResetStyle = viewModel::resetActiveStyle,
                        onResetColor = viewModel::resetColorAdjustments,
                        onSavePreset = viewModel::saveCurrentAsPreset,
                        onDeleteUserPreset = viewModel::deleteUserPreset,
                        onPickCustomLut = { customLutLauncher.launch(arrayOf("*/*")) },
                        onRandomizeSwirlSeed = viewModel::randomizeSwirlSeed,
                        onRandomizeShatterSeed = viewModel::randomizeShatteredSeed,
                        onUpdateSwirl = { radius, twist, count, seed, opacity ->
                            viewModel.updateSwirlParams(radius, twist, count, seed, opacity)
                        },
                        onUpdateConstructivism = { mode, scale, angle, beams, grain, opacity ->
                            viewModel.updateConstructivismParams(
                                colorMode = mode,
                                shapeScale = scale,
                                diagonalAngleDeg = angle,
                                beamIntensity = beams,
                                posterGrain = grain,
                                opacity = opacity,
                            )
                        },
                        onUpdateKuwahara = { radius, ecc, sharp, swirl, tex, opacity ->
                            viewModel.updateKuwaharaParams(radius, ecc, sharp, swirl, tex, opacity)
                        },
                        onUpdatePaperCut3D = { pal, frm, layers, smooth, shadow, spacing, simp, angle, grain, opacity ->
                            viewModel.updatePaperCut3DParams(
                                palette = pal,
                                frame = frm,
                                layerCount = layers,
                                smoothness = smooth,
                                shadowDepth = shadow,
                                layerSpacing = spacing,
                                edgeSimplification = simp,
                                lightAngleDeg = angle,
                                paperGrain = grain,
                                opacity = opacity,
                            )
                        },
                        onTogglePaperLayerVisibility = viewModel::togglePaperLayerVisibility,
                        onMovePaperLayer = viewModel::movePaperLayer,
                        onUpdatePaperLayerDepth = viewModel::updatePaperLayerDepth,
                        onUpdateCubism = { pal, size, shift, jitter, ink, opacity ->
                            viewModel.updateCubismParams(pal, size, shift, jitter, ink, opacity)
                        },
                        onUpdateFauvism = { brush, simp, contour, canvas, wild, hue, opacity ->
                            viewModel.updateFauvismParams(brush, simp, contour, canvas, wild, hue, opacity)
                        },
                        onUpdatePointillism = { dot, density, sep, tooth, opacity ->
                            viewModel.updatePointillismParams(dot, density, sep, tooth, opacity)
                        },
                        onUpdateShatteredGlass = { mode, density, shift, crack, varAmt, depth, opacity ->
                            viewModel.updateShatteredGlassParams(
                                mode = mode,
                                shardDensity = density,
                                shiftStrength = shift,
                                crackHighlight = crack,
                                fragmentVariation = varAmt,
                                depthRefraction = depth,
                                opacity = opacity,
                            )
                        },
                        onUpdateStainedGlass = { cell, grout, lum, jitter, opacity ->
                            viewModel.updateStainedGlassParams(cell, grout, lum, jitter, opacity)
                        },
                        onUpdateLutGrade = { lutId, clearCustom, intensity, opacity ->
                            viewModel.updateLutGradeParams(lutId, clearCustom, intensity, opacity)
                        },
                        onToggleStackedLut = viewModel::toggleStackedLut,
                        onUpdateMask = viewModel::updateMaskConfig,
                        onAutoPlaceSwirlsInMask = viewModel::autoPlaceSwirlsInMask,
                    )
                }

                EditorScreen(
                    state = state,
                    workspaceCallbacks = workspaceCallbacks,
                    onPickPhoto = {
                        photoPickerLauncher.launch("image/*")
                    },
                    onPickSafFolder = { safFolderLauncher.launch(null) },
                    onOpenExportSheet = viewModel::openExportSheet,
                    onDismissExportSheet = viewModel::dismissExportSheet,
                    onSelectExportQuality = viewModel::selectExportQuality,
                    onStartExport = viewModel::startExport,
                    onComparingChanged = viewModel::setComparingOriginal,
                    onToggleHandles = viewModel::toggleHandlesVisible,
                    onAddSwirlAnchor = viewModel::addSwirlAnchor,
                    onMoveSwirlAnchor = viewModel::moveSwirlAnchor,
                    onRemoveSwirlAnchor = viewModel::removeSwirlAnchor,
                    onMoveFocalPoint = { x, y ->
                        val effects = viewModel.uiState.value.effects
                        if (effects.any { it is ConstructivismConfig }) {
                            viewModel.updateConstructivismParams(focalX = x, focalY = y)
                        } else if (effects.any { it is ShatteredGlassConfig }) {
                            viewModel.updateShatteredGlassParams(impactX = x, impactY = y)
                        }
                    },
                    onConfirmReplaceShare = viewModel::confirmReplaceWithSharedPhoto,
                    onDismissReplaceShare = viewModel::dismissIncomingSharePrompt,
                    onSnackbarShown = viewModel::clearSnackbar,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val sharedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        if (sharedUri != null) {
            viewModel.loadImage(sharedUri, fromShareIntent = true)
        }
    }
}
