package com.artperture.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.artperture.app.model.ArcanePaintConfig
import com.artperture.app.model.AsciiCharset
import com.artperture.app.model.AsciiColorMode
import com.artperture.app.model.AsciiMatrixConfig
import com.artperture.app.model.CelAnime90sConfig
import com.artperture.app.model.CelComicConfig
import com.artperture.app.model.ClothWarpLayerOrder
import com.artperture.app.model.CurvePoint
import com.artperture.app.model.CyberpsychosisConfig
import com.artperture.app.model.CyberpsychosisPalette
import com.artperture.app.model.EffectConfig
import com.artperture.app.model.FrozenWindowConfig
import com.artperture.app.model.ImpactFrameStyle
import com.artperture.app.model.ImpactFramesConfig
import com.artperture.app.model.JoJoPalette
import com.artperture.app.model.JoJoStyleConfig
import com.artperture.app.model.MirrorDimensionConfig
import com.artperture.app.model.MirrorDimensionMode
import com.artperture.app.model.MobAuraConfig
import com.artperture.app.model.PhantomThiefConfig
import com.artperture.app.model.PortalRippleConfig
import com.artperture.app.model.PortalRippleMode
import com.artperture.app.model.PortalShapeMode
import com.artperture.app.model.Ps1RetroConfig
import com.artperture.app.model.RainWindowConfig
import com.artperture.app.model.SandevistanConfig
import com.artperture.app.model.SandevistanGradientPreset
import com.artperture.app.model.SingularityConfig
import com.artperture.app.model.SlitExtrudeSide
import com.artperture.app.model.SlitScanConfig
import com.artperture.app.model.SlitScanDirection
import com.artperture.app.model.SlitScanMode
import com.artperture.app.model.SpatialSlashConfig
import com.artperture.app.model.SpiderVerseConfig
import com.artperture.app.ui.theme.ArtpertureColors
import kotlin.math.roundToInt

private val SWATCH_COLORS = listOf(
    0xFF0A0A0EL,
    0xFFFDFDFEL,
    0xFFD91E2AL,
    0xFF38BDF8L,
    0xFFA855F7L,
    0xFF22C55EL,
    0xFFFACC15L,
    0xFFF97316L,
    0xFFEC4899L,
    0xFF2563EBL,
)

@Composable
fun V2ColorSwatchRow(
    label: String,
    selectedArgb: Long,
    onSelect: (Long) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextPrimary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SWATCH_COLORS, key = { "${label}_$it" }, contentType = { "swatch" }) { argb ->
                val isSel = argb == selectedArgb
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (isSel) 2.2.dp else 1.dp,
                            color = if (isSel) ArtpertureColors.AccentAmber else Color.White.copy(alpha = 0.35f),
                            shape = CircleShape,
                        )
                        .clickable { onSelect(argb) },
                )
            }
        }
    }
}

@Composable
private fun V2Slider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextPrimary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.AccentAmber)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ArtpertureColors.AccentAmber,
                activeTrackColor = ArtpertureColors.AccentAmber,
                inactiveTrackColor = ArtpertureColors.SurfaceElevated,
            ),
        )
    }
}

