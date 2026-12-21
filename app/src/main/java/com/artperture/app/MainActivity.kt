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
import com.artperture.app.model.MangaConfig
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.ui.EditorViewModel
import com.artperture.app.ui.MaskEditTarget
import com.artperture.app.ui.MaskTool
import com.artperture.app.ui.components.CanvasExtraCallbacks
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

    private val shatterBackdropLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.loadShatterBackdrop(uri)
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
                        onApplyCurrentFilter = viewModel::applyCurrentFilter,
                        onUndoLastApplied = viewModel::undoLastAppliedFilter,
                        onToggleAppliedStageVisibility = viewModel::toggleAppliedStageVisibility,
                        onMoveAppliedStage = viewModel::moveAppliedStage,
                        onRemoveAppliedStage = viewModel::removeAppliedStage,
                        onEraseAppliedStage = { stageId ->
                            viewModel.enterMaskEditMode(
                                tool = MaskTool.BRUSH,
                                target = MaskEditTarget.APPLIED_STAGE,
                                appliedStageId = stageId,
                            )
                        },
                        onClearAppliedStages = viewModel::clearAppliedStages,
                        onResetStyle = viewModel::resetActiveStyle,
                        onResetColor = viewModel::resetColorAdjustments,
                        onSavePreset = viewModel::saveCurrentAsPreset,
                        onDeleteUserPreset = viewModel::deleteUserPreset,
                        onPickCustomLut = { customLutLauncher.launch(arrayOf("*/*")) },
                        onPickShatterBackdrop = { shatterBackdropLauncher.launch("image/*") },
                        onClearShatterBackdrop = viewModel::clearShatterBackdrop,
                        onUpdateActiveEffect = viewModel::updateActiveEffect,
                        onRandomizeSwirlSeed = viewModel::randomizeSwirlSeed,
                        onRandomizeShatterSeed = viewModel::randomizeShatteredSeed,
                        onRandomizeBlockySeed = viewModel::randomizeBlockySeed,
                        onUpdateSwirl = { radius, twist, count, seed, opacity ->
                            viewModel.updateSwirlParams(radius, twist, count, seed, opacity)
                        },
                        onUpdateClothWarp = { mode, order, pullStr, rad, folds, sheen, refr, twist, opacity ->
                            viewModel.updateClothWarpParams(
                                mode = mode,
                                layerOrder = order,
                                pullStrength = pullStr,
                                clothRadius = rad,
                                foldCount = folds,
                                foldSheen = sheen,
                                refraction = refr,
                                radialTwist = twist,
                                opacity = opacity,
                            )
                        },
                        onSelectClothPoint = viewModel::selectClothWarpPoint,
                        onAddClothPoint = { viewModel.addClothWarpPoint() },
                        onRemoveClothPoint = viewModel::removeClothWarpPoint,
                        onUpdateClothPointScale = viewModel::updateClothWarpPointScale,
                        onUpdateBlockyRelief = { hMode, dens, elev, shadow, bevel, jitter, angle, opacity ->
                            viewModel.updateBlockyReliefParams(
                                heightMode = hMode,
                                gridDensity = dens,
                                elevation = elev,
                                shadowDepth = shadow,
                                bevelStrength = bevel,
                                heightJitter = jitter,
                                lightAngleDeg = angle,
                                opacity = opacity,
                            )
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
                        onSelectPaperLayer = viewModel::selectPaperLayer,
                        onAddPaperLayer = viewModel::addPaperLayer,
                        onRenamePaperLayer = viewModel::renamePaperLayer,
                        onDeletePaperLayer = viewModel::deletePaperLayer,
                        onEditPaperLayerMask = { layerId ->
                            viewModel.enterMaskEditMode(
                                target = MaskEditTarget.PAPER_CUT_LAYER,
                                paperLayerId = layerId,
                            )
                        },
                        onTogglePaperLayerVisibility = viewModel::togglePaperLayerVisibility,
                        onMovePaperLayer = viewModel::movePaperLayer,
                        onUpdatePaperLayerDepth = viewModel::updatePaperLayerDepth,
                        onUpdateCubism = { mode, pal, size, shift, jitter, ink, shading, brush, opacity ->
                            viewModel.updateCubismParams(mode, pal, size, shift, jitter, ink, shading, brush, opacity)
                        },
                        onUpdateManga = { colorMode, ink, tone, shadow, speed, opacity ->
                            viewModel.updateMangaParams(
                                colorMode = colorMode,
                                inkWeight = ink,
                                screentoneDensity = tone,
                                shadowDepth = shadow,
                                speedLines = speed,
                                opacity = opacity,
                            )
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
                        onEnterMaskEdit = { tool -> viewModel.enterMaskEditMode(tool = tool) },
                        onExitMaskEdit = viewModel::exitMaskEditMode,
                        onSelectMaskTool = viewModel::selectMaskTool,
                        onSetMaskAddMode = viewModel::setMaskAddMode,
                        onUpdateBrushSize = viewModel::updateBrushSize,
                        onUpdateBrushHardness = viewModel::updateBrushHardness,
                        onToggleMaskOverlay = viewModel::toggleMaskOverlay,
                        onUndoPolygonPoint = viewModel::undoPolygonPoint,
                        onApplyPolygon = viewModel::applyPolygonSelection,
                        onCancelPolygon = viewModel::cancelPolygon,
                        onUndoMaskEdit = viewModel::undoMaskEdit,
                        onResetMaskToPreset = viewModel::resetActiveMaskToPreset,
                    )
                }

                val canvasExtraCallbacks = remember(viewModel) {
                    CanvasExtraCallbacks(
                        onMovePolygonPoint = viewModel::movePolygonPoint,
                        onRemovePolygonPoint = viewModel::removePolygonPoint,
                        onMoveClothControlPoint = viewModel::moveClothWarpControlPoint,
                        onAddShatterImpact = viewModel::addShatterImpact,
                        onMoveShatterImpact = viewModel::moveShatterImpact,
                        onRemoveShatterImpact = viewModel::removeShatterImpact,
                        onMoveSandevistanPoint = viewModel::moveSandevistanPoint,
                        onAddSlashLine = viewModel::addSlashLine,
                        onMoveSlashEndpoint = viewModel::moveSlashEndpoint,
                        onRemoveSlashLine = viewModel::removeSlashLine,
                        onAddSingularityAnchor = viewModel::addSingularityAnchor,
                        onMoveSingularityAnchor = viewModel::moveSingularityAnchor,
                        onRemoveSingularityAnchor = viewModel::removeSingularityAnchor,
                        onMoveCenterHandle = viewModel::moveCenterHandle,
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
                        when {
                            effects.any { it is ConstructivismConfig } -> viewModel.updateConstructivismParams(focalX = x, focalY = y)
                            effects.any { it is ShatteredGlassConfig } -> viewModel.updateShatteredGlassParams(impactX = x, impactY = y)
                            effects.any { it is MangaConfig } -> viewModel.updateMangaParams(focusX = x, focusY = y)
                        }
                    },
                    onSelectClothPoint = viewModel::selectClothWarpPoint,
                    onAddClothPoint = { x, y -> viewModel.addClothWarpPoint(x, y) },
                    onMoveClothPoint = viewModel::moveClothWarpPoint,
                    onRemoveClothPoint = viewModel::removeClothWarpPoint,
                    onBeginMaskStroke = viewModel::beginMaskStroke,
                    onPaintMaskSegment = viewModel::paintMaskSegment,
                    onAddPolygonPoint = viewModel::addPolygonPoint,
                    onApplyPolygon = viewModel::applyPolygonSelection,
                    canvasExtraCallbacks = canvasExtraCallbacks,
                    onConfirmReplaceShare = viewModel::confirmReplaceWithSharedPhoto,
                    onDismissReplaceShare = viewModel::dismissIncomingSharePrompt,
                    onDownloadUpdate = { url ->
                        runCatching {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                    onDismissUpdate = viewModel::dismissAvailableUpdate,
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
