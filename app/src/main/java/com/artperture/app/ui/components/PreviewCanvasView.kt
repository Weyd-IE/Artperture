package com.artperture.app.ui.components

import android.graphics.Bitmap
import android.opengl.GLSurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CenterFocusWeak
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.artperture.app.domain.InteractiveTilesLogic
import com.artperture.app.gl.NormalizedRect
import com.artperture.app.gl.PreviewGlRenderer
import com.artperture.app.model.AppliedFilterStage
import com.artperture.app.model.ClothWarpConfig
import com.artperture.app.model.ClothWarpMode
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.ImpactFramesConfig
import com.artperture.app.model.InteractiveTilesConfig
import com.artperture.app.model.MangaConfig
import com.artperture.app.model.MaskData
import com.artperture.app.model.MaskOverlayColor
import com.artperture.app.model.MirrorDimensionConfig
import com.artperture.app.model.MirrorDimensionMode
import com.artperture.app.model.PortalRippleConfig
import com.artperture.app.model.PortalShapeMode
import com.artperture.app.model.RainWindowConfig
import com.artperture.app.model.SandevistanConfig
import com.artperture.app.model.ShatterImpactPoint
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.ShatteredGlassMode
import com.artperture.app.model.SingularityConfig
import com.artperture.app.model.SlitScanConfig
import com.artperture.app.model.SlitScanDirection
import com.artperture.app.model.SpatialSlashConfig
import com.artperture.app.model.TileTreatment
import com.artperture.app.model.VortexSwirlConfig
import com.artperture.app.ui.MaskTool
import com.artperture.app.ui.theme.ArtpertureColors
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class CanvasExtraCallbacks(
    val onMovePolygonPoint: (Int, Float, Float) -> Unit,
    val onRemovePolygonPoint: (Int) -> Unit,
    val onMoveClothControlPoint: (Int, Boolean, Float, Float) -> Unit,
    val onAddShatterImpact: (Float, Float) -> Unit,
    val onMoveShatterImpact: (Int, Float, Float) -> Unit,
    val onRemoveShatterImpact: (Int) -> Unit,
    val onMoveSandevistanPoint: (Int, Float, Float) -> Unit,
    val onAddSlashLine: (Float, Float) -> Unit,
    val onMoveSlashEndpoint: (Int, Boolean, Float, Float) -> Unit,
    val onRemoveSlashLine: (Int) -> Unit,
    val onAddSingularityAnchor: (Float, Float) -> Unit,
    val onMoveSingularityAnchor: (Int, Float, Float) -> Unit,
    val onRemoveSingularityAnchor: (Int) -> Unit,
    val onMoveCenterHandle: (Float, Float) -> Unit,
    val onUpdateSlitScan: (Float, Float?) -> Unit,
    val onTapInteractiveTile: (Int, Int) -> Unit,
    val onRainAnimOffsetUpdated: (Float) -> Unit,
)

