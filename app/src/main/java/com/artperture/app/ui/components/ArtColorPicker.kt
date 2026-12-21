package com.artperture.app.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.artperture.app.ui.theme.ArtpertureColors

private val ART_QUICK_SWATCHES = listOf(
    0xFFFFFFFFL, // Pure White (matches reference cutout tiles)
    0xFF0A0A0EL, // Obsidian Black
    0xFFF5EFE6L, // Warm Paper
    0xFF94A3B8L, // Cool Slate
    0xFFD91E2AL, // Crimson
    0xFFF97316L, // Tangerine
    0xFFFACC15L, // Amber Gold
    0xFF22C55EL, // Emerald
    0xFF6EE7B7L, // Mint
    0xFF38BDF8L, // Sky Cyan
    0xFF2563EBL, // Cobalt
    0xFFA855F7L, // Violet
    0xFFF472B6L, // Soft Rose
)

fun formatArgbHex(argb: Long): String =
    "#%06X".format((argb and 0x00FFFFFFL).toInt())

fun parseHexColorOrNull(input: String): Long? {
    val clean = input.trim().removePrefix("#")
    if (clean.length != 6) return null
    val rgb = clean.toLongOrNull(16) ?: return null
    return 0xFF000000L or rgb
}

@Composable
fun ArtColorPickerRow(
    label: String,
    selectedArgb: Long,
    recentColors: List<Long> = emptyList(),
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = ArtpertureColors.TextPrimary)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(selectedArgb))
                        .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                )
                Text(
                    text = formatArgbHex(selectedArgb),
                    style = MaterialTheme.typography.labelSmall,
                    color = ArtpertureColors.TextSecondary,
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item(key = "${label}_custom_btn") {
                Surface(
                    onClick = { showDialog = true },
                    shape = CircleShape,
                    color = ArtpertureColors.SurfaceElevated,
                    modifier = Modifier
                        .size(26.dp)
                        .border(1.dp, ArtpertureColors.AccentAmber.copy(alpha = 0.7f), CircleShape),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Custom color",
                            tint = ArtpertureColors.AccentAmber,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            if (recentColors.isNotEmpty()) {
                items(recentColors, key = { "${label}_recent_$it" }, contentType = { "recent_swatch" }) { argb ->
                    ColorCircleSwatch(
                        argb = argb,
                        selected = argb == selectedArgb,
                        onClick = { onSelect(argb) },
                    )
                }
            }
            val quickFiltered = ART_QUICK_SWATCHES.filterNot { it in recentColors }
            items(quickFiltered, key = { "${label}_quick_$it" }, contentType = { "quick_swatch" }) { argb ->
                ColorCircleSwatch(
                    argb = argb,
                    selected = argb == selectedArgb,
                    onClick = { onSelect(argb) },
                )
            }
        }
    }

    if (showDialog) {
        ArtHsvColorDialog(
            initialArgb = selectedArgb,
            onConfirm = { picked ->
                showDialog = false
                onSelect(picked)
            },
            onDismiss = { showDialog = false },
        )
    }
}

@Composable
private fun ColorCircleSwatch(
    argb: Long,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(Color(argb))
            .border(
                width = if (selected) 2.2.dp else 1.dp,
                color = if (selected) ArtpertureColors.AccentAmber else Color.White.copy(alpha = 0.35f),
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
    )
}

@Composable
fun ArtHsvColorDialog(
    initialArgb: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val initHsv = remember(initialArgb) {
        FloatArray(3).also { hsv ->
            AndroidColor.colorToHSV(initialArgb.toInt(), hsv)
        }
    }
    var hue by remember(initialArgb) { mutableFloatStateOf(initHsv[0]) }
    var sat by remember(initialArgb) { mutableFloatStateOf(initHsv[1]) }
    var value by remember(initialArgb) { mutableFloatStateOf(initHsv[2]) }

    val currentArgb = remember(hue, sat, value) {
        val cInt = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
        (cInt.toLong() and 0x00FFFFFFL) or 0xFF000000L
    }
    var hexText by remember(initialArgb) { mutableStateOf(formatArgbHex(initialArgb)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick Custom Color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // 2D Saturation-Value Canvas
                val hueColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, ArtpertureColors.BorderSubtle, RoundedCornerShape(10.dp)),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val w = size.width.coerceAtLeast(1).toFloat()
                                    val h = size.height.coerceAtLeast(1).toFloat()
                                    sat = (offset.x / w).coerceIn(0f, 1f)
                                    value = (1f - offset.y / h).coerceIn(0f, 1f)
                                    val c = (AndroidColor.HSVToColor(floatArrayOf(hue, sat, value)).toLong() and 0x00FFFFFFL) or 0xFF000000L
                                    hexText = formatArgbHex(c)
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val w = size.width.coerceAtLeast(1).toFloat()
                                    val h = size.height.coerceAtLeast(1).toFloat()
                                    sat = (change.position.x / w).coerceIn(0f, 1f)
                                    value = (1f - change.position.y / h).coerceIn(0f, 1f)
                                    val c = (AndroidColor.HSVToColor(floatArrayOf(hue, sat, value)).toLong() and 0x00FFFFFFL) or 0xFF000000L
                                    hexText = formatArgbHex(c)
                                }
                            },
                    ) {
                        drawRect(brush = Brush.horizontalGradient(listOf(Color.White, hueColor)))
                        drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        val cx = sat * size.width
                        val cy = (1f - value) * size.height
                        drawCircle(
                            color = Color.Black,
                            radius = 9.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.5.dp.toPx()),
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 7.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                }

                // Hue Slider
                Column {
                    Text("Hue", style = MaterialTheme.typography.labelSmall, color = ArtpertureColors.TextSecondary)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Red,
                                        Color.Yellow,
                                        Color.Green,
                                        Color.Cyan,
                                        Color.Blue,
                                        Color.Magenta,
                                        Color.Red,
                                    )
                                )
                            ),
                    )
                    Slider(
                        value = hue,
                        onValueChange = { nextHue ->
                            hue = nextHue
                            val c = (AndroidColor.HSVToColor(floatArrayOf(nextHue, sat, value)).toLong() and 0x00FFFFFFL) or 0xFF000000L
                            hexText = formatArgbHex(c)
                        },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(
                            thumbColor = ArtpertureColors.AccentAmber,
                            activeTrackColor = Color.Transparent,
                            inactiveTrackColor = Color.Transparent,
                        ),
                    )
                }

                // Preview + Hex Input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(currentArgb))
                            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                    )
                    OutlinedTextField(
                        value = hexText,
                        onValueChange = { raw ->
                            hexText = raw.take(7)
                            val parsed = parseHexColorOrNull(hexText)
                            if (parsed != null) {
                                val hsv = FloatArray(3)
                                AndroidColor.colorToHSV(parsed.toInt(), hsv)
                                hue = hsv[0]
                                sat = hsv[1]
                                value = hsv[2]
                            }
                        },
                        label = { Text("Hex (#RRGGBB)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(currentArgb) }) {
                Text("Apply", color = ArtpertureColors.AccentAmber)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
