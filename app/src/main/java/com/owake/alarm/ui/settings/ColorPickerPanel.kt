package com.owake.alarm.ui.settings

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.itos.coui.layout.CouiPageColors
import com.itos.coui.shape.CouiCapsuleShape
import com.itos.coui.shape.CouiShape
import com.itos.coui.theme.CouiTheme

private val QUICK_SWATCHES = listOf(
    0xFFDCAFAEL, // Soft Rose (ColorOS pastel)
    0xFF3B96FFL, // ColorOS Blue
    0xFF4EC27AL, // Sage Green
    0xFFF28B66L, // Warm Coral
    0xFFA78BFAL, // Soft Violet
    0xFFF5A94CL, // Amber Gold
)

private val HUE_SPECTRUM = listOf(
    Color(0xFFFF0000),
    Color(0xFFFFFF00),
    Color(0xFF00FF00),
    Color(0xFF00FFFF),
    Color(0xFF0000FF),
    Color(0xFFFF00FF),
    Color(0xFFFF0000),
)

/**
 * Tactile ColorOS-styled HSV accent color picker with a 2D saturation/brightness field,
 * full hue spectrum bar, curated starter dots, and throttled live updates.
 */
@Composable
fun AccentColorPickerPanel(
    colorArgb: Long,
    colors: CouiPageColors,
    onColorChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = CouiTheme.isDark

    val initialHsv = remember(colorArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(colorArgb.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var lastEmitMs by remember { mutableLongStateOf(0L) }

    // Sync if external setting changed (e.g., reset or preset)
    LaunchedEffect(colorArgb) {
        val currentArgb = hsvToArgb(hue, sat, value)
        if (currentArgb != colorArgb) {
            val hsv = FloatArray(3)
            AndroidColor.colorToHSV(colorArgb.toInt(), hsv)
            hue = hsv[0]
            sat = hsv[1]
            value = hsv[2]
        }
    }

    fun emit(h: Float, s: Float, v: Float, force: Boolean) {
        val now = System.currentTimeMillis()
        if (force || now - lastEmitMs >= 55L) {
            lastEmitMs = now
            onColorChange(hsvToArgb(h, s, v))
        }
    }

    val currentColor = Color(hsvToArgb(hue, sat, value).toInt())
    val padShape = remember { CouiShape(20.dp, 3f) }
    val ringBorder = if (dark) Color(0x33FFFFFF) else Color(0x26000000)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. 2D Saturation × Brightness Field
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .clip(padShape)
                .border(0.75.dp, ringBorder, padShape)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        sat = (offset.x / w).coerceIn(0f, 1f)
                        value = (1f - offset.y / h).coerceIn(0.18f, 1f)
                        emit(hue, sat, value, force = true)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = { emit(hue, sat, value, force = true) },
                        onDragCancel = { emit(hue, sat, value, force = true) },
                    ) { change, _ ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        sat = (change.position.x / w).coerceIn(0f, 1f)
                        value = (1f - change.position.y / h).coerceIn(0.18f, 1f)
                        emit(hue, sat, value, force = false)
                    }
                },
        ) {
            val pureHueColor = Color(hsvToArgb(hue, 1f, 1f).toInt())
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Horizontal: white -> pure hue
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)),
                )
                // Vertical: transparent -> dark (clamped to readable floor)
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
                )
                // Draggable selector loupe
                val cx = (sat * size.width).coerceIn(10.dp.toPx(), size.width - 10.dp.toPx())
                val cy = ((1f - value) * size.height).coerceIn(10.dp.toPx(), size.height - 10.dp.toPx())
                val center = Offset(cx, cy)
                drawCircle(
                    color = Color(0x55000000),
                    radius = 12.dp.toPx(),
                    center = center,
                )
                drawCircle(
                    color = currentColor,
                    radius = 9.5.dp.toPx(),
                    center = center,
                )
                drawCircle(
                    color = Color.White,
                    radius = 10.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.5.dp.toPx()),
                )
            }
        }

        // 2. Full Hue Spectrum Slider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(CouiCapsuleShape)
                .border(0.75.dp, ringBorder, CouiCapsuleShape)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        hue = ((offset.x / w).coerceIn(0f, 1f) * 360f).coerceIn(0f, 359.5f)
                        emit(hue, sat, value, force = true)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = { emit(hue, sat, value, force = true) },
                        onDragCancel = { emit(hue, sat, value, force = true) },
                    ) { change, _ ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        hue = ((change.position.x / w).coerceIn(0f, 1f) * 360f).coerceIn(0f, 359.5f)
                        emit(hue, sat, value, force = false)
                    }
                },
        ) {
            val huePureColor = Color(hsvToArgb(hue, 1f, 1f).toInt())
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(brush = Brush.horizontalGradient(HUE_SPECTRUM))
                val radius = size.height * 0.44f
                val cx = ((hue / 360f) * size.width).coerceIn(radius + 2f, size.width - radius - 2f)
                val center = Offset(cx, size.height / 2f)
                drawCircle(
                    color = Color(0x4D000000),
                    radius = radius + 1.5.dp.toPx(),
                    center = center,
                )
                drawCircle(
                    color = huePureColor,
                    radius = radius,
                    center = center,
                )
                drawCircle(
                    color = Color.White,
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.5.dp.toPx()),
                )
            }
        }

        // 3. Curated Starter Swatches (evenly spaced for comfortable one-handed tapping)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            QUICK_SWATCHES.forEach { swatchArgb ->
                val swatchColor = Color(swatchArgb.toInt())
                val isSelected = hsvToArgb(hue, sat, value) == swatchArgb
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(
                            width = if (isSelected) 2.4.dp else 0.75.dp,
                            color = if (isSelected) colors.title else ringBorder,
                            shape = CircleShape,
                        )
                        .clickable {
                            val hsv = FloatArray(3)
                            AndroidColor.colorToHSV(swatchArgb.toInt(), hsv)
                            hue = hsv[0]
                            sat = hsv[1]
                            value = hsv[2]
                            emit(hue, sat, value, force = true)
                        },
                )
            }
        }
    }
}

private fun hsvToArgb(hue: Float, sat: Float, value: Float): Long {
    val intColor = AndroidColor.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f)))
    return intColor.toLong() and 0xFFFFFFFFL
}