@Composable
fun PreviewCanvasView(
    bitmap: Bitmap?,
    secondaryBitmap: Bitmap?,
    maskData: MaskData?,
    overlayMaskData: MaskData?,
    layerMapData: MaskData?,
    appliedStages: List<AppliedFilterStage>,
    effects: List<EffectConfig>,
    selectedClothPointIndex: Int,
    selectedTileKey: String?,
    maskTool: MaskTool,
    maskAddMode: Boolean,
    brushSize: Float,
    overlayColor: MaskOverlayColor,
    showMaskOverlay: Boolean,
    polygonPoints: List<Pair<Float, Float>>,
    isComparingOriginal: Boolean,
    showHandles: Boolean,
    onComparingChanged: (Boolean) -> Unit,
    onToggleHandles: () -> Unit,
    onAddSwirlAnchor: (Float, Float) -> Unit,
    onMoveSwirlAnchor: (Int, Float, Float) -> Unit,
    onRemoveSwirlAnchor: (Int) -> Unit,
    onMoveFocalPoint: (Float, Float) -> Unit,
    onSelectClothPoint: (Int) -> Unit,
    onAddClothPoint: (Float, Float) -> Unit,
    onMoveClothPoint: (index: Int, isGrab: Boolean, Float, Float) -> Unit,
    onRemoveClothPoint: (Int) -> Unit,
    onBeginMaskStroke: () -> Unit,
    onPaintMaskSegment: (Float, Float, Float, Float) -> Unit,
    onAddPolygonPoint: (Float, Float) -> Unit,
    onApplyPolygon: () -> Unit,
    extraCallbacks: CanvasExtraCallbacks,
    modifier: Modifier = Modifier,
) {
    val appContext = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember(appContext) { PreviewGlRenderer(appContext) }
    val glViewHolder = remember { arrayOfNulls<GLSurfaceView>(1) }
    val uploadedBitmapRef = remember { arrayOfNulls<Bitmap>(1) }
    val uploadedSecondaryRef = remember { arrayOfNulls<Bitmap>(1) }
    val uploadedMaskRef = remember { arrayOfNulls<MaskData>(1) }
    val uploadedLayerMapRef = remember { arrayOfNulls<MaskData>(1) }

    var zoomScale by remember(bitmap) { mutableFloatStateOf(1f) }
    var panNormX by remember(bitmap) { mutableFloatStateOf(0f) }
    var panNormY by remember(bitmap) { mutableFloatStateOf(0f) }
    var isLifecycleResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner, renderer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isLifecycleResumed = true
                    glViewHolder[0]?.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isLifecycleResumed = false
                    glViewHolder[0]?.onPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glViewHolder[0]?.onPause()
            glViewHolder[0]?.queueEvent { renderer.release() }
        }
    }

    val isRainAnimating = remember(effects, isComparingOriginal) {
        !isComparingOriginal && effects.any { it is RainWindowConfig && it.enabled && it.animatePreview }
    }
    LaunchedEffect(isRainAnimating, isLifecycleResumed) {
        if (!isRainAnimating || !isLifecycleResumed) {
            renderer.setAnimTimeSec(0f)
            extraCallbacks.onRainAnimOffsetUpdated(0f)
            return@LaunchedEffect
        }
        var elapsed = 0f
        while (true) {
            delay(42L) // ~24 fps cap
            elapsed = (elapsed + 0.042f) % 100f
            renderer.setAnimTimeSec(elapsed)
            extraCallbacks.onRainAnimOffsetUpdated(elapsed)
            glViewHolder[0]?.requestRender()
        }
    }

    val latestBitmap by rememberUpdatedState(bitmap)
    val latestEffects by rememberUpdatedState(effects)
    val latestShowHandles by rememberUpdatedState(showHandles)
    val latestCompare by rememberUpdatedState(isComparingOriginal)
    val latestMaskTool by rememberUpdatedState(maskTool)
    val latestPolygonPoints by rememberUpdatedState(polygonPoints)
    val latestZoom by rememberUpdatedState(zoomScale)
    val latestPanX by rememberUpdatedState(panNormX)
    val latestPanY by rememberUpdatedState(panNormY)

    val latestAddAnchor by rememberUpdatedState(onAddSwirlAnchor)
    val latestMoveAnchor by rememberUpdatedState(onMoveSwirlAnchor)
    val latestRemoveAnchor by rememberUpdatedState(onRemoveSwirlAnchor)
    val latestMoveFocal by rememberUpdatedState(onMoveFocalPoint)
    val latestSelectCloth by rememberUpdatedState(onSelectClothPoint)
    val latestAddCloth by rememberUpdatedState(onAddClothPoint)
    val latestMoveCloth by rememberUpdatedState(onMoveClothPoint)
    val latestRemoveCloth by rememberUpdatedState(onRemoveClothPoint)
    val latestBeginStroke by rememberUpdatedState(onBeginMaskStroke)
    val latestPaintSegment by rememberUpdatedState(onPaintMaskSegment)
    val latestAddPolyPt by rememberUpdatedState(onAddPolygonPoint)
    val latestApplyPoly by rememberUpdatedState(onApplyPolygon)
    val latestExtra by rememberUpdatedState(extraCallbacks)

    val hitRadiusPx = with(LocalDensity.current) { 28.dp.toPx() }
    var activeDragAnchorIndex by remember { mutableIntStateOf(-1) }
    var activeClothPointIndex by remember { mutableIntStateOf(-1) }
    var activeClothHandleType by remember { mutableIntStateOf(0) } // 0 = grab, 1 = pull, 2 = ctrl
    var activePolyDragIndex by remember { mutableIntStateOf(-1) }
    var activeShatterDragIndex by remember { mutableIntStateOf(-1) }
    var activeSandevistanDrag by remember { mutableIntStateOf(-1) } // 0=P0, 1=P1, 2=P2
    var activeSlashIndex by remember { mutableIntStateOf(-1) }
    var activeSlashIsStart by remember { mutableStateOf(true) }
    var activeSingularityIndex by remember { mutableIntStateOf(-1) }
    var activeCenterDrag by remember { mutableStateOf(false) }
    var activeSlitDragMode by remember { mutableIntStateOf(0) } // 0 = none, 1 = position, 2 = custom angle
    var brushCursorPos by remember { mutableStateOf<Offset?>(null) }
    var lastBrushUv by remember { mutableStateOf<Pair<Float, Float>?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ArtpertureColors.CanvasBackground),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                    preserveEGLContextOnPause = true
                    glViewHolder[0] = this
                }
            },
            update = { view ->
                if (bitmap !== uploadedBitmapRef[0]) {
                    uploadedBitmapRef[0] = bitmap
                    renderer.setBitmap(bitmap)
                }
                if (secondaryBitmap !== uploadedSecondaryRef[0]) {
                    uploadedSecondaryRef[0] = secondaryBitmap
                    renderer.setSecondaryBitmap(secondaryBitmap)
                }
                if (maskData !== uploadedMaskRef[0]) {
                    uploadedMaskRef[0] = maskData
                    renderer.setMask(maskData)
                }
                if (layerMapData !== uploadedLayerMapRef[0]) {
                    uploadedLayerMapRef[0] = layerMapData
                    renderer.setLayerMap(layerMapData)
                }
                val argb = overlayColor.argb
                val rgb = floatArrayOf(
                    ((argb ushr 16) and 0xFF) / 255f,
                    ((argb ushr 8) and 0xFF) / 255f,
                    (argb and 0xFF) / 255f,
                )
                renderer.setOverlayState(showMaskOverlay, rgb, 0.44f, overlayMaskData)
                renderer.setZoomPan(zoomScale, panNormX, panNormY)
                renderer.updateState(appliedStages, effects, isComparingOriginal)
                view.requestRender()
            },
        )

        // Interactive overlay aligned to the aspect-fitted + zoomed image rect
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                // Two-finger pinch-to-zoom & pan (never intercepts single-finger painting/dragging)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (zoomChange != 1f || panChange != Offset.Zero) {
                                    val nextZoom = (zoomScale * zoomChange).coerceIn(1f, 5f)
                                    val maxPan = ((nextZoom - 1f) * 0.55f).coerceAtLeast(0f)
                                    val nextPanX = if (nextZoom <= 1.01f) {
                                        0f
                                    } else {
                                        (panNormX + panChange.x / size.width.coerceAtLeast(1)).coerceIn(-maxPan, maxPan)
                                    }
                                    val nextPanY = if (nextZoom <= 1.01f) {
                                        0f
                                    } else {
                                        (panNormY + panChange.y / size.height.coerceAtLeast(1)).coerceIn(-maxPan, maxPan)
                                    }
                                    zoomScale = nextZoom
                                    panNormX = nextPanX
                                    panNormY = nextPanY
                                    renderer.setZoomPan(nextZoom, nextPanX, nextPanY)
                                    glViewHolder[0]?.requestRender()
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .pointerInput(hitRadiusPx, maskTool, maskAddMode) {
                    detectTapGestures(
                        onTap = { tap ->
                            if (latestCompare) return@detectTapGestures
                            val bmp = latestBitmap ?: return@detectTapGestures
                            val rect = zoomedRectFor(bmp, size, latestZoom, latestPanX, latestPanY)

                            when (latestMaskTool) {
                                MaskTool.BRUSH -> {
                                    val uv = toImageUv(tap, rect, size, edgePad = 0f) ?: return@detectTapGestures
                                    latestBeginStroke()
                                    latestPaintSegment(uv.first, uv.second, uv.first, uv.second)
                                    return@detectTapGestures
                                }
                                MaskTool.POLYGON -> {
                                    val pts = latestPolygonPoints
                                    if (pts.size >= 3) {
                                        val firstPx = uvToPx(pts.first().first, pts.first().second, rect, size)
                                        if (hypot(tap.x - firstPx.x, tap.y - firstPx.y) <= hitRadiusPx) {
                                            latestApplyPoly()
                                            return@detectTapGestures
                                        }
                                    }
                                    // Don't append duplicate vertex if user tapped right on an existing vertex
                                    if (findNearestPolygonVertex(tap, pts, rect, size, hitRadiusPx * 0.85f) >= 0) {
                                        return@detectTapGestures
                                    }
                                    val uv = toImageUv(tap, rect, size, edgePad = 0f) ?: return@detectTapGestures
                                    latestAddPolyPt(uv.first, uv.second)
                                    return@detectTapGestures
                                }
                                MaskTool.NONE -> Unit
                            }

                            // Interactive Tiled Filter: tapping a tile always works (even if visual badges are hidden)
                            val tilesCfg = latestEffects.filterIsInstance<InteractiveTilesConfig>().firstOrNull()
                            if (tilesCfg != null) {
                                val tileUv = toImageUv(tap, rect, size, edgePad = 0f) ?: return@detectTapGestures
                                val (cols, rows) = InteractiveTilesLogic.effectiveGridDims(tilesCfg, bmp.width, bmp.height)
                                val col = floor(tileUv.first * cols).toInt().coerceIn(0, cols - 1)
                                val row = floor(tileUv.second * rows).toInt().coerceIn(0, rows - 1)
                                latestExtra.onTapInteractiveTile(col, row)
                                return@detectTapGestures
                            }

                            if (!latestShowHandles) return@detectTapGestures
                            val uv = toImageUv(tap, rect, size) ?: return@detectTapGestures

                            val vortex = latestEffects.filterIsInstance<VortexSwirlConfig>().firstOrNull()
                            val cloth = latestEffects.filterIsInstance<ClothWarpConfig>().firstOrNull()
                            val shatter = latestEffects.filterIsInstance<ShatteredGlassConfig>().firstOrNull()
                            val slash = latestEffects.filterIsInstance<SpatialSlashConfig>().firstOrNull()
                            val sing = latestEffects.filterIsInstance<SingularityConfig>().firstOrNull()

                            if (vortex != null) {
                                if (findNearestAnchor(tap, vortex, rect, size, hitRadiusPx) < 0) {
                                    latestAddAnchor(uv.first, uv.second)
                                }
                            } else if (cloth != null) {
                                val hit = findNearestClothHandle(tap, cloth, rect, size, hitRadiusPx)
                                if (hit != null) {
                                    latestSelectCloth(hit.first)
                                } else {
                                    latestAddCloth(uv.first, uv.second)
                                }
                            } else if (shatter != null && shatter.mode != ShatteredGlassMode.FLAT) {
                                val hitIdx = findNearestShatterImpact(tap, shatter, rect, size, hitRadiusPx)
                                if (hitIdx < 0) {
                                    latestExtra.onAddShatterImpact(uv.first, uv.second)
                                }
                            } else if (slash != null) {
                                if (findNearestSlashEndpoint(tap, slash, rect, size, hitRadiusPx) == null) {
                                    latestExtra.onAddSlashLine(uv.first, uv.second)
                                }
                            } else if (sing != null) {
                                if (findNearestSingularity(tap, sing, rect, size, hitRadiusPx) < 0) {
                                    latestExtra.onAddSingularityAnchor(uv.first, uv.second)
                                }
                            } else if (latestEffects.any {
                                    (it is PortalRippleConfig && it.shapeMode != PortalShapeMode.MASK_REGION) ||
                                        (it is MirrorDimensionConfig && it.mode == MirrorDimensionMode.KALEIDOSCOPE) ||
                                        (it is ImpactFramesConfig && it.speedLines > 0.01f)
                                }
                            ) {
                                latestExtra.onMoveCenterHandle(uv.first, uv.second)
                            } else if (latestEffects.any {
                                    (it is ConstructivismConfig && it.beamIntensity > 0.01f) ||
                                        (it is MangaConfig && it.speedLines > 0.01f)
                                }
                            ) {
                                latestMoveFocal(uv.first, uv.second)
                            }
                        },
                        onDoubleTap = { tap ->
                            if (latestCompare) return@detectTapGestures
                            val bmp = latestBitmap ?: return@detectTapGestures
                            val rect = zoomedRectFor(bmp, size, latestZoom, latestPanX, latestPanY)

                            if (latestMaskTool == MaskTool.POLYGON) {
                                val idx = findNearestPolygonVertex(tap, latestPolygonPoints, rect, size, hitRadiusPx * 1.1f)
                                if (idx >= 0) {
                                    latestExtra.onRemovePolygonPoint(idx)
                                }
                                return@detectTapGestures
                            }
                            if (latestMaskTool != MaskTool.NONE || !latestShowHandles) return@detectTapGestures

                            val vortex = latestEffects.filterIsInstance<VortexSwirlConfig>().firstOrNull()
                            if (vortex != null) {
                                val hitIdx = findNearestAnchor(tap, vortex, rect, size, hitRadiusPx)
                                if (hitIdx >= 0) latestRemoveAnchor(hitIdx)
                                return@detectTapGestures
                            }
                            val cloth = latestEffects.filterIsInstance<ClothWarpConfig>().firstOrNull()
                            if (cloth != null && cloth.points.size > 1) {
                                val hit = findNearestClothHandle(tap, cloth, rect, size, hitRadiusPx)
                                if (hit != null) latestRemoveCloth(hit.first)
                                return@detectTapGestures
                            }
                            val shatter = latestEffects.filterIsInstance<ShatteredGlassConfig>().firstOrNull()
                            if (shatter != null && shatter.mode != ShatteredGlassMode.FLAT && shatter.impactPoints.size > 1) {
                                val hitIdx = findNearestShatterImpact(tap, shatter, rect, size, hitRadiusPx)
                                if (hitIdx >= 0) latestExtra.onRemoveShatterImpact(hitIdx)
                                return@detectTapGestures
                            }
                            val slash = latestEffects.filterIsInstance<SpatialSlashConfig>().firstOrNull()
                            if (slash != null && slash.slashes.size > 1) {
                                val hit = findNearestSlashEndpoint(tap, slash, rect, size, hitRadiusPx)
                                if (hit != null) latestExtra.onRemoveSlashLine(hit.first)
                                return@detectTapGestures
                            }
                            val sing = latestEffects.filterIsInstance<SingularityConfig>().firstOrNull()
                            if (sing != null && sing.anchors.size > 1) {
                                val hitIdx = findNearestSingularity(tap, sing, rect, size, hitRadiusPx)
                                if (hitIdx >= 0) latestExtra.onRemoveSingularityAnchor(hitIdx)
                            }
                        },
                    )
                }
                .pointerInput(hitRadiusPx, maskTool, maskAddMode) {
                    detectDragGestures(
                        onDragStart = { start ->
                            activeDragAnchorIndex = -1
                            activeClothPointIndex = -1
                            activePolyDragIndex = -1
                            activeShatterDragIndex = -1
                            activeSandevistanDrag = -1
                            activeSlashIndex = -1
                            activeSingularityIndex = -1
                            activeCenterDrag = false
                            activeSlitDragMode = 0
                            if (latestCompare) return@detectDragGestures
                            val bmp = latestBitmap ?: return@detectDragGestures
                            val rect = zoomedRectFor(bmp, size, latestZoom, latestPanX, latestPanY)

                            if (latestMaskTool == MaskTool.BRUSH) {
                                val uv = toImageUv(start, rect, size, clampInside = true, edgePad = 0f)
                                    ?: return@detectDragGestures
                                brushCursorPos = start
                                lastBrushUv = uv
                                latestBeginStroke()
                                latestPaintSegment(uv.first, uv.second, uv.first, uv.second)
                                return@detectDragGestures
                            }
                            if (latestMaskTool == MaskTool.POLYGON) {
                                activePolyDragIndex = findNearestPolygonVertex(
                                    start, latestPolygonPoints, rect, size, hitRadiusPx * 1.4f
                                )
                                return@detectDragGestures
                            }
                            if (!latestShowHandles) return@detectDragGestures

                            val vortex = latestEffects.filterIsInstance<VortexSwirlConfig>().firstOrNull()
                            val cloth = latestEffects.filterIsInstance<ClothWarpConfig>().firstOrNull()
                            val shatter = latestEffects.filterIsInstance<ShatteredGlassConfig>().firstOrNull()
                            val sande = latestEffects.filterIsInstance<SandevistanConfig>().firstOrNull()
                            val slash = latestEffects.filterIsInstance<SpatialSlashConfig>().firstOrNull()
                            val sing = latestEffects.filterIsInstance<SingularityConfig>().firstOrNull()

                            if (vortex != null) {
                                activeDragAnchorIndex = findNearestAnchor(start, vortex, rect, size, hitRadiusPx * 1.3f)
                            } else if (cloth != null) {
                                val hit = findNearestClothHandle(start, cloth, rect, size, hitRadiusPx * 1.45f)
                                if (hit != null) {
                                    activeClothPointIndex = hit.first
                                    activeClothHandleType = hit.second
                                    latestSelectCloth(hit.first)
                                }
                            } else if (shatter != null && shatter.mode != ShatteredGlassMode.FLAT) {
                                activeShatterDragIndex = findNearestShatterImpact(start, shatter, rect, size, hitRadiusPx * 1.45f)
                            } else if (sande != null) {
                                activeSandevistanDrag = findNearestSandevistanHandle(start, sande, rect, size, hitRadiusPx * 1.5f)
                            } else if (slash != null) {
                                val hit = findNearestSlashEndpoint(start, slash, rect, size, hitRadiusPx * 1.5f)
                                if (hit != null) {
                                    activeSlashIndex = hit.first
                                    activeSlashIsStart = hit.second
                                }
                            } else if (sing != null) {
                                activeSingularityIndex = findNearestSingularity(start, sing, rect, size, hitRadiusPx * 1.4f)
                            } else if (latestEffects.any { it is SlitScanConfig }) {
                                val slit = latestEffects.filterIsInstance<SlitScanConfig>().first()
                                val (centerPx, rotPx) = slitScanHandlePoints(slit, bmp, rect, size)
                                activeSlitDragMode = if (slit.direction == SlitScanDirection.CUSTOM &&
                                    hypot(start.x - rotPx.x, start.y - rotPx.y) <= hitRadiusPx * 1.5f
                                ) {
                                    2
                                } else {
                                    1
                                }
                            } else if (latestEffects.any {
                                    (it is PortalRippleConfig && it.shapeMode != PortalShapeMode.MASK_REGION) ||
                                        (it is MirrorDimensionConfig && it.mode == MirrorDimensionMode.KALEIDOSCOPE) ||
                                        (it is ImpactFramesConfig && it.speedLines > 0.01f)
                                }
                            ) {
                                activeCenterDrag = true
                            }
                        },
                        onDragEnd = {
                            activeDragAnchorIndex = -1
                            activeClothPointIndex = -1
                            activePolyDragIndex = -1
                            activeShatterDragIndex = -1
                            activeSandevistanDrag = -1
                            activeSlashIndex = -1
                            activeSingularityIndex = -1
                            activeCenterDrag = false
                            activeSlitDragMode = 0
                            brushCursorPos = null
                            lastBrushUv = null
                        },
                        onDragCancel = {
                            activeDragAnchorIndex = -1
                            activeClothPointIndex = -1
                            activePolyDragIndex = -1
                            activeShatterDragIndex = -1
                            activeSandevistanDrag = -1
                            activeSlashIndex = -1
                            activeSingularityIndex = -1
                            activeCenterDrag = false
                            activeSlitDragMode = 0
                            brushCursorPos = null
                            lastBrushUv = null
                        },
                        onDrag = { change, _ ->
                            if (latestCompare) return@detectDragGestures
                            val bmp = latestBitmap ?: return@detectDragGestures
                            val rect = zoomedRectFor(bmp, size, latestZoom, latestPanX, latestPanY)

                            if (latestMaskTool == MaskTool.BRUSH) {
                                change.consume()
                                val uv = toImageUv(change.position, rect, size, clampInside = true, edgePad = 0f)
                                    ?: return@detectDragGestures
                                val prev = lastBrushUv ?: uv
                                brushCursorPos = change.position
                                latestPaintSegment(prev.first, prev.second, uv.first, uv.second)
                                lastBrushUv = uv
                                return@detectDragGestures
                            }
                            if (latestMaskTool == MaskTool.POLYGON) {
                                if (activePolyDragIndex >= 0) {
                                    change.consume()
                                    val uv = toImageUv(change.position, rect, size, clampInside = true, edgePad = 0f)
                                        ?: return@detectDragGestures
                                    latestExtra.onMovePolygonPoint(activePolyDragIndex, uv.first, uv.second)
                                }
                                return@detectDragGestures
                            }
                            if (!latestShowHandles) return@detectDragGestures

                            val uv = toImageUv(change.position, rect, size, clampInside = true)
                                ?: return@detectDragGestures

                            when {
                                activeDragAnchorIndex >= 0 -> {
                                    change.consume()
                                    latestMoveAnchor(activeDragAnchorIndex, uv.first, uv.second)
                                }
                                activeClothPointIndex >= 0 -> {
                                    change.consume()
                                    when (activeClothHandleType) {
                                        0 -> latestMoveCloth(activeClothPointIndex, true, uv.first, uv.second)
                                        1 -> latestMoveCloth(activeClothPointIndex, false, uv.first, uv.second)
                                        2 -> latestExtra.onMoveClothControlPoint(activeClothPointIndex, false, uv.first, uv.second)
                                        else -> latestExtra.onMoveClothControlPoint(activeClothPointIndex, true, uv.first, uv.second)
                                    }
                                }
                                activeShatterDragIndex >= 0 -> {
                                    change.consume()
                                    latestExtra.onMoveShatterImpact(activeShatterDragIndex, uv.first, uv.second)
                                }
                                activeSandevistanDrag >= 0 -> {
                                    change.consume()
                                    latestExtra.onMoveSandevistanPoint(activeSandevistanDrag, uv.first, uv.second)
                                }
                                activeSlashIndex >= 0 -> {
                                    change.consume()
                                    latestExtra.onMoveSlashEndpoint(activeSlashIndex, activeSlashIsStart, uv.first, uv.second)
                                }
                                activeSingularityIndex >= 0 -> {
                                    change.consume()
                                    latestExtra.onMoveSingularityAnchor(activeSingularityIndex, uv.first, uv.second)
                                }
                                activeCenterDrag -> {
                                    change.consume()
                                    latestExtra.onMoveCenterHandle(uv.first, uv.second)
                                }
                                activeSlitDragMode != 0 -> {
                                    val slit = latestEffects.filterIsInstance<SlitScanConfig>().firstOrNull()
                                    if (slit != null) {
                                        change.consume()
                                        val minDim = minOf(bmp.width, bmp.height).coerceAtLeast(1).toFloat()
                                        val ax = bmp.width / minDim
                                        val ay = bmp.height / minDim
                                        if (activeSlitDragMode == 2 && slit.direction == SlitScanDirection.CUSTOM) {
                                            val angleRad = Math.toRadians(slit.angleDeg.toDouble()).toFloat()
                                            val axisX = cos(angleRad)
                                            val axisY = sin(angleRad)
                                            val span = (abs(axisX) * ax + abs(axisY) * ay).coerceAtLeast(1e-4f)
                                            val centerApX = axisX * ((slit.scanOffset - 0.5f) * span)
                                            val centerApY = axisY * ((slit.scanOffset - 0.5f) * span)
                                            val curApX = (uv.first - 0.5f) * ax
                                            val curApY = (uv.second - 0.5f) * ay
                                            val perpAngle = atan2(curApY - centerApY, curApX - centerApX)
                                            val newAxisAngleDeg = Math.toDegrees(perpAngle.toDouble()).toFloat() - 90f
                                            latestExtra.onUpdateSlitScan(slit.scanOffset, newAxisAngleDeg)
                                        } else {
                                            val angleDeg = when (slit.direction) {
                                                SlitScanDirection.VERTICAL -> 0f
                                                SlitScanDirection.HORIZONTAL -> 90f
                                                SlitScanDirection.CUSTOM -> slit.angleDeg
                                            }
                                            val angleRad = Math.toRadians(angleDeg.toDouble()).toFloat()
                                            val axisX = cos(angleRad)
                                            val axisY = sin(angleRad)
                                            val span = (abs(axisX) * ax + abs(axisY) * ay).coerceAtLeast(1e-4f)
                                            val apX = (uv.first - 0.5f) * ax
                                            val apY = (uv.second - 0.5f) * ay
                                            val nextOffset = ((apX * axisX + apY * axisY) / span + 0.5f).coerceIn(0.05f, 0.95f)
                                            latestExtra.onUpdateSlitScan(nextOffset, null)
                                        }
                                    }
                                }
                                latestEffects.any {
                                    (it is ConstructivismConfig && it.beamIntensity > 0.01f) ||
                                        (it is MangaConfig && it.speedLines > 0.01f)
                                } -> {
                                    change.consume()
                                    latestMoveFocal(uv.first, uv.second)
                                }
                            }
                        },
                    )
                },
        ) {
            val bmp = bitmap ?: return@Canvas
            if (isComparingOriginal) return@Canvas
            val rect = zoomedRectFor(bmp, IntSize(size.width.toInt(), size.height.toInt()), zoomScale, panNormX, panNormY)
            val tintComposeColor = Color(overlayColor.argb)
            val viewSize = IntSize(size.width.toInt(), size.height.toInt())

            if (maskTool == MaskTool.BRUSH) {
                brushCursorPos?.let { cursor ->
                    val minRectPx = minOf(rect.width * size.width, rect.height * size.height)
                    val radiusPx = (brushSize * minRectPx * 0.5f).coerceAtLeast(8.dp.toPx())
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.55f),
                        radius = radiusPx + 1.5.dp.toPx(),
                        center = cursor,
                        style = Stroke(width = 3.dp.toPx()),
                    )
                    drawCircle(
                        color = if (maskAddMode) tintComposeColor else Color.White,
                        radius = radiusPx,
                        center = cursor,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = if (maskAddMode) null else PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        ),
                    )
                }
            }

            // Live Point-to-Point polygon path & draggable vertices
            if (maskTool == MaskTool.POLYGON && polygonPoints.isNotEmpty()) {
                val screenPts = polygonPoints.map { (ux, uy) -> uvToPx(ux, uy, rect, viewSize) }
                val path = Path().apply {
                    moveTo(screenPts.first().x, screenPts.first().y)
                    for (i in 1 until screenPts.size) lineTo(screenPts[i].x, screenPts[i].y)
                }
                drawPath(path, color = Color.Black.copy(alpha = 0.55f), style = Stroke(width = 4.dp.toPx()))
                drawPath(path, color = tintComposeColor, style = Stroke(width = 2.dp.toPx()))

                if (screenPts.size >= 3) {
                    drawLine(
                        color = tintComposeColor.copy(alpha = 0.7f),
                        start = screenPts.last(),
                        end = screenPts.first(),
                        strokeWidth = 1.8.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                    )
                }

                screenPts.forEachIndexed { idx, pt ->
                    val isStartCloseTarget = idx == 0 && screenPts.size >= 3
                    val dotR = if (isStartCloseTarget) 8.dp.toPx() else 6.dp.toPx()
                    drawCircle(color = Color.Black.copy(alpha = 0.72f), radius = dotR + 2.dp.toPx(), center = pt)
                    drawCircle(
                        color = if (isStartCloseTarget) ArtpertureColors.AccentAmber else tintComposeColor,
                        radius = dotR,
                        center = pt,
                    )
                    drawCircle(
                        color = Color.White,
                        radius = dotR + 2.dp.toPx(),
                        center = pt,
                        style = Stroke(width = 1.3.dp.toPx()),
                    )
                }
            }

            if (maskTool != MaskTool.NONE || !showHandles) return@Canvas

            // Vortex Swirl handles
            effects.filterIsInstance<VortexSwirlConfig>().firstOrNull()?.let { vortex ->
                vortex.anchors.forEach { anchor ->
                    val center = uvToPx(anchor.cx, anchor.cy, rect, viewSize)
                    val color = if (anchor.strength >= 0f) ArtpertureColors.AccentAmber else Color(0xFF56B4E9)
                    drawCircle(color = Color.Black.copy(alpha = 0.55f), radius = 12.dp.toPx(), center = center)
                    drawCircle(color = color, radius = 10.dp.toPx(), center = center, style = Stroke(width = 2.dp.toPx()))
                    drawCircle(color = Color.White, radius = 3.dp.toPx(), center = center)
                }
            }

            // Cloth Warp handles (Pull Swath, Radial, and Bezier Curve)
            effects.filterIsInstance<ClothWarpConfig>().firstOrNull()?.let { cloth ->
                cloth.points.forEachIndexed { idx, pt ->
                    val isSelected = idx == selectedClothPointIndex
                    val grab = uvToPx(pt.grabX, pt.grabY, rect, viewSize)
                    when (cloth.mode) {
                        ClothWarpMode.PULL_SWATH -> {
                            val pull = uvToPx(pt.pullX, pt.pullY, rect, viewSize)
                            drawLine(
                                color = Color.White.copy(alpha = if (isSelected) 0.85f else 0.45f),
                                start = grab,
                                end = pull,
                                strokeWidth = if (isSelected) 2.2.dp.toPx() else 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
                            )
                            drawCircle(color = Color.Black.copy(alpha = 0.6f), radius = 13.dp.toPx(), center = pull, style = Stroke(width = 3.dp.toPx()))
                            drawCircle(color = ArtpertureColors.AccentCrimson, radius = 11.dp.toPx(), center = pull, style = Stroke(width = 2.dp.toPx()))
                        }
                        ClothWarpMode.RADIAL -> {
                            drawCircle(
                                color = ArtpertureColors.AccentCrimson.copy(alpha = if (isSelected) 0.85f else 0.45f),
                                radius = 18.dp.toPx(),
                                center = grab,
                                style = Stroke(width = 1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
                            )
                        }
                        ClothWarpMode.BEZIER_CURVE -> {
                            val ctrl1 = uvToPx(pt.ctrlX, pt.ctrlY, rect, viewSize)
                            val ctrl2 = uvToPx(pt.ctrl2X, pt.ctrl2Y, rect, viewSize)
                            val pull = uvToPx(pt.pullX, pt.pullY, rect, viewSize)
                            val curvePath = Path().apply {
                                moveTo(grab.x, grab.y)
                                cubicTo(ctrl1.x, ctrl1.y, ctrl2.x, ctrl2.y, pull.x, pull.y)
                            }
                            drawPath(curvePath, color = Color.White.copy(alpha = 0.85f), style = Stroke(width = 2.4.dp.toPx()))
                            drawLine(color = Color(0xFF38BDF8).copy(alpha = 0.50f), start = grab, end = ctrl1, strokeWidth = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                            drawLine(color = Color(0xFFA855F7).copy(alpha = 0.50f), start = ctrl2, end = pull, strokeWidth = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                            drawCircle(color = Color.Black.copy(alpha = 0.65f), radius = 10.dp.toPx(), center = ctrl1)
                            drawCircle(color = Color(0xFF38BDF8), radius = 8.dp.toPx(), center = ctrl1, style = Stroke(width = 2.dp.toPx()))
                            drawCircle(color = Color.Black.copy(alpha = 0.65f), radius = 10.dp.toPx(), center = ctrl2)
                            drawCircle(color = Color(0xFFA855F7), radius = 8.dp.toPx(), center = ctrl2, style = Stroke(width = 2.dp.toPx()))
                            drawCircle(color = Color.Black.copy(alpha = 0.6f), radius = 12.dp.toPx(), center = pull, style = Stroke(width = 3.dp.toPx()))
                            drawCircle(color = ArtpertureColors.AccentCrimson, radius = 10.dp.toPx(), center = pull, style = Stroke(width = 2.dp.toPx()))
                        }
                    }
                    drawCircle(color = Color.Black.copy(alpha = 0.6f), radius = 13.dp.toPx(), center = grab)
                    drawCircle(color = ArtpertureColors.AccentAmber, radius = 10.dp.toPx(), center = grab, style = Stroke(width = 2.5.dp.toPx()))
                    drawCircle(color = ArtpertureColors.AccentAmber, radius = 4.dp.toPx(), center = grab)
                    if (isSelected) {
                        drawCircle(color = Color.White, radius = 15.dp.toPx(), center = grab, style = Stroke(width = 1.5.dp.toPx()))
                    }
                }
            }

            // Shattered Glass multi-impact handles (RADIAL & BREAKAWAY)
            effects.filterIsInstance<ShatteredGlassConfig>().firstOrNull()?.let { shatter ->
                if (shatter.mode != ShatteredGlassMode.FLAT) {
                    val impacts = shatter.impactPoints.ifEmpty { listOf(ShatterImpactPoint(shatter.impactX, shatter.impactY)) }
                    impacts.forEach { pt ->
                        val c = uvToPx(pt.x, pt.y, rect, viewSize)
                        val r = 13.dp.toPx()
                        drawCircle(color = Color.Black.copy(alpha = 0.55f), radius = r + 2.dp.toPx(), center = c, style = Stroke(width = 3.dp.toPx()))
                        drawCircle(color = ArtpertureColors.AccentCrimson, radius = r, center = c, style = Stroke(width = 2.dp.toPx()))
                        drawLine(color = Color.White, start = Offset(c.x - 6.dp.toPx(), c.y), end = Offset(c.x + 6.dp.toPx(), c.y), strokeWidth = 1.5.dp.toPx())
                        drawLine(color = Color.White, start = Offset(c.x, c.y - 6.dp.toPx()), end = Offset(c.x, c.y + 6.dp.toPx()), strokeWidth = 1.5.dp.toPx())
                    }
                }
            }

            // Sandevistan multi-point spline curve handles (3..6 waypoints)
            effects.filterIsInstance<SandevistanConfig>().firstOrNull()?.let { sande ->
                val pts = sande.curvePoints.map { uvToPx(it.x, it.y, rect, viewSize) }
                if (pts.size >= 2) {
                    val path = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 1 until pts.size) {
                            val prev = pts[i - 1]
                            val cur = pts[i]
                            val mid = Offset((prev.x + cur.x) * 0.5f, (prev.y + cur.y) * 0.5f)
                            if (i == 1) lineTo(cur.x, cur.y) else quadraticTo(prev.x, prev.y, mid.x, mid.y)
                        }
                        lineTo(pts.last().x, pts.last().y)
                    }
                    drawPath(path, color = Color(0xFF38BDF8), style = Stroke(width = 2.4.dp.toPx()))
                    pts.forEachIndexed { idx, pt ->
                        val col = when (idx) {
                            0 -> Color(0xFF38BDF8)
                            pts.lastIndex -> ArtpertureColors.AccentAmber
                            else -> Color(0xFFA855F7)
                        }
                        drawCircle(color = Color.Black.copy(alpha = 0.65f), radius = 11.dp.toPx(), center = pt)
                        drawCircle(color = col, radius = 9.dp.toPx(), center = pt, style = Stroke(width = 2.4.dp.toPx()))
                        drawCircle(color = Color.White, radius = 3.dp.toPx(), center = pt)
                    }
                }
            }

            // Spatial Slash draggable lines
            effects.filterIsInstance<SpatialSlashConfig>().firstOrNull()?.let { slash ->
                slash.slashes.forEach { line ->
                    val a = uvToPx(line.x1, line.y1, rect, viewSize)
                    val b = uvToPx(line.x2, line.y2, rect, viewSize)
                    drawLine(color = Color.Cyan.copy(alpha = 0.85f), start = a, end = b, strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)))
                    listOf(a, b).forEach { pt ->
                        drawCircle(color = Color.Black.copy(alpha = 0.65f), radius = 11.dp.toPx(), center = pt)
                        drawCircle(color = Color(0xFF38BDF8), radius = 9.dp.toPx(), center = pt, style = Stroke(width = 2.2.dp.toPx()))
                        drawCircle(color = Color.White, radius = 3.dp.toPx(), center = pt)
                    }
                }
            }

            // Gravitational Singularity multi-anchors
            effects.filterIsInstance<SingularityConfig>().firstOrNull()?.let { sing ->
                sing.anchors.forEach { anchor ->
                    val c = uvToPx(anchor.x, anchor.y, rect, viewSize)
                    drawCircle(color = Color.Black.copy(alpha = 0.7f), radius = 13.dp.toPx(), center = c)
                    drawCircle(color = Color(0xFFA855F7), radius = 11.dp.toPx(), center = c, style = Stroke(width = 2.2.dp.toPx()))
                    drawCircle(color = Color.White, radius = 3.dp.toPx(), center = c)
                }
            }

            // Single center/focal crosshair (Constructivism, Manga, Portal, Kaleidoscope, Impact Frames)
            val construct = effects.filterIsInstance<ConstructivismConfig>().firstOrNull()
            val manga = effects.filterIsInstance<MangaConfig>().firstOrNull()
            val portal = effects.filterIsInstance<PortalRippleConfig>().firstOrNull()
            val mirror = effects.filterIsInstance<MirrorDimensionConfig>().firstOrNull()
            val impact = effects.filterIsInstance<ImpactFramesConfig>().firstOrNull()
            val focalNormalized: Pair<Float, Float>? = when {
                construct != null && construct.beamIntensity > 0.01f -> construct.focalX to construct.focalY
                manga != null && manga.speedLines > 0.01f -> manga.focusX to manga.focusY
                portal != null && portal.shapeMode != PortalShapeMode.MASK_REGION -> portal.centerX to portal.centerY
                mirror != null && mirror.mode == MirrorDimensionMode.KALEIDOSCOPE -> mirror.centerX to mirror.centerY
                impact != null && impact.speedLines > 0.01f -> impact.focusX to impact.focusY
                else -> null
            }
            if (focalNormalized != null) {
                val c = uvToPx(focalNormalized.first, focalNormalized.second, rect, viewSize)
                val r = 14.dp.toPx()
                drawCircle(color = Color.Black.copy(alpha = 0.5f), radius = r + 2.dp.toPx(), center = c, style = Stroke(width = 3.dp.toPx()))
                drawCircle(color = ArtpertureColors.AccentCrimson, radius = r, center = c, style = Stroke(width = 2.dp.toPx()))
                drawLine(color = Color.White, start = Offset(c.x - 7.dp.toPx(), c.y), end = Offset(c.x + 7.dp.toPx(), c.y), strokeWidth = 1.5.dp.toPx())
                drawLine(color = Color.White, start = Offset(c.x, c.y - 7.dp.toPx()), end = Offset(c.x, c.y + 7.dp.toPx()), strokeWidth = 1.5.dp.toPx())
            }

            // Slit-Scan draggable scan line + knob (+ rotation handle in CUSTOM mode)
            effects.filterIsInstance<SlitScanConfig>().firstOrNull()?.let { slit ->
                val (centerPx, rotPx, lineStart, lineEnd) = slitScanOverlayGeometry(slit, bmp, rect, viewSize)
                drawLine(
                    color = Color.Black.copy(alpha = 0.55f),
                    start = lineStart,
                    end = lineEnd,
                    strokeWidth = 3.5.dp.toPx(),
                )
                drawLine(
                    color = ArtpertureColors.AccentAmber.copy(alpha = 0.92f),
                    start = lineStart,
                    end = lineEnd,
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
                )
                drawCircle(color = Color.Black.copy(alpha = 0.65f), radius = 12.dp.toPx(), center = centerPx)
                drawCircle(color = ArtpertureColors.AccentAmber, radius = 9.dp.toPx(), center = centerPx, style = Stroke(width = 2.4.dp.toPx()))
                drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = centerPx)
                if (slit.direction == SlitScanDirection.CUSTOM) {
                    drawCircle(color = Color.Black.copy(alpha = 0.65f), radius = 9.dp.toPx(), center = rotPx)
                    drawCircle(color = Color(0xFF38BDF8), radius = 7.dp.toPx(), center = rotPx, style = Stroke(width = 2.dp.toPx()))
                }
            }

            // Interactive Tiled Filter: selected tile highlight + subtle treatment corner badges
            effects.filterIsInstance<InteractiveTilesConfig>().firstOrNull()?.let { tilesCfg ->
                val (cols, rows) = InteractiveTilesLogic.effectiveGridDims(tilesCfg, bmp.width, bmp.height)
                val cellW = (rect.width * viewSize.width) / cols.toFloat()
                val cellH = (rect.height * viewSize.height) / rows.toFloat()
                val leftOrigin = rect.left * viewSize.width
                val topOrigin = rect.top * viewSize.height

                // Subtle corner badges on modified tiles
                tilesCfg.tiles.forEach { (key, cell) ->
                    if (cell.treatment == TileTreatment.ORIGINAL) return@forEach
                    val parsed = InteractiveTilesLogic.parseTileKey(key) ?: return@forEach
                    val (c, r) = parsed
                    if (c !in 0 until cols || r !in 0 until rows) return@forEach
                    val bx = leftOrigin + (c + 1) * cellW - 7.dp.toPx()
                    val by = topOrigin + r * cellH + 7.dp.toPx()
                    val badgeColor = when (cell.treatment) {
                        TileTreatment.FLAT_COLOR -> Color(cell.flatColorArgb)
                        TileTreatment.FILTER -> ArtpertureColors.AccentAmber
                        TileTreatment.ORIGINAL -> Color.Transparent
                    }
                    drawCircle(color = Color.Black.copy(alpha = 0.65f), radius = 4.5.dp.toPx(), center = Offset(bx, by))
                    drawCircle(color = badgeColor, radius = 3.dp.toPx(), center = Offset(bx, by))
                }

                // Crisp AccentAmber selection frame on active tile
                selectedTileKey?.let { selKey ->
                    val parsed = InteractiveTilesLogic.parseTileKey(selKey)
                    if (parsed != null && parsed.first in 0 until cols && parsed.second in 0 until rows) {
                        val tl = Offset(leftOrigin + parsed.first * cellW, topOrigin + parsed.second * cellH)
                        drawRect(
                            color = Color.Black.copy(alpha = 0.55f),
                            topLeft = tl,
                            size = Size(cellW, cellH),
                            style = Stroke(width = 4.dp.toPx()),
                        )
                        drawRect(
                            color = ArtpertureColors.AccentAmber,
                            topLeft = tl,
                            size = Size(cellW, cellH),
                            style = Stroke(width = 2.5.dp.toPx()),
                        )
                    }
                }
            }
        }

        // Top-left zoom reset pill whenever zoomed in
        if (zoomScale > 1.03f) {
            Surface(
                onClick = {
                    zoomScale = 1f
                    panNormX = 0f
                    panNormY = 0f
                    renderer.setZoomPan(1f, 0f, 0f)
                    glViewHolder[0]?.requestRender()
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.76f),
            ) {
                Text(
                    text = "${(zoomScale * 10f).roundToInt() / 10f}x • Reset",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArtpertureColors.AccentAmber,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        if (isComparingOriginal) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.72f),
            ) {
                Text(
                    text = "ORIGINAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        } else if (maskTool != MaskTool.NONE) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.72f),
            ) {
                Text(
                    text = when {
                        maskTool == MaskTool.BRUSH && maskAddMode -> "BRUSH: ADD (+) • PINCH TO ZOOM"
                        maskTool == MaskTool.BRUSH -> "BRUSH: SUBTRACT (-) • PINCH TO ZOOM"
                        polygonPoints.size >= 3 -> "DRAG POINTS • TAP 1ST TO CLOSE"
                        else -> "TAP POINTS • DRAG TO MOVE • PINCH ZOOM"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = ArtpertureColors.AccentAmber,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }

        val hasInteractiveHandles = maskTool == MaskTool.NONE && effects.any { eff ->
            eff is VortexSwirlConfig ||
                eff is ClothWarpConfig ||
                eff is SandevistanConfig ||
                eff is SpatialSlashConfig ||
                eff is SingularityConfig ||
                (eff is ShatteredGlassConfig && eff.mode != ShatteredGlassMode.FLAT) ||
                (eff is PortalRippleConfig && eff.shapeMode != PortalShapeMode.MASK_REGION) ||
                (eff is MirrorDimensionConfig && eff.mode == MirrorDimensionMode.KALEIDOSCOPE) ||
                (eff is ImpactFramesConfig && eff.speedLines > 0.01f) ||
                (eff is ConstructivismConfig && eff.beamIntensity > 0.01f) ||
                (eff is MangaConfig && eff.speedLines > 0.01f) ||
                eff is SlitScanConfig ||
                eff is InteractiveTilesConfig
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxSize()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            if (hasInteractiveHandles) {
                Surface(
                    shape = CircleShape,
                    color = ArtpertureColors.SurfaceElevated.copy(alpha = 0.85f),
                ) {
                    IconButton(
                        onClick = onToggleHandles,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = if (showHandles) Icons.Default.CenterFocusStrong else Icons.Default.CenterFocusWeak,
                            contentDescription = if (showHandles) "Hide handles" else "Show handles",
                            tint = if (showHandles) ArtpertureColors.AccentAmber else ArtpertureColors.TextSecondary,
                        )
                    }
                }
            } else {
                Spacer(Modifier.size(40.dp))
            }

            Surface(
                shape = CircleShape,
                color = if (isComparingOriginal) ArtpertureColors.AccentAmber else ArtpertureColors.SurfaceElevated.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(44.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onComparingChanged(true)
                                try {
                                    awaitRelease()
                                } finally {
                                    onComparingChanged(false)
                                }
                            }
                        )
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Compare,
                        contentDescription = "Hold to compare original",
                        tint = if (isComparingOriginal) Color.Black else ArtpertureColors.TextPrimary,
                    )
                }
            }
        }
    }
}

