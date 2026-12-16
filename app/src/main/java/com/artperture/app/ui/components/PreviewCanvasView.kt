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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.artperture.app.gl.NormalizedRect
import com.artperture.app.gl.PreviewGlRenderer
import com.artperture.app.model.ConstructivismConfig
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.MaskData
import com.artperture.app.model.ShatteredGlassConfig
import com.artperture.app.model.ShatteredGlassMode
import com.artperture.app.model.VortexSwirlConfig
import com.artperture.app.ui.theme.ArtpertureColors
import kotlin.math.hypot

@Composable
fun PreviewCanvasView(
    bitmap: Bitmap?,
    maskData: MaskData?,
    layerMapData: MaskData?,
    effects: List<EffectConfig>,
    isComparingOriginal: Boolean,
    showHandles: Boolean,
    onComparingChanged: (Boolean) -> Unit,
    onToggleHandles: () -> Unit,
    onAddSwirlAnchor: (Float, Float) -> Unit,
    onMoveSwirlAnchor: (Int, Float, Float) -> Unit,
    onRemoveSwirlAnchor: (Int) -> Unit,
    onMoveFocalPoint: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val renderer = remember(context) { PreviewGlRenderer(context) }
    val glViewHolder = remember { arrayOfNulls<GLSurfaceView>(1) }
    val uploadedBitmapRef = remember { arrayOfNulls<Bitmap>(1) }
    val uploadedMaskRef = remember { arrayOfNulls<MaskData>(1) }
    val uploadedLayerMapRef = remember { arrayOfNulls<MaskData>(1) }

    DisposableEffect(renderer) {
        onDispose {
            glViewHolder[0]?.queueEvent { renderer.release() }
        }
    }

    val latestBitmap by rememberUpdatedState(bitmap)
    val latestEffects by rememberUpdatedState(effects)
    val latestShowHandles by rememberUpdatedState(showHandles)
    val latestCompare by rememberUpdatedState(isComparingOriginal)
    val latestAddAnchor by rememberUpdatedState(onAddSwirlAnchor)
    val latestMoveAnchor by rememberUpdatedState(onMoveSwirlAnchor)
    val latestRemoveAnchor by rememberUpdatedState(onRemoveSwirlAnchor)
    val latestMoveFocal by rememberUpdatedState(onMoveFocalPoint)

    val hitRadiusPx = with(LocalDensity.current) { 28.dp.toPx() }
    var activeDragAnchorIndex by remember { mutableIntStateOf(-1) }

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
                if (maskData != uploadedMaskRef[0]) {
                    uploadedMaskRef[0] = maskData
                    renderer.setMask(maskData)
                }
                if (layerMapData != uploadedLayerMapRef[0]) {
                    uploadedLayerMapRef[0] = layerMapData
                    renderer.setLayerMap(layerMapData)
                }
                renderer.updateState(effects, isComparingOriginal)
                view.requestRender()
            },
        )

        // Interactive overlay aligned to the aspect-fitted image rect
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(hitRadiusPx) {
                    detectTapGestures(
                        onTap = { tap ->
                            if (!latestShowHandles || latestCompare) return@detectTapGestures
                            val bmp = latestBitmap ?: return@detectTapGestures
                            val rect = fittedRectFor(bmp, size)
                            val uv = toImageUv(tap, rect, size) ?: return@detectTapGestures

                            val vortex = latestEffects.filterIsInstance<VortexSwirlConfig>().firstOrNull()
                            if (vortex != null) {
                                val hitIdx = findNearestAnchor(tap, vortex, rect, size, hitRadiusPx)
                                if (hitIdx < 0) {
                                    latestAddAnchor(uv.first, uv.second)
                                }
                            } else if (latestEffects.any {
                                    (it is ConstructivismConfig && it.beamIntensity > 0.01f) ||
                                        (it is ShatteredGlassConfig && it.mode == ShatteredGlassMode.RADIAL)
                                }
                            ) {
                                latestMoveFocal(uv.first, uv.second)
                            }
                        },
                        onDoubleTap = { tap ->
                            if (!latestShowHandles || latestCompare) return@detectTapGestures
                            val bmp = latestBitmap ?: return@detectTapGestures
                            val vortex = latestEffects.filterIsInstance<VortexSwirlConfig>().firstOrNull()
                                ?: return@detectTapGestures
                            val rect = fittedRectFor(bmp, size)
                            val hitIdx = findNearestAnchor(tap, vortex, rect, size, hitRadiusPx)
                            if (hitIdx >= 0) {
                                latestRemoveAnchor(hitIdx)
                            }
                        },
                    )
                }
                .pointerInput(hitRadiusPx) {
                    detectDragGestures(
                        onDragStart = { start ->
                            activeDragAnchorIndex = -1
                            if (!latestShowHandles || latestCompare) return@detectDragGestures
                            val bmp = latestBitmap ?: return@detectDragGestures
                            val rect = fittedRectFor(bmp, size)
                            val vortex = latestEffects.filterIsInstance<VortexSwirlConfig>().firstOrNull()
                            if (vortex != null) {
                                activeDragAnchorIndex = findNearestAnchor(start, vortex, rect, size, hitRadiusPx * 1.3f)
                            }
                        },
                        onDragEnd = { activeDragAnchorIndex = -1 },
                        onDragCancel = { activeDragAnchorIndex = -1 },
                        onDrag = { change, _ ->
                            if (!latestShowHandles || latestCompare) return@detectDragGestures
                            val bmp = latestBitmap ?: return@detectDragGestures
                            val rect = fittedRectFor(bmp, size)
                            val uv = toImageUv(change.position, rect, size, clampInside = true)
                                ?: return@detectDragGestures

                            if (activeDragAnchorIndex >= 0) {
                                change.consume()
                                latestMoveAnchor(activeDragAnchorIndex, uv.first, uv.second)
                            } else if (latestEffects.any {
                                    (it is ConstructivismConfig && it.beamIntensity > 0.01f) ||
                                        (it is ShatteredGlassConfig && it.mode == ShatteredGlassMode.RADIAL)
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
            if (!showHandles || isComparingOriginal) return@Canvas
            val rect = fittedRectFor(bmp, IntSize(size.width.toInt(), size.height.toInt()))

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

            val construct = effects.filterIsInstance<ConstructivismConfig>().firstOrNull()
            val shattered = effects.filterIsInstance<ShatteredGlassConfig>().firstOrNull()
            val focalNormalized: Pair<Float, Float>? = when {
                construct != null && construct.beamIntensity > 0.01f -> construct.focalX to construct.focalY
                shattered != null && shattered.mode == ShatteredGlassMode.RADIAL -> shattered.impactX to shattered.impactY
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
        }

        val hasInteractiveHandles = effects.any { eff ->
            eff is VortexSwirlConfig ||
                (eff is ConstructivismConfig && eff.beamIntensity > 0.01f) ||
                (eff is ShatteredGlassConfig && eff.mode == ShatteredGlassMode.RADIAL)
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

private fun fittedRectFor(bitmap: Bitmap, size: IntSize): NormalizedRect =
    PreviewGlRenderer.computeFittedRect(bitmap.width, bitmap.height, size.width, size.height)

private fun toImageUv(
    pos: Offset,
    rect: NormalizedRect,
    viewSize: IntSize,
    clampInside: Boolean = false,
): Pair<Float, Float>? {
    if (viewSize.width <= 0 || viewSize.height <= 0 || rect.width <= 0f || rect.height <= 0f) {
        return null
    }
    val nx = (pos.x / viewSize.width - rect.left) / rect.width
    val ny = (pos.y / viewSize.height - rect.top) / rect.height
    if (!clampInside && (nx < 0f || nx > 1f || ny < 0f || ny > 1f)) return null
    return nx.coerceIn(0.02f, 0.98f) to ny.coerceIn(0.02f, 0.98f)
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
