package com.artperture.app.ui.components

import android.graphics.Bitmap
import android.opengl.GLSurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.artperture.app.gl.NormalizedRect
import com.artperture.app.gl.PreviewGlRenderer
import com.artperture.app.model.AppliedFilterStage
import com.artperture.app.model.ClothWarpConfig
import com.artperture.app.model.ClothWarpMode
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.MangaConfig
import com.artperture.app.model.MaskData
import com.artperture.app.model.MaskOverlayColor
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.ShatteredGlassMode
import com.artperture.app.model.VortexSwirlConfig
import com.artperture.app.ui.MaskTool
import com.artperture.app.ui.theme.ArtpertureColors
import kotlin.math.hypot

@Composable
fun PreviewCanvasView(
    bitmap: Bitmap?,
    maskData: MaskData?,
    overlayMaskData: MaskData?,
    layerMapData: MaskData?,
    appliedStages: List<AppliedFilterStage>,
    effects: List<EffectConfig>,
    selectedClothPointIndex: Int,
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
    modifier: Modifier = Modifier,
) {
    val appContext = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember(appContext) { PreviewGlRenderer(appContext) }
    val glViewHolder = remember { arrayOfNulls<GLSurfaceView>(1) }
    val uploadedBitmapRef = remember { arrayOfNulls<Bitmap>(1) }
    val uploadedMaskRef = remember { arrayOfNulls<MaskData>(1) }
    val uploadedLayerMapRef = remember { arrayOfNulls<MaskData>(1) }

    DisposableEffect(lifecycleOwner, renderer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewHolder[0]?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewHolder[0]?.onPause()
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

    val latestBitmap by rememberUpdatedState(bitmap)
    val latestEffects by rememberUpdatedState(effects)
    val latestShowHandles by rememberUpdatedState(showHandles)
    val latestCompare by rememberUpdatedState(isComparingOriginal)
    val latestMaskTool by rememberUpdatedState(maskTool)
    val latestPolygonPoints by rememberUpdatedState(polygonPoints)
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

    val hitRadiusPx = with(LocalDensity.current) { 28.dp.toPx() }
    var activeDragAnchorIndex by remember { mutableIntStateOf(-1) }
    var activeClothPointIndex by remember { mutableIntStateOf(-1) }
    var activeClothIsGrab by remember { mutableStateOf(true) }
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
                renderer.updateState(appliedStages, effects, isComparingOriginal)
                view.requestRender()
            },
        )

        // Interactive overlay aligned to the aspect-fitted image rect
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(hitRadiusPx, maskTool, maskAddMode) {
                    detectTapGestures(
                        onTap = { tap ->
                            if (latestCompare) return@detectTapGestures
                            val bmp = latestBitmap ?: return@detectTapGestures
                            val rect = fittedRectFor(bmp, size)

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
                                        val firstPx = Offset(
                                            (rect.left + pts.first().first * rect.width) * size.width,
                                            (rect.top + pts.first().second * rect.height) * size.height,
                                        )
                                        if (hypot(tap.x - firstPx.x, tap.y - firstPx.y) <= hitRadiusPx) {
                                            latestApplyPoly()
                                            return@detectTapGestures
                                        }
                                    }
                                    val uv = toImageUv(tap, rect, size, edgePad = 0f) ?: return@detectTapGestures
                                    latestAddPolyPt(uv.first, uv.second)
                                    return@detectTapGestures
                                }
                                MaskTool.NONE -> Unit
                            }

                            if (!latestShowHandles) return@detectTapGestures
                            val uv = toImageUv(tap, rect, size) ?: return@detectTapGestures

                            val vortex = latestEffects.filterIsInstance<VortexSwirlConfig>().firstOrNull()
                            val cloth = latestEffects.filterIsInstance<ClothWarpConfig>().firstOrNull()
                            if (vortex != null) {
                                val hitIdx = findNearestAnchor(tap, vortex, rect, size, hitRadiusPx)
                                if (hitIdx < 0) {
                                    latestAddAnchor(uv.first, uv.second)
                                }
                            } else if (cloth != null) {
                                val hit = findNearestClothHandle(tap, cloth, rect, size, hitRadiusPx)
                                if (hit != null) {
                                    latestSelectCloth(hit.first)
                                } else {
                                    latestAddCloth(uv.first, uv.second)
                                }
                            } else if (latestEffects.any {
                                    (it is ConstructivismConfig && it.beamIntensity > 0.01f) ||
                                        (it is ShatteredGlassConfig && it.mode == ShatteredGlassMode.RADIAL) ||
                                        (it is MangaConfig && it.speedLines > 0.01f)
                                }
                            ) {
                                latestMoveFocal(uv.first, uv.second)
                            }
                        },
                        onDoubleTap = if (maskTool == MaskTool.NONE) {
                            { tap ->
                                if (!latestShowHandles || latestCompare) {
                                    return@detectTapGestures
                                }
                                val bmp = latestBitmap ?: return@detectTapGestures
                                val rect = fittedRectFor(bmp, size)
                                val vortex = latestEffects.filterIsInstance<VortexSwirlConfig>().firstOrNull()
                                if (vortex != null) {
                                    val hitIdx = findNearestAnchor(tap, vortex, rect, size, hitRadiusPx)
                                    if (hitIdx >= 0) {
                                        latestRemoveAnchor(hitIdx)
                                    }
                                    return@detectTapGestures
                                }
                                val cloth = latestEffects.filterIsInstance<ClothWarpConfig>().firstOrNull()
                                if (cloth != null && cloth.points.size > 1) {
                                    val hit = findNearestClothHandle(tap, cloth, rect, size, hitRadiusPx)
                                    if (hit != null) {
                                        latestRemoveCloth(hit.first)
                                    }
                                }
                            }
                        } else {
                            null
                        },
                    )
                }
                .pointerInput(hitRadiusPx, maskTool, maskAddMode) {
                    detectDragGestures(
                        onDragStart = { start ->
                            activeDragAnchorIndex = -1
                            activeClothPointIndex = -1
                            if (latestCompare) return@detectDragGestures
                            val bmp = latestBitmap ?: return@detectDragGestures
                            val rect = fittedRectFor(bmp, size)

                            if (latestMaskTool == MaskTool.BRUSH) {
                                val uv = toImageUv(start, rect, size, clampInside = true, edgePad = 0f)
                                    ?: return@detectDragGestures
                                brushCursorPos = start
                                lastBrushUv = uv
                                latestBeginStroke()
                                latestPaintSegment(uv.first, uv.second, uv.first, uv.second)
                                return@detectDragGestures
                            }
                            if (latestMaskTool != MaskTool.NONE || !latestShowHandles) return@detectDragGestures

                            val vortex = latestEffects.filterIsInstance<VortexSwirlConfig>().firstOrNull()
                            val cloth = latestEffects.filterIsInstance<ClothWarpConfig>().firstOrNull()
                            if (vortex != null) {
                                activeDragAnchorIndex = findNearestAnchor(start, vortex, rect, size, hitRadiusPx * 1.3f)
                            } else if (cloth != null) {
                                val hit = findNearestClothHandle(start, cloth, rect, size, hitRadiusPx * 1.45f)
                                if (hit != null) {
                                    activeClothPointIndex = hit.first
                                    activeClothIsGrab = hit.second
                                    latestSelectCloth(hit.first)
                                }
                            }
                        },
                        onDragEnd = {
                            activeDragAnchorIndex = -1
                            activeClothPointIndex = -1
                            brushCursorPos = null
                            lastBrushUv = null
                        },
                        onDragCancel = {
                            activeDragAnchorIndex = -1
                            activeClothPointIndex = -1
                            brushCursorPos = null
                            lastBrushUv = null
                        },
                        onDrag = { change, _ ->
                            if (latestCompare) return@detectDragGestures
                            val bmp = latestBitmap ?: return@detectDragGestures
                            val rect = fittedRectFor(bmp, size)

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
                            if (latestMaskTool != MaskTool.NONE || !latestShowHandles) return@detectDragGestures

                            val uv = toImageUv(change.position, rect, size, clampInside = true)
                                ?: return@detectDragGestures

                            if (activeDragAnchorIndex >= 0) {
                                change.consume()
                                latestMoveAnchor(activeDragAnchorIndex, uv.first, uv.second)
                            } else if (activeClothPointIndex >= 0) {
                                change.consume()
                                latestMoveCloth(activeClothPointIndex, activeClothIsGrab, uv.first, uv.second)
                            } else if (latestEffects.any {
                                    (it is ConstructivismConfig && it.beamIntensity > 0.01f) ||
                                        (it is ShatteredGlassConfig && it.mode == ShatteredGlassMode.RADIAL) ||
                                        (it is MangaConfig && it.speedLines > 0.01f)
                                }
                            ) {
                                change.consume()
                                latestMoveFocal(uv.first, uv.second)
                            }
                        },
                    )
                },
        ) {
            val bmp = bitmap ?: return@Canvas
            if (isComparingOriginal) return@Canvas
            val rect = fittedRectFor(bmp, IntSize(size.width.toInt(), size.height.toInt()))
            val tintComposeColor = Color(overlayColor.argb)

            // Live brush cursor ring while dragging in Brush Mask Edit mode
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

            // Live Point-to-Point polygon path & vertices
            if (maskTool == MaskTool.POLYGON && polygonPoints.isNotEmpty()) {
                val screenPts = polygonPoints.map { (ux, uy) ->
                    Offset(
                        (rect.left + ux * rect.width) * size.width,
                        (rect.top + uy * rect.height) * size.height,
                    )
                }
                val path = Path().apply {
                    moveTo(screenPts.first().x, screenPts.first().y)
                    for (i in 1 until screenPts.size) {
                        lineTo(screenPts[i].x, screenPts[i].y)
                    }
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
                    val dotR = if (isStartCloseTarget) 8.dp.toPx() else 5.dp.toPx()
                    drawCircle(color = Color.Black.copy(alpha = 0.7f), radius = dotR + 2.dp.toPx(), center = pt)
                    drawCircle(
                        color = if (isStartCloseTarget) ArtpertureColors.AccentAmber else tintComposeColor,
                        radius = dotR,
                        center = pt,
                    )
                    if (isStartCloseTarget) {
                        drawCircle(
                            color = Color.White,
                            radius = dotR + 4.dp.toPx(),
                            center = pt,
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    }
                }
            }

            if (maskTool != MaskTool.NONE || !showHandles) return@Canvas

            val vortex = effects.filterIsInstance<VortexSwirlConfig>().firstOrNull()
            if (vortex != null) {
                vortex.anchors.forEach { anchor ->
                    val px = (rect.left + anchor.cx * rect.width) * size.width
                    val py = (rect.top + anchor.cy * rect.height) * size.height
                    val center = Offset(px, py)
                    val color = if (anchor.strength >= 0f) {
                        ArtpertureColors.AccentAmber
                    } else {
                        Color(0xFF56B4E9)
                    }
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.55f),
                        radius = 12.dp.toPx(),
                        center = center,
                    )
                    drawCircle(
                        color = color,
                        radius = 10.dp.toPx(),
                        center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.dp.toPx(),
                        center = center,
                    )
                }
            }

            // Cloth Warp multi-point Grab & Pull (or Radial) handles
            val cloth = effects.filterIsInstance<ClothWarpConfig>().firstOrNull()
            if (cloth != null) {
                cloth.points.forEachIndexed { idx, pt ->
                    val isSelected = idx == selectedClothPointIndex
                    val grab = Offset(
                        (rect.left + pt.grabX * rect.width) * size.width,
                        (rect.top + pt.grabY * rect.height) * size.height,
                    )
                    if (cloth.mode == ClothWarpMode.PULL_SWATH) {
                        val pull = Offset(
                            (rect.left + pt.pullX * rect.width) * size.width,
                            (rect.top + pt.pullY * rect.height) * size.height,
                        )
                        drawLine(
                            color = if (isSelected) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.45f),
                            start = grab,
                            end = pull,
                            strokeWidth = if (isSelected) 2.2.dp.toPx() else 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
                        )
                        // Pull handle (Crimson pull direction)
                        drawCircle(color = Color.Black.copy(alpha = 0.6f), radius = 13.dp.toPx(), center = pull, style = Stroke(width = 3.dp.toPx()))
                        drawCircle(color = ArtpertureColors.AccentCrimson, radius = 11.dp.toPx(), center = pull, style = Stroke(width = 2.dp.toPx()))
                        drawLine(color = Color.White, start = Offset(pull.x - 5.dp.toPx(), pull.y), end = Offset(pull.x + 5.dp.toPx(), pull.y), strokeWidth = 1.5.dp.toPx())
                        drawLine(color = Color.White, start = Offset(pull.x, pull.y - 5.dp.toPx()), end = Offset(pull.x, pull.y + 5.dp.toPx()), strokeWidth = 1.5.dp.toPx())
                    } else {
                        // Radial outer pinch indicator ring
                        drawCircle(
                            color = ArtpertureColors.AccentCrimson.copy(alpha = if (isSelected) 0.85f else 0.45f),
                            radius = 18.dp.toPx(),
                            center = grab,
                            style = Stroke(width = 1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
                        )
                    }
                    // Grab / center handle (Amber)
                    drawCircle(color = Color.Black.copy(alpha = 0.6f), radius = 13.dp.toPx(), center = grab)
                    drawCircle(color = ArtpertureColors.AccentAmber, radius = 10.dp.toPx(), center = grab, style = Stroke(width = 2.5.dp.toPx()))
                    drawCircle(color = ArtpertureColors.AccentAmber, radius = 4.dp.toPx(), center = grab)
                    if (isSelected) {
                        drawCircle(
                            color = Color.White,
                            radius = 15.dp.toPx(),
                            center = grab,
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    }
                }
            }

            val construct = effects.filterIsInstance<ConstructivismConfig>().firstOrNull()
            val shattered = effects.filterIsInstance<ShatteredGlassConfig>().firstOrNull()
            val manga = effects.filterIsInstance<MangaConfig>().firstOrNull()
            val focalNormalized: Pair<Float, Float>? = when {
                construct != null && construct.beamIntensity > 0.01f -> construct.focalX to construct.focalY
                shattered != null && shattered.mode == ShatteredGlassMode.RADIAL -> shattered.impactX to shattered.impactY
                manga != null && manga.speedLines > 0.01f -> manga.focusX to manga.focusY
                else -> null
            }
            if (focalNormalized != null) {
                val fx = (rect.left + focalNormalized.first * rect.width) * size.width
                val fy = (rect.top + focalNormalized.second * rect.height) * size.height
                val center = Offset(fx, fy)
                val r = 14.dp.toPx()
                drawCircle(
                    color = Color.Black.copy(alpha = 0.5f),
                    radius = r + 2.dp.toPx(),
                    center = center,
                    style = Stroke(width = 3.dp.toPx()),
                )
                drawCircle(
                    color = ArtpertureColors.AccentCrimson,
                    radius = r,
                    center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )
                drawLine(
                    color = Color.White,
                    start = Offset(fx - 7.dp.toPx(), fy),
                    end = Offset(fx + 7.dp.toPx(), fy),
                    strokeWidth = 1.5.dp.toPx(),
                )
                drawLine(
                    color = Color.White,
                    start = Offset(fx, fy - 7.dp.toPx()),
                    end = Offset(fx, fy + 7.dp.toPx()),
                    strokeWidth = 1.5.dp.toPx(),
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
                        maskTool == MaskTool.BRUSH && maskAddMode -> "BRUSH: ADD (+)"
                        maskTool == MaskTool.BRUSH -> "BRUSH: SUBTRACT (-)"
                        polygonPoints.size >= 3 -> "TAP START POINT OR APPLY SHAPE"
                        else -> "POINT-TO-POINT: TAP VERTICES"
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
                (eff is ConstructivismConfig && eff.beamIntensity > 0.01f) ||
                (eff is ShatteredGlassConfig && eff.mode == ShatteredGlassMode.RADIAL) ||
                (eff is MangaConfig && eff.speedLines > 0.01f)
        }

        // Bottom overlay buttons: handle visibility (left, when applicable) and hold-to-compare (right)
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
                            imageVector = if (showHandles) {
                                Icons.Default.CenterFocusStrong
                            } else {
                                Icons.Default.CenterFocusWeak
                            },
                            contentDescription = if (showHandles) "Hide handles" else "Show handles",
                            tint = if (showHandles) ArtpertureColors.AccentAmber else ArtpertureColors.TextSecondary,
                        )
                    }
                }
            } else {
                androidx.compose.foundation.layout.Spacer(Modifier.size(40.dp))
            }

            Surface(
                shape = CircleShape,
                color = if (isComparingOriginal) {
                    ArtpertureColors.AccentAmber
                } else {
                    ArtpertureColors.SurfaceElevated.copy(alpha = 0.85f)
                },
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

private fun fittedRectFor(bitmap: Bitmap, size: IntSize): NormalizedRect =
    PreviewGlRenderer.computeFittedRect(bitmap.width, bitmap.height, size.width, size.height)

private fun toImageUv(
    pos: Offset,
    rect: NormalizedRect,
    viewSize: IntSize,
    clampInside: Boolean = false,
    edgePad: Float = 0.02f,
): Pair<Float, Float>? {
    if (viewSize.width <= 0 || viewSize.height <= 0 || rect.width <= 0f || rect.height <= 0f) {
        return null
    }
    val nx = (pos.x / viewSize.width - rect.left) / rect.width
    val ny = (pos.y / viewSize.height - rect.top) / rect.height
    if (!clampInside && (nx < 0f || nx > 1f || ny < 0f || ny > 1f)) return null
    return nx.coerceIn(edgePad, 1f - edgePad) to ny.coerceIn(edgePad, 1f - edgePad)
}

private fun findNearestClothHandle(
    pos: Offset,
    cloth: ClothWarpConfig,
    rect: NormalizedRect,
    viewSize: IntSize,
    maxRadiusPx: Float,
): Pair<Int, Boolean>? {
    var best: Pair<Int, Boolean>? = null
    var bestDist = maxRadiusPx
    cloth.points.forEachIndexed { idx, pt ->
        val grabPx = uvToPx(pt.grabX, pt.grabY, rect, viewSize)
        val dGrab = hypot(pos.x - grabPx.x, pos.y - grabPx.y)
        if (dGrab < bestDist) {
            bestDist = dGrab
            best = idx to true
        }
        if (cloth.mode == ClothWarpMode.PULL_SWATH) {
            val pullPx = uvToPx(pt.pullX, pt.pullY, rect, viewSize)
            val dPull = hypot(pos.x - pullPx.x, pos.y - pullPx.y)
            if (dPull < bestDist) {
                bestDist = dPull
                best = idx to false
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
        val ax = (rect.left + anchor.cx * rect.width) * viewSize.width
        val ay = (rect.top + anchor.cy * rect.height) * viewSize.height
        val d = hypot(pos.x - ax, pos.y - ay)
        if (d < bestDist) {
            bestDist = d
            bestIdx = idx
        }
    }
    return bestIdx
}