private fun uvToPx(u: Float, v: Float, rect: NormalizedRect, size: IntSize): Offset =
    Offset(
        (rect.left + u * rect.width) * size.width,
        (rect.top + v * rect.height) * size.height,
    )

private fun zoomedRectFor(
    bitmap: Bitmap,
    size: IntSize,
    zoom: Float,
    panX: Float,
    panY: Float,
): NormalizedRect {
    val base = PreviewGlRenderer.computeFittedRect(bitmap.width, bitmap.height, size.width, size.height)
    return PreviewGlRenderer.applyZoomPan(base, zoom, panX, panY)
}

private fun toImageUv(
    pos: Offset,
    rect: NormalizedRect,
    viewSize: IntSize,
    clampInside: Boolean = false,
    edgePad: Float = 0.02f,
): Pair<Float, Float>? {
    if (viewSize.width <= 0 || viewSize.height <= 0 || rect.width <= 0f || rect.height <= 0f) return null
    val nx = (pos.x / viewSize.width - rect.left) / rect.width
    val ny = (pos.y / viewSize.height - rect.top) / rect.height
    if (!clampInside && (nx < 0f || nx > 1f || ny < 0f || ny > 1f)) return null
    return nx.coerceIn(edgePad, 1f - edgePad) to ny.coerceIn(edgePad, 1f - edgePad)
}