@Composable
fun V2EffectAdjustControls(
    effects: List<EffectConfig>,
    onMutate: ((EffectConfig) -> EffectConfig) -> Unit,
) {
    effects.filterIsInstance<SandevistanConfig>().firstOrNull()?.let { cfg ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = cfg.layerOrder == ClothWarpLayerOrder.UNDER_UNMASKED,
                onClick = { onMutate { if (it is SandevistanConfig) it.copy(layerOrder = ClothWarpLayerOrder.UNDER_UNMASKED) else it } },
                label = { Text("Under Subject") },
            )
            FilterChip(
                selected = cfg.layerOrder == ClothWarpLayerOrder.OVER_UNMASKED,
                onClick = { onMutate { if (it is SandevistanConfig) it.copy(layerOrder = ClothWarpLayerOrder.OVER_UNMASKED) else it } },
                label = { Text("Over Subject") },
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SandevistanGradientPreset.entries, key = { it.name }, contentType = { "sande_grad" }) { preset ->
                FilterChip(
                    selected = cfg.gradientPreset == preset,
                    onClick = { onMutate { if (it is SandevistanConfig) it.copy(gradientPreset = preset) else it } },
                    label = {
                        Text(
                            when (preset) {
                                SandevistanGradientPreset.EDGERUNNERS -> "Edgerunners"
                                SandevistanGradientPreset.CYBER_NEON -> "Cyber Neon"
                                SandevistanGradientPreset.SOLAR_FLARE -> "Solar"
                                SandevistanGradientPreset.CUSTOM -> "Custom"
                            }
                        )
                    },
                )
            }
        }
        if (cfg.gradientPreset == SandevistanGradientPreset.CUSTOM) {
            V2ColorSwatchRow("Tail Color", cfg.colorStartArgb) { c ->
                onMutate { if (it is SandevistanConfig) it.copy(colorStartArgb = c) else it }
            }
            V2ColorSwatchRow("Mid Color", cfg.colorMidArgb) { c ->
                onMutate { if (it is SandevistanConfig) it.copy(colorMidArgb = c) else it }
            }
            V2ColorSwatchRow("Lead Color", cfg.colorEndArgb) { c ->
                onMutate { if (it is SandevistanConfig) it.copy(colorEndArgb = c) else it }
            }
        }
        V2Slider("Afterimages", "${cfg.trailCount}", cfg.trailCount.toFloat(), 3f..14f) { v ->
            onMutate { if (it is SandevistanConfig) it.copy(trailCount = v.roundToInt()) else it }
        }
        V2Slider("Trail Fade", "${(cfg.fadeStrength * 100).roundToInt()}%", cfg.fadeStrength, 0f..1f) { v ->
            onMutate { if (it is SandevistanConfig) it.copy(fadeStrength = v) else it }
        }
        V2Slider("Outline Glow", "${(cfg.outlineGlow * 100).roundToInt()}%", cfg.outlineGlow, 0f..1f) { v ->
            onMutate { if (it is SandevistanConfig) it.copy(outlineGlow = v) else it }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (cfg.curvePoints.size < SandevistanConfig.MAX_CURVE_POINTS) {
                OutlinedButton(
                    onClick = {
                        onMutate {
                            if (it is SandevistanConfig && it.curvePoints.size < SandevistanConfig.MAX_CURVE_POINTS) {
                                val pts = it.curvePoints.toMutableList()
                                val a = pts[pts.size - 2]
                                val b = pts.last()
                                val mid = CurvePoint(((a.x + b.x) * 0.5f).coerceIn(0.08f, 0.92f), ((a.y + b.y) * 0.5f - 0.10f).coerceIn(0.08f, 0.92f))
                                pts.add(pts.lastIndex, mid)
                                it.copy(curvePoints = pts)
                            } else it
                        }
                    },
                ) { Text("+ Add Curve Bend (${cfg.curvePoints.size}/${SandevistanConfig.MAX_CURVE_POINTS})") }
            }
            if (cfg.curvePoints.size > 3) {
                TextButton(
                    onClick = {
                        onMutate {
                            if (it is SandevistanConfig && it.curvePoints.size > 3) {
                                val pts = it.curvePoints.toMutableList()
                                pts.removeAt(pts.lastIndex - 1)
                                it.copy(curvePoints = pts)
                            } else it
                        }
                    },
                ) { Text("Remove Bend") }
            }
        }
        Text(
            text = "Mask Subject in Layers tab, then drag curve points on canvas for S-curves",
            style = MaterialTheme.typography.bodySmall,
            color = ArtpertureColors.TextSecondary,
        )
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is SandevistanConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<CyberpsychosisConfig>().firstOrNull()?.let { cfg ->
        var showAdvancedCyber by remember { mutableStateOf(false) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CyberpsychosisPalette.entries.forEach { pal ->
                FilterChip(
                    selected = cfg.palette == pal,
                    onClick = { onMutate { if (it is CyberpsychosisConfig) it.copy(palette = pal) else it } },
                    label = {
                        Text(
                            when (pal) {
                                CyberpsychosisPalette.LUCY_NEON -> "Neon Split"
                                CyberpsychosisPalette.CHROME_RED -> "Chrome Red"
                                CyberpsychosisPalette.ORIGINAL_GHOST -> "Original"
                            }
                        )
                    },
                )
            }
        }
        V2Slider("Echoes", "${cfg.echoCount}", cfg.echoCount.toFloat(), 2f..6f) { v ->
            onMutate { if (it is CyberpsychosisConfig) it.copy(echoCount = v.roundToInt()) else it }
        }
        V2Slider("Echo Spread", "${(cfg.spread * 500).roundToInt()}%", cfg.spread, 0.02f..0.18f) { v ->
            onMutate { if (it is CyberpsychosisConfig) it.copy(spread = v) else it }
        }
        V2Slider("Liquid Warp", "${(cfg.warpAmount * 100).roundToInt()}%", cfg.warpAmount, 0f..1f) { v ->
            onMutate { if (it is CyberpsychosisConfig) it.copy(warpAmount = v) else it }
        }
        V2Slider("Neon Edges", "${(cfg.neonEdgeStrength * 100).roundToInt()}%", cfg.neonEdgeStrength, 0f..1f) { v ->
            onMutate { if (it is CyberpsychosisConfig) it.copy(neonEdgeStrength = v) else it }
        }
        TextButton(onClick = { showAdvancedCyber = !showAdvancedCyber }) {
            Text(
                text = if (showAdvancedCyber) "Hide Advanced" else "Advanced Controls",
                color = ArtpertureColors.AccentAmber,
            )
        }
        if (showAdvancedCyber) {
            V2Slider("Subject Clarity", "${(cfg.subjectClarity * 100).roundToInt()}%", cfg.subjectClarity, 0f..1f) { v ->
                onMutate { if (it is CyberpsychosisConfig) it.copy(subjectClarity = v) else it }
            }
            V2Slider("Glitch Intensity", "${(cfg.glitchIntensity * 100).roundToInt()}%", cfg.glitchIntensity, 0f..1f) { v ->
                onMutate { if (it is CyberpsychosisConfig) it.copy(glitchIntensity = v) else it }
            }
            V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
                onMutate { if (it is CyberpsychosisConfig) it.copy(opacity = v) else it }
            }
        }
    }

    effects.filterIsInstance<SpatialSlashConfig>().firstOrNull()?.let { cfg ->
        var showAdvancedSlash by remember { mutableStateOf(false) }
        V2ColorSwatchRow("Slash Color", cfg.seamColorArgb) { c ->
            onMutate { if (it is SpatialSlashConfig) it.copy(seamColorArgb = c) else it }
        }
        V2Slider("Tear Opening", "${(cfg.tearOpen * 100).roundToInt()}%", cfg.tearOpen, 0f..1f) { v ->
            onMutate { if (it is SpatialSlashConfig) it.copy(tearOpen = v) else it }
        }
        V2Slider("Cleave Offset", "${(cfg.offsetAmount * 100).roundToInt()}%", cfg.offsetAmount, 0f..1f) { v ->
            onMutate { if (it is SpatialSlashConfig) it.copy(offsetAmount = v) else it }
        }
        V2Slider("Fracture Seam", "${(cfg.seamWidth * 100).roundToInt()}%", cfg.seamWidth, 0f..1f) { v ->
            onMutate { if (it is SpatialSlashConfig) it.copy(seamWidth = v) else it }
        }
        V2Slider("Seam Glow", "${(cfg.glowIntensity * 100).roundToInt()}%", cfg.glowIntensity, 0f..1f) { v ->
            onMutate { if (it is SpatialSlashConfig) it.copy(glowIntensity = v) else it }
        }
        TextButton(onClick = { showAdvancedSlash = !showAdvancedSlash }) {
            Text(
                text = if (showAdvancedSlash) "Hide Advanced" else "Advanced Controls",
                color = ArtpertureColors.AccentAmber,
            )
        }
        if (showAdvancedSlash) {
            V2Slider("Edge Irregularity", "${(cfg.edgeIrregularity * 100).roundToInt()}%", cfg.edgeIrregularity, 0f..1f) { v ->
                onMutate { if (it is SpatialSlashConfig) it.copy(edgeIrregularity = v) else it }
            }
            V2Slider("Void Depth", "${(cfg.voidDepth * 100).roundToInt()}%", cfg.voidDepth, 0f..1f) { v ->
                onMutate { if (it is SpatialSlashConfig) it.copy(voidDepth = v) else it }
            }
            V2Slider("Chromatic Fringe", "${(cfg.chromaticFringe * 100).roundToInt()}%", cfg.chromaticFringe, 0f..1f) { v ->
                onMutate { if (it is SpatialSlashConfig) it.copy(chromaticFringe = v) else it }
            }
            V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
                onMutate { if (it is SpatialSlashConfig) it.copy(opacity = v) else it }
            }
        }
        Text(
            text = "Drag slash endpoints • Tap canvas to add (up to 4) • Double-tap endpoint to remove",
            style = MaterialTheme.typography.bodySmall,
            color = ArtpertureColors.TextSecondary,
        )
    }

    effects.filterIsInstance<SingularityConfig>().firstOrNull()?.let { cfg ->
        V2Slider("Gravity Pull", "${(cfg.pullStrength * 100).roundToInt()}%", cfg.pullStrength, 0f..1f) { v ->
            onMutate { if (it is SingularityConfig) it.copy(pullStrength = v) else it }
        }
        V2Slider("Spiral Twist", "${(cfg.twistStrength * 100).roundToInt()}%", cfg.twistStrength, 0f..1f) { v ->
            onMutate { if (it is SingularityConfig) it.copy(twistStrength = v) else it }
        }
        V2Slider("Event Horizon", "${(cfg.eventHorizon * 100).roundToInt()}%", cfg.eventHorizon, 0f..1f) { v ->
            onMutate { if (it is SingularityConfig) it.copy(eventHorizon = v) else it }
        }
        V2Slider("Einstein Ring", "${(cfg.einsteinRing * 100).roundToInt()}%", cfg.einsteinRing, 0f..1f) { v ->
            onMutate { if (it is SingularityConfig) it.copy(einsteinRing = v) else it }
        }
        V2Slider("Chromatic Fringe", "${(cfg.chromaticFringe * 100).roundToInt()}%", cfg.chromaticFringe, 0f..1f) { v ->
            onMutate { if (it is SingularityConfig) it.copy(chromaticFringe = v) else it }
        }
        Text(
            text = "Tap canvas to add singularities (up to 6) • Drag to move • Double-tap to remove",
            style = MaterialTheme.typography.bodySmall,
            color = ArtpertureColors.TextSecondary,
        )
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is SingularityConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<PortalRippleConfig>().firstOrNull()?.let { cfg ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PortalShapeMode.entries.forEach { shape ->
                FilterChip(
                    selected = cfg.shapeMode == shape,
                    onClick = { onMutate { if (it is PortalRippleConfig) it.copy(shapeMode = shape) else it } },
                    label = {
                        Text(
                            when (shape) {
                                PortalShapeMode.MASK_REGION -> "Custom Mask"
                                PortalShapeMode.RECT_FRAME -> "Rect Frame"
                                PortalShapeMode.CIRCLE_FRAME -> "Circle"
                            }
                        )
                    },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = cfg.rippleMode == PortalRippleMode.LIQUID_RINGS,
                onClick = { onMutate { if (it is PortalRippleConfig) it.copy(rippleMode = PortalRippleMode.LIQUID_RINGS) else it } },
                label = { Text("Liquid Ripples") },
            )
            FilterChip(
                selected = cfg.rippleMode == PortalRippleMode.DOMAIN_SWIRL,
                onClick = { onMutate { if (it is PortalRippleConfig) it.copy(rippleMode = PortalRippleMode.DOMAIN_SWIRL) else it } },
                label = { Text("Domain Swirl") },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (cfg.invertPortal) "Invert: Warping Outside" else "Invert (off = Warp Inside)",
                style = MaterialTheme.typography.labelMedium,
                color = ArtpertureColors.TextPrimary,
            )
            Switch(
                checked = cfg.invertPortal,
                onCheckedChange = { inv -> onMutate { if (it is PortalRippleConfig) it.copy(invertPortal = inv) else it } },
            )
        }
        if (cfg.shapeMode != PortalShapeMode.MASK_REGION) {
            V2Slider("Frame Width", "${(cfg.frameWidth * 100).roundToInt()}%", cfg.frameWidth, 0.16f..0.90f) { v ->
                onMutate { if (it is PortalRippleConfig) it.copy(frameWidth = v) else it }
            }
            if (cfg.shapeMode == PortalShapeMode.RECT_FRAME) {
                V2Slider("Frame Height", "${(cfg.frameHeight * 100).roundToInt()}%", cfg.frameHeight, 0.16f..0.90f) { v ->
                    onMutate { if (it is PortalRippleConfig) it.copy(frameHeight = v) else it }
                }
            }
        }
        V2Slider("Ripple Frequency", "${(cfg.rippleFrequency * 100).roundToInt()}%", cfg.rippleFrequency, 0f..1f) { v ->
            onMutate { if (it is PortalRippleConfig) it.copy(rippleFrequency = v) else it }
        }
        V2Slider("Warp Strength", "${(cfg.warpStrength * 100).roundToInt()}%", cfg.warpStrength, 0f..1f) { v ->
            onMutate { if (it is PortalRippleConfig) it.copy(warpStrength = v) else it }
        }
        V2Slider("Refraction", "${(cfg.refraction * 100).roundToInt()}%", cfg.refraction, 0f..1f) { v ->
            onMutate { if (it is PortalRippleConfig) it.copy(refraction = v) else it }
        }
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is PortalRippleConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<MirrorDimensionConfig>().firstOrNull()?.let { cfg ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = cfg.mode == MirrorDimensionMode.SHARD_TESSELLATION,
                onClick = { onMutate { if (it is MirrorDimensionConfig) it.copy(mode = MirrorDimensionMode.SHARD_TESSELLATION) else it } },
                label = { Text("Glass Shards") },
            )
            FilterChip(
                selected = cfg.mode == MirrorDimensionMode.KALEIDOSCOPE,
                onClick = { onMutate { if (it is MirrorDimensionConfig) it.copy(mode = MirrorDimensionMode.KALEIDOSCOPE) else it } },
                label = { Text("Kaleidoscope") },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = cfg.layerOrder == ClothWarpLayerOrder.UNDER_UNMASKED,
                onClick = { onMutate { if (it is MirrorDimensionConfig) it.copy(layerOrder = ClothWarpLayerOrder.UNDER_UNMASKED) else it } },
                label = { Text("Under Subject") },
            )
            FilterChip(
                selected = cfg.layerOrder == ClothWarpLayerOrder.OVER_UNMASKED,
                onClick = { onMutate { if (it is MirrorDimensionConfig) it.copy(layerOrder = ClothWarpLayerOrder.OVER_UNMASKED) else it } },
                label = { Text("Over Subject") },
            )
        }
        if (cfg.mode == MirrorDimensionMode.KALEIDOSCOPE) {
            V2Slider("Fold Count", "${cfg.foldCount.roundToInt()}", cfg.foldCount, 3f..16f) { v ->
                onMutate { if (it is MirrorDimensionConfig) it.copy(foldCount = v) else it }
            }
        } else {
            V2Slider("Shard Density", "${cfg.cellDensity.roundToInt()}", cfg.cellDensity, 4f..20f) { v ->
                onMutate { if (it is MirrorDimensionConfig) it.copy(cellDensity = v) else it }
            }
        }
        V2Slider("Plane Tilt", "${(cfg.tiltAmount * 100).roundToInt()}%", cfg.tiltAmount, 0f..1f) { v ->
            onMutate { if (it is MirrorDimensionConfig) it.copy(tiltAmount = v) else it }
        }
        V2Slider("Refraction", "${(cfg.refraction * 100).roundToInt()}%", cfg.refraction, 0f..1f) { v ->
            onMutate { if (it is MirrorDimensionConfig) it.copy(refraction = v) else it }
        }
        V2Slider("Bevel Glint", "${(cfg.bevelHighlight * 100).roundToInt()}%", cfg.bevelHighlight, 0f..1f) { v ->
            onMutate { if (it is MirrorDimensionConfig) it.copy(bevelHighlight = v) else it }
        }
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is MirrorDimensionConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<ImpactFramesConfig>().firstOrNull()?.let { cfg ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = cfg.style == ImpactFrameStyle.VERTICAL_SLASH,
                onClick = { onMutate { if (it is ImpactFramesConfig) it.copy(style = ImpactFrameStyle.VERTICAL_SLASH) else it } },
                label = { Text("Vertical Slash") },
            )
            FilterChip(
                selected = cfg.style == ImpactFrameStyle.CROSS_BURST,
                onClick = { onMutate { if (it is ImpactFramesConfig) it.copy(style = ImpactFrameStyle.CROSS_BURST) else it } },
                label = { Text("Cross Burst") },
            )
        }
        V2Slider("Contrast Threshold", "${(cfg.threshold * 100).roundToInt()}%", cfg.threshold, 0.15f..0.85f) { v ->
            onMutate { if (it is ImpactFramesConfig) it.copy(threshold = v) else it }
        }
        V2Slider("Bloom & Ring Flare", "${(cfg.invertHighlights * 100).roundToInt()}%", cfg.invertHighlights, 0f..1f) { v ->
            onMutate { if (it is ImpactFramesConfig) it.copy(invertHighlights = v) else it }
        }
        V2Slider("Burst / Beam Power", "${(cfg.speedLines * 100).roundToInt()}%", cfg.speedLines, 0f..1f) { v ->
            onMutate { if (it is ImpactFramesConfig) it.copy(speedLines = v) else it }
        }
        V2Slider("Scratch Density", "${(cfg.lineDensity * 100).roundToInt()}%", cfg.lineDensity, 0f..1f) { v ->
            onMutate { if (it is ImpactFramesConfig) it.copy(lineDensity = v) else it }
        }
        V2ColorSwatchRow("Ink", cfg.inkColorArgb) { c ->
            onMutate { if (it is ImpactFramesConfig) it.copy(inkColorArgb = c) else it }
        }
        V2ColorSwatchRow("Paper", cfg.paperColorArgb) { c ->
            onMutate { if (it is ImpactFramesConfig) it.copy(paperColorArgb = c) else it }
        }
        V2ColorSwatchRow("Accent", cfg.accentColorArgb) { c ->
            onMutate { if (it is ImpactFramesConfig) it.copy(accentColorArgb = c) else it }
        }
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is ImpactFramesConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<JoJoStyleConfig>().firstOrNull()?.let { cfg ->
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(JoJoPalette.entries, key = { it.name }, contentType = { "jojo_pal" }) { pal ->
                FilterChip(
                    selected = cfg.palette == pal,
                    onClick = { onMutate { if (it is JoJoStyleConfig) it.copy(palette = pal) else it } },
                    label = {
                        Text(
                            when (pal) {
                                JoJoPalette.ORIGINAL -> "Original"
                                JoJoPalette.MORIOH_POP -> "Morioh"
                                JoJoPalette.STARDUST_CRIMSON -> "Stardust"
                                JoJoPalette.GOLDEN_WIND -> "Golden Wind"
                            }
                        )
                    },
                )
            }
        }
        V2Slider("Bold Ink", "${(cfg.inkWeight * 100).roundToInt()}%", cfg.inkWeight, 0f..1f) { v ->
            onMutate { if (it is JoJoStyleConfig) it.copy(inkWeight = v) else it }
        }
        V2Slider("Araki Hatching", "${(cfg.hatchDensity * 100).roundToInt()}%", cfg.hatchDensity, 0f..1f) { v ->
            onMutate { if (it is JoJoStyleConfig) it.copy(hatchDensity = v) else it }
        }
        V2Slider("Dramatic Contrast", "${(cfg.contrastBoost * 100).roundToInt()}%", cfg.contrastBoost, 0f..1f) { v ->
            onMutate { if (it is JoJoStyleConfig) it.copy(contrastBoost = v) else it }
        }
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is JoJoStyleConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<CelAnime90sConfig>().firstOrNull()?.let { cfg ->
        V2Slider("Cel Bands", "${cfg.celBands.roundToInt()}", cfg.celBands, 3f..8f) { v ->
            onMutate { if (it is CelAnime90sConfig) it.copy(celBands = v) else it }
        }
        V2Slider("35mm Halation", "${(cfg.halationGlow * 100).roundToInt()}%", cfg.halationGlow, 0f..1f) { v ->
            onMutate { if (it is CelAnime90sConfig) it.copy(halationGlow = v) else it }
        }
        V2Slider("Ink Weight", "${(cfg.inkSoftness * 100).roundToInt()}%", cfg.inkSoftness, 0f..1f) { v ->
            onMutate { if (it is CelAnime90sConfig) it.copy(inkSoftness = v) else it }
        }
        V2Slider("Film Grain", "${(cfg.filmGrain * 100).roundToInt()}%", cfg.filmGrain, 0f..1f) { v ->
            onMutate { if (it is CelAnime90sConfig) it.copy(filmGrain = v) else it }
        }
        V2Slider("Chroma Fringe", "${(cfg.chromaFringe * 100).roundToInt()}%", cfg.chromaFringe, 0f..1f) { v ->
            onMutate { if (it is CelAnime90sConfig) it.copy(chromaFringe = v) else it }
        }
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is CelAnime90sConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<MobAuraConfig>().firstOrNull()?.let { cfg ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = cfg.prismaticAura,
                onClick = { onMutate { if (it is MobAuraConfig) it.copy(prismaticAura = true) else it } },
                label = { Text("Prismatic Crystal") },
            )
            FilterChip(
                selected = !cfg.prismaticAura,
                onClick = { onMutate { if (it is MobAuraConfig) it.copy(prismaticAura = false) else it } },
                label = { Text("Radiant Outline") },
            )
        }
        V2Slider("Aura Width", "${(cfg.auraThickness * 100).roundToInt()}%", cfg.auraThickness, 0f..1f) { v ->
            onMutate { if (it is MobAuraConfig) it.copy(auraThickness = v) else it }
        }
        V2Slider("Aura Intensity", "${(cfg.sketchDarkness * 100).roundToInt()}%", cfg.sketchDarkness, 0f..1f) { v ->
            onMutate { if (it is MobAuraConfig) it.copy(sketchDarkness = v) else it }
        }
        V2Slider("Crystal / Flicker", "${(cfg.auraJitter * 100).roundToInt()}%", cfg.auraJitter, 0f..1f) { v ->
            onMutate { if (it is MobAuraConfig) it.copy(auraJitter = v) else it }
        }
        Text(
            text = "Tip: Select Subject or Custom mask in Layers tab to wrap the aura tightly around your subject",
            style = MaterialTheme.typography.bodySmall,
            color = ArtpertureColors.TextSecondary,
        )
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is MobAuraConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<PhantomThiefConfig>().firstOrNull()?.let { cfg ->
        V2ColorSwatchRow("Accent Color", cfg.accentColorArgb) { c ->
            onMutate { if (it is PhantomThiefConfig) it.copy(accentColorArgb = c) else it }
        }
        V2Slider("Shadow Cutout", "${(cfg.shadowCut * 100).roundToInt()}%", cfg.shadowCut, 0.15f..0.65f) { v ->
            onMutate { if (it is PhantomThiefConfig) it.copy(shadowCut = v) else it }
        }
        V2Slider("Highlight Cutout", "${(cfg.highlightCut * 100).roundToInt()}%", cfg.highlightCut, 0.45f..0.90f) { v ->
            onMutate { if (it is PhantomThiefConfig) it.copy(highlightCut = v) else it }
        }
        V2Slider("Halftone Density", "${(cfg.halftoneScale * 100).roundToInt()}%", cfg.halftoneScale, 0f..1f) { v ->
            onMutate { if (it is PhantomThiefConfig) it.copy(halftoneScale = v) else it }
        }
        V2Slider("Ink Cutout", "${(cfg.inkEdge * 100).roundToInt()}%", cfg.inkEdge, 0f..1f) { v ->
            onMutate { if (it is PhantomThiefConfig) it.copy(inkEdge = v) else it }
        }
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is PhantomThiefConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<Ps1RetroConfig>().firstOrNull()?.let { cfg ->
        V2Slider("Pixel Grid", "${cfg.pixelResolution.roundToInt()}p", cfg.pixelResolution, 140f..480f) { v ->
            onMutate { if (it is Ps1RetroConfig) it.copy(pixelResolution = v) else it }
        }
        V2Slider("Color Depth", "${(cfg.colorBits * 3f).roundToInt()}-bit", cfg.colorBits, 3f..6f) { v ->
            onMutate { if (it is Ps1RetroConfig) it.copy(colorBits = v) else it }
        }
        V2Slider("Ordered Dither", "${(cfg.ditherStrength * 100).roundToInt()}%", cfg.ditherStrength, 0f..1f) { v ->
            onMutate { if (it is Ps1RetroConfig) it.copy(ditherStrength = v) else it }
        }
        V2Slider("Retro Fog", "${(cfg.fogDensity * 100).roundToInt()}%", cfg.fogDensity, 0f..1f) { v ->
            onMutate { if (it is Ps1RetroConfig) it.copy(fogDensity = v) else it }
        }
        V2Slider("Desaturation", "${(cfg.desaturation * 100).roundToInt()}%", cfg.desaturation, 0f..1f) { v ->
            onMutate { if (it is Ps1RetroConfig) it.copy(desaturation = v) else it }
        }
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is Ps1RetroConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<CelComicConfig>().firstOrNull()?.let { cfg ->
        V2Slider("Ink Outlines", "${(cfg.inkWeight * 100).roundToInt()}%", cfg.inkWeight, 0f..1f) { v ->
            onMutate { if (it is CelComicConfig) it.copy(inkWeight = v) else it }
        }
        V2Slider("Color Bands", "${cfg.colorBands.roundToInt()}", cfg.colorBands, 3f..8f) { v ->
            onMutate { if (it is CelComicConfig) it.copy(colorBands = v) else it }
        }
        V2Slider("Shadow Hatching", "${(cfg.hatchShadows * 100).roundToInt()}%", cfg.hatchShadows, 0f..1f) { v ->
            onMutate { if (it is CelComicConfig) it.copy(hatchShadows = v) else it }
        }
        V2Slider("Color Pop", "${(cfg.saturationPreserve * 100).roundToInt()}%", cfg.saturationPreserve, 0f..1f) { v ->
            onMutate { if (it is CelComicConfig) it.copy(saturationPreserve = v) else it }
        }
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is CelComicConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<SpiderVerseConfig>().firstOrNull()?.let { cfg ->
        V2Slider("CMYK Misalignment", "${(cfg.cmykOffset * 100).roundToInt()}%", cfg.cmykOffset, 0f..1f) { v ->
            onMutate { if (it is SpiderVerseConfig) it.copy(cmykOffset = v) else it }
        }
        V2Slider("Ben-Day Highlights", "${(cfg.benDayScale * 100).roundToInt()}%", cfg.benDayScale, 0f..1f) { v ->
            onMutate { if (it is SpiderVerseConfig) it.copy(benDayScale = v) else it }
        }
        V2Slider("Shadow Cross-Hatch", "${(cfg.shadowHatch * 100).roundToInt()}%", cfg.shadowHatch, 0f..1f) { v ->
            onMutate { if (it is SpiderVerseConfig) it.copy(shadowHatch = v) else it }
        }
        V2Slider("Ink Outline", "${(cfg.inkOutline * 100).roundToInt()}%", cfg.inkOutline, 0f..1f) { v ->
            onMutate { if (it is SpiderVerseConfig) it.copy(inkOutline = v) else it }
        }
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is SpiderVerseConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<ArcanePaintConfig>().firstOrNull()?.let { cfg ->
        V2Slider("Brush Radius", "${"%.1f".format(cfg.brushRadius)}", cfg.brushRadius, 2.0f..7.5f) { v ->
            onMutate { if (it is ArcanePaintConfig) it.copy(brushRadius = v) else it }
        }
        V2Slider("Edge Crispness", "${(cfg.edgeCrispness * 100).roundToInt()}%", cfg.edgeCrispness, 0f..1f) { v ->
            onMutate { if (it is ArcanePaintConfig) it.copy(edgeCrispness = v) else it }
        }
        V2Slider("Canvas Grain", "${(cfg.canvasGrain * 100).roundToInt()}%", cfg.canvasGrain, 0f..1f) { v ->
            onMutate { if (it is ArcanePaintConfig) it.copy(canvasGrain = v) else it }
        }
        V2Slider("Painterly Rim", "${(cfg.rimLight * 100).roundToInt()}%", cfg.rimLight, 0f..1f) { v ->
            onMutate { if (it is ArcanePaintConfig) it.copy(rimLight = v) else it }
        }
        V2Slider("Teal & Orange Grade", "${(cfg.tealOrangeGrade * 100).roundToInt()}%", cfg.tealOrangeGrade, 0f..1f) { v ->
            onMutate { if (it is ArcanePaintConfig) it.copy(tealOrangeGrade = v) else it }
        }
        Spacer(Modifier.height(2.dp))
        V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
            onMutate { if (it is ArcanePaintConfig) it.copy(opacity = v) else it }
        }
    }

    effects.filterIsInstance<SlitScanConfig>().firstOrNull()?.let { cfg ->
        var showAdv by remember { mutableStateOf(false) }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SlitScanMode.entries, key = { it.name }) { mode ->
                FilterChip(
                    selected = cfg.mode == mode,
                    onClick = { onMutate { if (it is SlitScanConfig) it.copy(mode = mode) else it } },
                    label = {
                        Text(
                            when (mode) {
                                SlitScanMode.EXTRUSION -> "Ribbon Extrude"
                                SlitScanMode.TIME_SLICE -> "Time-Slice"
                                SlitScanMode.ECHO_SLIT -> "Echo Slit"
                            }
                        )
                    },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SlitScanDirection.entries.forEach { dir ->
                FilterChip(
                    selected = cfg.direction == dir,
                    onClick = { onMutate { if (it is SlitScanConfig) it.copy(direction = dir) else it } },
                    label = {
                        Text(
                            when (dir) {
                                SlitScanDirection.VERTICAL -> "Vertical"
                                SlitScanDirection.HORIZONTAL -> "Horizontal"
                                SlitScanDirection.CUSTOM -> "Custom"
                            }
                        )
                    },
                )
            }
        }
        if (cfg.direction == SlitScanDirection.CUSTOM) {
            V2Slider("Scan Angle", "${cfg.angleDeg.roundToInt()}°", cfg.angleDeg, 0f..360f) { v ->
                onMutate { if (it is SlitScanConfig) it.copy(angleDeg = v) else it }
            }
        }
        V2Slider("Scan Position", "${(cfg.scanOffset * 100).roundToInt()}%", cfg.scanOffset, 0.05f..0.95f) { v ->
            onMutate { if (it is SlitScanConfig) it.copy(scanOffset = v) else it }
        }
        V2Slider("Slit Width", "${(cfg.slitWidth * 100).roundToInt()}%", cfg.slitWidth, 0.02f..0.75f) { v ->
            onMutate { if (it is SlitScanConfig) it.copy(slitWidth = v) else it }
        }
        V2Slider("Distortion", "${(cfg.distortion * 100).roundToInt()}%", cfg.distortion, 0f..1f) { v ->
            onMutate { if (it is SlitScanConfig) it.copy(distortion = v) else it }
        }
        V2AdvancedToggle(showAdv) { showAdv = !showAdv }
        if (showAdv) {
            if (cfg.mode == SlitScanMode.EXTRUSION) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SlitExtrudeSide.entries, key = { it.name }) { side ->
                        FilterChip(
                            selected = cfg.extrudeSide == side,
                            onClick = { onMutate { if (it is SlitScanConfig) it.copy(extrudeSide = side) else it } },
                            label = {
                                Text(
                                    when (side) {
                                        SlitExtrudeSide.AFTER_SLIT -> "After Slit"
                                        SlitExtrudeSide.BEFORE_SLIT -> "Before Slit"
                                        SlitExtrudeSide.BOTH_SIDES -> "Both Sides"
                                    }
                                )
                            },
                        )
                    }
                }
            } else {
                V2Slider("Sampling Slices", "${cfg.sliceCount}", cfg.sliceCount.toFloat(), 4f..64f) { v ->
                    onMutate { if (it is SlitScanConfig) it.copy(sliceCount = v.roundToInt()) else it }
                }
            }
            V2Slider("Edge Softness", "${(cfg.edgeSoftness * 100).roundToInt()}%", cfg.edgeSoftness, 0f..1f) { v ->
                onMutate { if (it is SlitScanConfig) it.copy(edgeSoftness = v) else it }
            }
            V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
                onMutate { if (it is SlitScanConfig) it.copy(opacity = v) else it }
            }
        }
    }

    effects.filterIsInstance<RainWindowConfig>().firstOrNull()?.let { cfg ->
        var showAdv by remember { mutableStateOf(false) }
        V2Slider("Rain Density", "${(cfg.density * 100).roundToInt()}%", cfg.density, 0.15f..1f) { v ->
            onMutate { if (it is RainWindowConfig) it.copy(density = v) else it }
        }
        V2Slider("Droplet Size", "${(cfg.dropletSize * 100).roundToInt()}%", cfg.dropletSize, 0.25f..1f) { v ->
            onMutate { if (it is RainWindowConfig) it.copy(dropletSize = v) else it }
        }
        V2Slider("Streak Length", "${(cfg.streakLength * 100).roundToInt()}%", cfg.streakLength, 0f..1f) { v ->
            onMutate { if (it is RainWindowConfig) it.copy(streakLength = v) else it }
        }
        V2Slider("Glass Fog", "${(cfg.glassFog * 100).roundToInt()}%", cfg.glassFog, 0f..1f) { v ->
            onMutate { if (it is RainWindowConfig) it.copy(glassFog = v) else it }
        }
        V2Slider("Refraction", "${(cfg.refraction * 100).roundToInt()}%", cfg.refraction, 0f..1f) { v ->
            onMutate { if (it is RainWindowConfig) it.copy(refraction = v) else it }
        }
        V2AdvancedToggle(showAdv) { showAdv = !showAdv }
        if (showAdv) {
            V2Slider("Wet Highlights", "${(cfg.highlightIntensity * 100).roundToInt()}%", cfg.highlightIntensity, 0f..1f) { v ->
                onMutate { if (it is RainWindowConfig) it.copy(highlightIntensity = v) else it }
            }
            V2Slider("Drop Variation", "${(cfg.variation * 100).roundToInt()}%", cfg.variation, 0f..1f) { v ->
                onMutate { if (it is RainWindowConfig) it.copy(variation = v) else it }
            }
            V2Slider("Flow Phase", "${"%.1f".format(cfg.flowPhase)}", cfg.flowPhase, 0f..100f) { v ->
                onMutate { if (it is RainWindowConfig) it.copy(flowPhase = v) else it }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Animate Rain (Preview)", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextPrimary)
                Switch(
                    checked = cfg.animatePreview,
                    onCheckedChange = { checked ->
                        onMutate { if (it is RainWindowConfig) it.copy(animatePreview = checked) else it }
                    },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Seed: ${cfg.seed}", style = MaterialTheme.typography.bodySmall, color = ArtpertureColors.TextSecondary)
                IconButton(
                    onClick = {
                        val nextSeed = (cfg.seed * 1664525 + 1013904223) and 0x7FFF
                        onMutate { if (it is RainWindowConfig) it.copy(seed = nextSeed) else it }
                    },
                ) {
                    Icon(Icons.Default.Casino, contentDescription = "Randomize rain seed", tint = ArtpertureColors.AccentAmber)
                }
            }
            V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
                onMutate { if (it is RainWindowConfig) it.copy(opacity = v) else it }
            }
        }
    }

    effects.filterIsInstance<FrozenWindowConfig>().firstOrNull()?.let { cfg ->
        var showAdv by remember { mutableStateOf(false) }
        V2Slider("Frost Density", "${(cfg.frostDensity * 100).roundToInt()}%", cfg.frostDensity, 0.15f..1f) { v ->
            onMutate { if (it is FrozenWindowConfig) it.copy(frostDensity = v) else it }
        }
        V2Slider("Crystal Scale", "${(cfg.crystalScale * 100).roundToInt()}%", cfg.crystalScale, 0.20f..1f) { v ->
            onMutate { if (it is FrozenWindowConfig) it.copy(crystalScale = v) else it }
        }
        V2Slider("Edge Creep", "${(cfg.edgeCreep * 100).roundToInt()}%", cfg.edgeCreep, 0f..1f) { v ->
            onMutate { if (it is FrozenWindowConfig) it.copy(edgeCreep = v) else it }
        }
        V2Slider("Glass Blur", "${(cfg.glassBlur * 100).roundToInt()}%", cfg.glassBlur, 0f..1f) { v ->
            onMutate { if (it is FrozenWindowConfig) it.copy(glassBlur = v) else it }
        }
        V2Slider("Ice Refraction", "${(cfg.iceRefraction * 100).roundToInt()}%", cfg.iceRefraction, 0f..1f) { v ->
            onMutate { if (it is FrozenWindowConfig) it.copy(iceRefraction = v) else it }
        }
        V2AdvancedToggle(showAdv) { showAdv = !showAdv }
        if (showAdv) {
            V2Slider("Crystal Sparkle", "${(cfg.crystalSparkle * 100).roundToInt()}%", cfg.crystalSparkle, 0f..1f) { v ->
                onMutate { if (it is FrozenWindowConfig) it.copy(crystalSparkle = v) else it }
            }
            V2Slider("Glacial Tint", "${(cfg.iceTint * 100).roundToInt()}%", cfg.iceTint, 0f..1f) { v ->
                onMutate { if (it is FrozenWindowConfig) it.copy(iceTint = v) else it }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Seed: ${cfg.seed}", style = MaterialTheme.typography.bodySmall, color = ArtpertureColors.TextSecondary)
                IconButton(
                    onClick = {
                        val nextSeed = (cfg.seed * 1664525 + 1013904223) and 0x7FFF
                        onMutate { if (it is FrozenWindowConfig) it.copy(seed = nextSeed) else it }
                    },
                ) {
                    Icon(Icons.Default.Casino, contentDescription = "Randomize frost seed", tint = ArtpertureColors.AccentAmber)
                }
            }
            V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
                onMutate { if (it is FrozenWindowConfig) it.copy(opacity = v) else it }
            }
        }
    }

    effects.filterIsInstance<AsciiMatrixConfig>().firstOrNull()?.let { cfg ->
        var showAdv by remember { mutableStateOf(false) }
        var showCustomDialog by remember { mutableStateOf(false) }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(AsciiCharset.entries, key = { it.name }) { cs ->
                FilterChip(
                    selected = cfg.charset == cs,
                    onClick = {
                        onMutate { if (it is AsciiMatrixConfig) it.copy(charset = cs) else it }
                        if (cs == AsciiCharset.CUSTOM) showCustomDialog = true
                    },
                    label = {
                        Text(
                            when (cs) {
                                AsciiCharset.STANDARD -> "Standard"
                                AsciiCharset.BLOCKS -> "Blocks"
                                AsciiCharset.NUMBERS -> "Numbers"
                                AsciiCharset.SYMBOLS -> "Symbols"
                                AsciiCharset.MATRIX -> "Matrix"
                                AsciiCharset.CUSTOM -> "Custom"
                            }
                        )
                    },
                )
            }
        }
        if (cfg.charset == AsciiCharset.CUSTOM) {
            OutlinedButton(
                onClick = { showCustomDialog = true },
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("  Edit Characters (\"${cfg.customChars.take(16)}\")")
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(AsciiColorMode.entries, key = { it.name }) { cm ->
                FilterChip(
                    selected = cfg.colorMode == cm,
                    onClick = { onMutate { if (it is AsciiMatrixConfig) it.copy(colorMode = cm) else it } },
                    label = {
                        Text(
                            when (cm) {
                                AsciiColorMode.ORIGINAL_COLOR -> "Original"
                                AsciiColorMode.MONO_GREEN -> "Matrix"
                                AsciiColorMode.PAPER_INK -> "Paper Ink"
                                AsciiColorMode.CUSTOM_TINT -> "Custom"
                            }
                        )
                    },
                )
            }
        }

        V2Slider("Grid Density", "${cfg.gridDensity} cols", cfg.gridDensity.toFloat(), 24f..140f) { v ->
            onMutate { if (it is AsciiMatrixConfig) it.copy(gridDensity = v.roundToInt()) else it }
        }
        V2Slider("Contrast", "${"%.2f".format(cfg.contrast)}x", cfg.contrast, 0.5f..2.2f) { v ->
            onMutate { if (it is AsciiMatrixConfig) it.copy(contrast = v) else it }
        }
        V2Slider("Character Spacing", "${(cfg.charSpacing * 100).roundToInt()}%", cfg.charSpacing, 0.55f..1.15f) { v ->
            onMutate { if (it is AsciiMatrixConfig) it.copy(charSpacing = v) else it }
        }

        V2AdvancedToggle(showAdv) { showAdv = !showAdv }
        if (showAdv) {
            V2Slider("Brightness Bias", "${(cfg.brightnessBias * 100).roundToInt()}%", cfg.brightnessBias, -0.35f..0.35f) { v ->
                onMutate { if (it is AsciiMatrixConfig) it.copy(brightnessBias = v) else it }
            }
            V2Slider("Character Variation", "${(cfg.variation * 100).roundToInt()}%", cfg.variation, 0f..0.35f) { v ->
                onMutate { if (it is AsciiMatrixConfig) it.copy(variation = v) else it }
            }
            V2Slider("Background Photo Bleed", "${(cfg.backgroundPhotoMix * 100).roundToInt()}%", cfg.backgroundPhotoMix, 0f..0.6f) { v ->
                onMutate { if (it is AsciiMatrixConfig) it.copy(backgroundPhotoMix = v) else it }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Invert Ramp", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextPrimary)
                Switch(
                    checked = cfg.invertRamp,
                    onCheckedChange = { inv ->
                        onMutate { if (it is AsciiMatrixConfig) it.copy(invertRamp = inv) else it }
                    },
                )
            }
            if (cfg.colorMode == AsciiColorMode.CUSTOM_TINT) {
                ArtColorPickerRow(
                    label = "Glyph Color",
                    selectedArgb = cfg.glyphColorArgb,
                    onSelect = { c ->
                        onMutate { if (it is AsciiMatrixConfig) it.copy(glyphColorArgb = c) else it }
                    },
                )
            }
            if (cfg.colorMode == AsciiColorMode.ORIGINAL_COLOR || cfg.colorMode == AsciiColorMode.CUSTOM_TINT) {
                ArtColorPickerRow(
                    label = "Background Color",
                    selectedArgb = cfg.backgroundColorArgb,
                    onSelect = { c ->
                        onMutate { if (it is AsciiMatrixConfig) it.copy(backgroundColorArgb = c) else it }
                    },
                )
            }
            V2Slider("Effect Opacity", "${(cfg.opacity * 100).roundToInt()}%", cfg.opacity, 0f..1f) { v ->
                onMutate { if (it is AsciiMatrixConfig) it.copy(opacity = v) else it }
            }
        }

        if (showCustomDialog) {
            var draftChars by remember(cfg.customChars) { mutableStateOf(cfg.customChars) }
            var draftAutoSort by remember(cfg.autoSortCustom) { mutableStateOf(cfg.autoSortCustom) }
            AlertDialog(
                onDismissRequest = { showCustomDialog = false },
                title = { Text("Custom Character Set") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = draftChars,
                            onValueChange = { draftChars = it.take(48) },
                            label = { Text("Characters (2..48)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Auto-Sort by Ink Density", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = draftAutoSort, onCheckedChange = { draftAutoSort = it })
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onMutate {
                                if (it is AsciiMatrixConfig) {
                                    it.copy(
                                        charset = AsciiCharset.CUSTOM,
                                        customChars = draftChars,
                                        autoSortCustom = draftAutoSort,
                                    )
                                } else it
                            }
                            showCustomDialog = false
                        },
                    ) {
                        Text("Apply", color = ArtpertureColors.AccentAmber)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") }
                },
            )
        }
    }
}

@Composable
private fun V2AdvancedToggle(expanded: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Advanced", style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextSecondary)
        Icon(
            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            tint = ArtpertureColors.TextSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}
