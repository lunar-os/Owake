package com.owake.alarm.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom ColorOS 17-styled icons closely matching native OPPO Clock (Alarm outlined & filled
 * with signature solid twin dome bells, stubby feet & 7:00 hands) and OSee (rounded QR code).
 */
object OwakeIcons {

    val AlarmOutlined: ImageVector by lazy {
        ImageVector.Builder(
            name = "OwakeAlarmOutlined",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Left solid twin dome bell (matches OPPO Clock unfilled icon exactly!)
            path(fill = SolidColor(Color.Black)) {
                moveTo(3.55f, 8.25f)
                curveTo(2.75f, 7.45f, 2.75f, 5.45f, 4.10f, 4.10f)
                curveTo(5.45f, 2.75f, 7.45f, 2.75f, 8.25f, 3.55f)
                curveTo(8.55f, 3.85f, 8.45f, 4.35f, 8.05f, 4.60f)
                curveTo(6.35f, 5.55f, 5.55f, 6.35f, 4.60f, 8.05f)
                curveTo(4.35f, 8.45f, 3.85f, 8.55f, 3.55f, 8.25f)
                close()
            }
            // Right solid twin dome bell
            path(fill = SolidColor(Color.Black)) {
                moveTo(20.45f, 8.25f)
                curveTo(21.25f, 7.45f, 21.25f, 5.45f, 19.90f, 4.10f)
                curveTo(18.55f, 2.75f, 16.55f, 2.75f, 15.75f, 3.55f)
                curveTo(15.45f, 3.85f, 15.55f, 4.35f, 15.95f, 4.60f)
                curveTo(17.65f, 5.55f, 18.45f, 6.35f, 19.40f, 8.05f)
                curveTo(19.65f, 8.45f, 20.15f, 8.55f, 20.45f, 8.25f)
                close()
            }
            // Main circular clock ring centered at (12, 13.0), r = 6.9
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 6.1f)
                arcTo(6.9f, 6.9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 19.9f)
                arcTo(6.9f, 6.9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 6.1f)
                close()
            }
            // Two stubby rounded feet
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(7.45f, 18.65f)
                lineTo(5.85f, 20.45f)
                moveTo(16.55f, 18.65f)
                lineTo(18.15f, 20.45f)
            }
            // Crisp 7:00 hands
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 8.9f)
                lineTo(12f, 13.0f)
                lineTo(9.35f, 15.35f)
            }
        }.build()
    }

    val AlarmFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "OwakeAlarmFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Left filled twin dome bell
            path(fill = SolidColor(Color.Black)) {
                moveTo(3.55f, 8.25f)
                curveTo(2.75f, 7.45f, 2.75f, 5.45f, 4.10f, 4.10f)
                curveTo(5.45f, 2.75f, 7.45f, 2.75f, 8.25f, 3.55f)
                curveTo(8.55f, 3.85f, 8.45f, 4.35f, 8.05f, 4.60f)
                curveTo(6.35f, 5.55f, 5.55f, 6.35f, 4.60f, 8.05f)
                curveTo(4.35f, 8.45f, 3.85f, 8.55f, 3.55f, 8.25f)
                close()
            }
            // Right filled twin dome bell
            path(fill = SolidColor(Color.Black)) {
                moveTo(20.45f, 8.25f)
                curveTo(21.25f, 7.45f, 21.25f, 5.45f, 19.90f, 4.10f)
                curveTo(18.55f, 2.75f, 16.55f, 2.75f, 15.75f, 3.55f)
                curveTo(15.45f, 3.85f, 15.55f, 4.35f, 15.95f, 4.60f)
                curveTo(17.65f, 5.55f, 18.45f, 6.35f, 19.40f, 8.05f)
                curveTo(19.65f, 8.45f, 20.15f, 8.55f, 20.45f, 8.25f)
                close()
            }
            // Bottom-left & bottom-right stubby feet
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(7.45f, 18.55f)
                lineTo(5.85f, 20.45f)
                moveTo(16.55f, 18.55f)
                lineTo(18.15f, 20.45f)
            }
            // Solid clock body with true transparent EvenOdd cutout for the 7:00 hands
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd,
            ) {
                moveTo(12f, 5.25f)
                arcTo(7.75f, 7.75f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 20.75f)
                arcTo(7.75f, 7.75f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 5.25f)
                close()

                // Cutout L-shaped 7:00 hands
                moveTo(12.0f, 8.05f)
                curveTo(12.48f, 8.05f, 12.88f, 8.45f, 12.88f, 8.93f)
                lineTo(12.88f, 13.18f)
                curveTo(12.88f, 13.45f, 12.76f, 13.70f, 12.56f, 13.88f)
                lineTo(9.86f, 16.22f)
                curveTo(9.49f, 16.54f, 8.93f, 16.50f, 8.61f, 16.13f)
                curveTo(8.29f, 15.76f, 8.33f, 15.20f, 8.70f, 14.88f)
                lineTo(11.12f, 12.78f)
                lineTo(11.12f, 8.93f)
                curveTo(11.12f, 8.45f, 11.52f, 8.05f, 12.0f, 8.05f)
                close()
            }
        }.build()
    }

    /**
     * Native OPPO OSee chunky rounded QR code icon (3 soft rounded finder squares + 5-dot X).
     */
    val QrCode: ImageVector by lazy {
        ImageVector.Builder(
            name = "OwakeQrCode",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            fun addRoundedFinder(x: Float, y: Float) {
                path(
                    fill = null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2.0f,
                    strokeLineJoin = StrokeJoin.Round,
                ) {
                    val s = 6.2f
                    val r = 1.6f
                    moveTo(x + r, y)
                    lineTo(x + s - r, y)
                    quadTo(x + s, y, x + s, y + r)
                    lineTo(x + s, y + s - r)
                    quadTo(x + s, y + s, x + s - r, y + s)
                    lineTo(x + r, y + s)
                    quadTo(x, y + s, x, y + s - r)
                    lineTo(x, y + r)
                    quadTo(x, y, x + r, y)
                    close()
                }
            }
            addRoundedFinder(3.8f, 3.8f)   // Top-left
            addRoundedFinder(14.0f, 3.8f)  // Top-right
            addRoundedFinder(3.8f, 14.0f)  // Bottom-left

            // Bottom-right 5-dot X pattern matching OSee "Scan code"
            fun addDot(cx: Float, cy: Float, half: Float = 1.25f) {
                path(fill = SolidColor(Color.Black)) {
                    val r = 0.55f
                    moveTo(cx - half + r, cy - half)
                    lineTo(cx + half - r, cy - half)
                    quadTo(cx + half, cy - half, cx + half, cy - half + r)
                    lineTo(cx + half, cy + half - r)
                    quadTo(cx + half, cy + half, cx + half - r, cy + half)
                    lineTo(cx - half + r, cy + half)
                    quadTo(cx - half, cy + half, cx - half, cy + half - r)
                    lineTo(cx - half, cy - half + r)
                    quadTo(cx - half, cy - half, cx - half + r, cy - half)
                    close()
                }
            }
            addDot(14.4f, 14.4f)
            addDot(19.8f, 14.4f)
            addDot(17.1f, 17.1f)
            addDot(14.4f, 19.8f)
            addDot(19.8f, 19.8f)
        }.build()
    }

    /**
     * Native OPPO OSee "Recognise objects" icon (4 rounded corner brackets framing a
     * rounded 3D isometric cube) with unified 1.95f ColorOS stroke weight.
     */
    val RecogniseObject: ImageVector by lazy {
        ImageVector.Builder(
            name = "OwakeRecogniseObject",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // 4 chunky rounded corner viewfinder brackets
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Top-left bracket
                moveTo(3.6f, 8.1f)
                lineTo(3.6f, 6.4f)
                quadTo(3.6f, 3.6f, 6.4f, 3.6f)
                lineTo(8.1f, 3.6f)
                // Top-right bracket
                moveTo(15.9f, 3.6f)
                lineTo(17.6f, 3.6f)
                quadTo(20.4f, 3.6f, 20.4f, 6.4f)
                lineTo(20.4f, 8.1f)
                // Bottom-right bracket
                moveTo(20.4f, 15.9f)
                lineTo(20.4f, 17.6f)
                quadTo(20.4f, 20.4f, 17.6f, 20.4f)
                lineTo(15.9f, 20.4f)
                // Bottom-left bracket
                moveTo(8.1f, 20.4f)
                lineTo(6.4f, 20.4f)
                quadTo(3.6f, 20.4f, 3.6f, 17.6f)
                lineTo(3.6f, 15.9f)
            }
            // Centered 3D isometric cube outline (soft rounded corners)
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12.0f, 6.95f)
                lineTo(16.45f, 9.45f)
                lineTo(16.45f, 14.55f)
                lineTo(12.0f, 17.05f)
                lineTo(7.55f, 14.55f)
                lineTo(7.55f, 9.45f)
                close()
                // Inner Y edges of the 3D cube
                moveTo(7.75f, 9.6f)
                lineTo(12.0f, 12.0f)
                lineTo(16.25f, 9.6f)
                moveTo(12.0f, 12.0f)
                lineTo(12.0f, 16.9f)
            }
        }.build()
    }

    /**
     * Filled/active variant of the OSee "Recognise objects" icon (solid 3D cube with
     * clean cutout Y edges inside chunky rounded corner brackets).
     */
    val RecogniseObjectFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "OwakeRecogniseObjectFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // 4 chunky rounded corner viewfinder brackets
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.05f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.6f, 8.1f)
                lineTo(3.6f, 6.4f)
                quadTo(3.6f, 3.6f, 6.4f, 3.6f)
                lineTo(8.1f, 3.6f)
                moveTo(15.9f, 3.6f)
                lineTo(17.6f, 3.6f)
                quadTo(20.4f, 3.6f, 20.4f, 6.4f)
                lineTo(20.4f, 8.1f)
                moveTo(20.4f, 15.9f)
                lineTo(20.4f, 17.6f)
                quadTo(20.4f, 20.4f, 17.6f, 20.4f)
                lineTo(15.9f, 20.4f)
                moveTo(8.1f, 20.4f)
                lineTo(6.4f, 20.4f)
                quadTo(3.6f, 20.4f, 3.6f, 17.6f)
                lineTo(3.6f, 15.9f)
            }
            // Three separated solid isometric faces (leaving clean negative-space Y seam!)
            // Top face
            path(fill = SolidColor(Color.Black)) {
                moveTo(12.0f, 6.85f)
                lineTo(16.15f, 9.18f)
                lineTo(12.0f, 11.45f)
                lineTo(7.85f, 9.18f)
                close()
            }
            // Left face
            path(fill = SolidColor(Color.Black)) {
                moveTo(7.45f, 10.15f)
                lineTo(11.45f, 12.38f)
                lineTo(11.45f, 16.95f)
                lineTo(7.45f, 14.70f)
                close()
            }
            // Right face
            path(fill = SolidColor(Color.Black)) {
                moveTo(16.55f, 10.15f)
                lineTo(12.55f, 12.38f)
                lineTo(12.55f, 16.95f)
                lineTo(16.55f, 14.70f)
                close()
            }
        }.build()
    }
}