private fun findNearestPolygonVertex(
    pos: Offset,
    pts: List<Pair<Float, Float>>,
    rect: NormalizedRect,
    viewSize: IntSize,
    maxRadiusPx: Float,
): Int {
    var bestIdx = -1
    var bestDist = maxRadiusPx
    pts.forEachIndexed { idx, (ux, uy) ->
        val p = uvToPx(ux, uy, rect, viewSize)
        val d = hypot(pos.x - p.x, pos.y - p.y)
        if (d < bestDist) {
            bestDist = d
            bestIdx = idx
        }
    }
    return bestIdx
}

private fun findNearestClothHandle(
    pos: Offset,
    cloth: ClothWarpConfig,
    rect: NormalizedRect,
    viewSize: IntSize,
    maxRadiusPx: Float,
): Pair<Int, Int>? {
    var best: Pair<Int, Int>? = null
    var bestDist = maxRadiusPx
    cloth.points.forEachIndexed { idx, pt ->
        val grabPx = uvToPx(pt.grabX, pt.grabY, rect, viewSize)
        val dGrab = hypot(pos.x - grabPx.x, pos.y - grabPx.y)
        if (dGrab < bestDist) {
            bestDist = dGrab
            best = idx to 0
        }
        if (cloth.mode == ClothWarpMode.PULL_SWATH || cloth.mode == ClothWarpMode.BEZIER_CURVE) {
            val pullPx = uvToPx(pt.pullX, pt.pullY, rect, viewSize)
            val dPull = hypot(pos.x - pullPx.x, pos.y - pullPx.y)
            if (dPull < bestDist) {
                bestDist = dPull
                best = idx to 1
            }
        }
        if (cloth.mode == ClothWarpMode.BEZIER_CURVE) {
            val ctrlPx = uvToPx(pt.ctrlX, pt.ctrlY, rect, viewSize)
            val dCtrl = hypot(pos.x - ctrlPx.x, pos.y - ctrlPx.y)
            if (dCtrl < bestDist) {
                bestDist = dCtrl
                best = idx to 2
            }
            val ctrl2Px = uvToPx(pt.ctrl2X, pt.ctrl2Y, rect, viewSize)
            val dCtrl2 = hypot(pos.x - ctrl2Px.x, pos.y - ctrl2Px.y)
            if (dCtrl2 < bestDist) {
                bestDist = dCtrl2
                best = idx to 3
            }
        }
    }
    return best
}

private fun findNearestAnchor(
    pos: Offset,
    vortex: VortexSwirlConfig,
    rect: NormalizedRect,
    viewSize: IntSize,
    maxRadiusPx: Float,
): Int {
    var bestIdx = -1
    var bestDist = maxRadiusPx
    vortex.anchors.forEachIndexed { idx, anchor ->
        val p = uvToPx(anchor.cx, anchor.cy, rect, viewSize)
        val d = hypot(pos.x - p.x, pos.y - p.y)
        if (d < bestDist) {
            bestDist = d
            bestIdx = idx
        }
    }
    return bestIdx
}

private fun findNearestShatterImpact(
    pos: Offset,
    shatter: ShatteredGlassConfig,
    rect: NormalizedRect,
    viewSize: IntSize,
    maxRadiusPx: Float,
): Int {
    val impacts = shatter.impactPoints.ifEmpty { listOf(ShatterImpactPoint(shatter.impactX, shatter.impactY)) }
    var bestIdx = -1
    var bestDist = maxRadiusPx
    impacts.forEachIndexed { idx, pt ->
        val p = uvToPx(pt.x, pt.y, rect, viewSize)
        val d = hypot(pos.x - p.x, pos.y - p.y)
        if (d < bestDist) {
            bestDist = d
            bestIdx = idx
        }
    }
    return bestIdx
}

private fun findNearestSandevistanHandle(
    pos: Offset,
    sande: SandevistanConfig,
    rect: NormalizedRect,
    viewSize: IntSize,
    maxRadiusPx: Float,
): Int {
    var bestIdx = -1
    var bestDist = maxRadiusPx
    sande.curvePoints.forEachIndexed { idx, pt ->
        val p = uvToPx(pt.x, pt.y, rect, viewSize)
        val d = hypot(pos.x - p.x, pos.y - p.y)
        if (d < bestDist) {
            bestDist = d
            bestIdx = idx
        }
    }
    return bestIdx
}

private fun findNearestSlashEndpoint(
    pos: Offset,
    slash: SpatialSlashConfig,
    rect: NormalizedRect,
    viewSize: IntSize,
    maxRadiusPx: Float,
): Pair<Int, Boolean>? {
    var best: Pair<Int, Boolean>? = null
    var bestDist = maxRadiusPx
    slash.slashes.forEachIndexed { idx, line ->
        val p1 = uvToPx(line.x1, line.y1, rect, viewSize)
        val d1 = hypot(pos.x - p1.x, pos.y - p1.y)
        if (d1 < bestDist) {
            bestDist = d1
            best = idx to true
        }
        val p2 = uvToPx(line.x2, line.y2, rect, viewSize)
        val d2 = hypot(pos.x - p2.x, pos.y - p2.y)
        if (d2 < bestDist) {
            bestDist = d2
            best = idx to false
        }
    }
    return best
}

private fun findNearestSingularity(
    pos: Offset,
    sing: SingularityConfig,
    rect: NormalizedRect,
    viewSize: IntSize,
    maxRadiusPx: Float,
): Int {
    var bestIdx = -1
    var bestDist = maxRadiusPx
    sing.anchors.forEachIndexed { idx, anchor ->
        val p = uvToPx(anchor.x, anchor.y, rect, viewSize)
        val d = hypot(pos.x - p.x, pos.y - p.y)
        if (d < bestDist) {
            bestDist = d
            bestIdx = idx
        }
    }
    return bestIdx
}

private data class SlitOverlayGeom(
    val centerPx: Offset,
    val rotHandlePx: Offset,
    val lineStart: Offset,
    val lineEnd: Offset,
)

private fun slitScanOverlayGeometry(
    slit: SlitScanConfig,
    bmp: Bitmap,
    rect: NormalizedRect,
    viewSize: IntSize,
): SlitOverlayGeom {
    val minDim = minOf(bmp.width, bmp.height).coerceAtLeast(1).toFloat()
    val ax = bmp.width / minDim
    val ay = bmp.height / minDim
    val angleDeg = when (slit.direction) {
        SlitScanDirection.VERTICAL -> 0f
        SlitScanDirection.HORIZONTAL -> 90f
        SlitScanDirection.CUSTOM -> slit.angleDeg
    }
    val angleRad = Math.toRadians(angleDeg.toDouble()).toFloat()
    val axisX = cos(angleRad)
    val axisY = sin(angleRad)
    val perpX = -axisY
    val perpY = axisX
    val span = (abs(axisX) * ax + abs(axisY) * ay).coerceAtLeast(1e-4f)

    val centerApX = axisX * ((slit.scanOffset - 0.5f) * span)
    val centerApY = axisY * ((slit.scanOffset - 0.5f) * span)
    val centerU = (centerApX / ax + 0.5f).coerceIn(0f, 1f)
    val centerV = (centerApY / ay + 0.5f).coerceIn(0f, 1f)
    val centerPx = uvToPx(centerU, centerV, rect, viewSize)

    val rotApX = centerApX + perpX * 0.28f
    val rotApY = centerApY + perpY * 0.28f
    val rotPx = uvToPx((rotApX / ax + 0.5f).coerceIn(0.02f, 0.98f), (rotApY / ay + 0.5f).coerceIn(0.02f, 0.98f), rect, viewSize)

    val halfLen = maxOf(ax, ay) * 0.65f
    val s1U = ((centerApX - perpX * halfLen) / ax + 0.5f).coerceIn(0f, 1f)
    val s1V = ((centerApY - perpY * halfLen) / ay + 0.5f).coerceIn(0f, 1f)
    val s2U = ((centerApX + perpX * halfLen) / ax + 0.5f).coerceIn(0f, 1f)
    val s2V = ((centerApY + perpY * halfLen) / ay + 0.5f).coerceIn(0f, 1f)

    return SlitOverlayGeom(
        centerPx = centerPx,
        rotHandlePx = rotPx,
        lineStart = uvToPx(s1U, s1V, rect, viewSize),
        lineEnd = uvToPx(s2U, s2V, rect, viewSize),
    )
}

private fun slitScanHandlePoints(
    slit: SlitScanConfig,
    bmp: Bitmap,
    rect: NormalizedRect,
    viewSize: IntSize,
): Pair<Offset, Offset> {
    val g = slitScanOverlayGeometry(slit, bmp, rect, viewSize)
    return g.centerPx to g.rotHandlePx
}
