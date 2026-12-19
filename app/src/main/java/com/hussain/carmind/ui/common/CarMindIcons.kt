package com.hussain.carmind.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight, zero-dependency 24dp Material-style vector icons tailored for CarMind automotive UI.
 */
object CarMindIcons {

    val Dashboard: ImageVector by lazy {
        icon("Dashboard") {
            // Speedometer dial arc + needle
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4.5f, 17.5f)
                arcToRelative(9.5f, 9.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, dx1 = 15f, dy1 = 0f)
                moveTo(12f, 14f)
                lineTo(16.2f, 9.2f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 12.3f)
                arcToRelative(1.7f, 1.7f, 0f, true, true, -0.01f, 0f)
                close()
            }
        }
    }

    val Monitor: ImageVector by lazy {
        icon("Monitor") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 12f)
                lineTo(7f, 12f)
                lineTo(9.5f, 5.5f)
                lineTo(13.5f, 18.5f)
                lineTo(16.5f, 10f)
                lineTo(18.5f, 12f)
                lineTo(21f, 12f)
            }
        }
    }

    val BluetoothConnect: ImageVector by lazy {
        icon("BluetoothConnect") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(7f, 7f)
                lineTo(17f, 17f)
                lineTo(12f, 21f)
                lineTo(12f, 3f)
                lineTo(17f, 7f)
                lineTo(7f, 17f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        icon("Settings") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(19.14f, 12.94f)
                curveTo(19.18f, 12.64f, 19.2f, 12.33f, 19.2f, 12f)
                curveTo(19.2f, 11.68f, 19.18f, 11.36f, 19.13f, 11.06f)
                lineTo(21.16f, 9.48f)
                curveTo(21.34f, 9.34f, 21.39f, 9.07f, 21.28f, 8.87f)
                lineTo(19.36f, 5.55f)
                curveTo(19.24f, 5.33f, 18.99f, 5.26f, 18.77f, 5.33f)
                lineTo(16.38f, 6.29f)
                curveTo(15.88f, 5.91f, 15.35f, 5.59f, 14.76f, 5.35f)
                lineTo(14.4f, 2.81f)
                curveTo(14.36f, 2.57f, 14.16f, 2.4f, 13.92f, 2.4f)
                horizontalLineTo(10.08f)
                curveTo(9.84f, 2.4f, 9.65f, 2.57f, 9.61f, 2.81f)
                lineTo(9.25f, 5.35f)
                curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f)
                lineTo(5.24f, 5.33f)
                curveTo(5.02f, 5.25f, 4.77f, 5.33f, 4.65f, 5.55f)
                lineTo(2.74f, 8.87f)
                curveTo(2.62f, 9.08f, 2.66f, 9.34f, 2.86f, 9.48f)
                lineTo(4.89f, 11.06f)
                curveTo(4.84f, 11.36f, 4.8f, 11.69f, 4.8f, 12f)
                curveTo(4.8f, 12.31f, 4.82f, 12.64f, 4.87f, 12.94f)
                lineTo(2.84f, 14.52f)
                curveTo(2.66f, 14.66f, 2.61f, 14.93f, 2.72f, 15.13f)
                lineTo(4.64f, 18.45f)
                curveTo(4.76f, 18.67f, 5.01f, 18.74f, 5.23f, 18.67f)
                lineTo(7.62f, 17.71f)
                curveTo(8.12f, 18.09f, 8.65f, 18.41f, 9.24f, 18.65f)
                lineTo(9.6f, 21.19f)
                curveTo(9.65f, 21.43f, 9.84f, 21.6f, 10.08f, 21.6f)
                horizontalLineTo(13.92f)
                curveTo(14.16f, 21.6f, 14.36f, 21.43f, 14.39f, 21.19f)
                lineTo(14.75f, 18.65f)
                curveTo(15.34f, 18.41f, 15.88f, 18.09f, 16.37f, 17.71f)
                lineTo(18.76f, 18.67f)
                curveTo(18.98f, 18.75f, 19.23f, 18.67f, 19.35f, 18.45f)
                lineTo(21.27f, 15.13f)
                curveTo(21.39f, 14.91f, 21.34f, 14.66f, 21.15f, 14.52f)
                lineTo(19.14f, 12.94f)
                close()
                moveTo(12f, 15.6f)
                curveTo(10.02f, 15.6f, 8.4f, 13.98f, 8.4f, 12f)
                curveTo(8.4f, 10.02f, 10.02f, 8.4f, 12f, 8.4f)
                curveTo(13.98f, 8.4f, 15.6f, 10.02f, 15.6f, 12f)
                curveTo(15.6f, 13.98f, 13.98f, 15.6f, 12f, 15.6f)
                close()
            }
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(10.5f, 17f)
                arcToRelative(6.5f, 6.5f, 0f, true, true, 0f, -13f)
                arcToRelative(6.5f, 6.5f, 0f, true, true, 0f, 13f)
                moveTo(15.3f, 15.3f)
                lineTo(20.5f, 20.5f)
            }
        }
    }

    val Pin: ImageVector by lazy {
        icon("Pin") {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(15f, 4f)
                lineTo(9f, 4f)
                lineTo(9f, 6f)
                lineTo(10.5f, 6f)
                lineTo(10.5f, 11f)
                lineTo(7.5f, 14f)
                lineTo(7.5f, 15.5f)
                lineTo(11.2f, 15.5f)
                lineTo(11.2f, 21f)
                lineTo(12.8f, 21f)
                lineTo(12.8f, 15.5f)
                lineTo(16.5f, 15.5f)
                lineTo(16.5f, 14f)
                lineTo(13.5f, 11f)
                lineTo(13.5f, 6f)
                lineTo(15f, 6f)
                close()
            }
        }
    }

    val PinOutline: ImageVector by lazy {
        icon("PinOutline") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 4.5f)
                lineTo(15f, 4.5f)
                moveTo(10.3f, 4.5f)
                lineTo(10.3f, 11f)
                lineTo(7.5f, 14.2f)
                lineTo(16.5f, 14.2f)
                lineTo(13.7f, 11f)
                lineTo(13.7f, 4.5f)
                moveTo(12f, 14.2f)
                lineTo(12f, 20.5f)
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }
    }

    val PlaySimulator: ImageVector by lazy {
        icon("PlaySimulator") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7f, 5.5f)
                lineTo(19f, 12f)
                lineTo(7f, 18.5f)
                close()
            }
        }
    }

    val Stop: ImageVector by lazy {
        icon("Stop") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6.5f, 6.5f)
                lineTo(17.5f, 6.5f)
                lineTo(17.5f, 17.5f)
                lineTo(6.5f, 17.5f)
                close()
            }
        }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20f, 11f)
                arcToRelative(8f, 8f, 0f, true, false, -2.3f, 5.7f)
                moveTo(20f, 4f)
                lineTo(20f, 11f)
                lineTo(13f, 11f)
            }
        }
    }

    val CheckCircle: ImageVector by lazy {
        icon("CheckCircle") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 21f)
                arcToRelative(9f, 9f, 0f, true, true, 0f, -18f)
                arcToRelative(9f, 9f, 0f, true, true, 0f, 18f)
                moveTo(8.5f, 12.2f)
                lineTo(11f, 14.7f)
                lineTo(15.8f, 9.5f)
            }
        }
    }

    val Warning: ImageVector by lazy {
        icon("Warning") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                lineTo(21f, 19.5f)
                lineTo(3f, 19.5f)
                close()
                moveTo(12f, 9.5f)
                lineTo(12f, 14f)
                moveTo(12f, 16.8f)
                lineTo(12f, 17f)
            }
        }
    }

    val Visibility: ImageVector by lazy {
        icon("Visibility") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(2.5f, 12f)
                curveTo(5f, 7.5f, 8.3f, 5.5f, 12f, 5.5f)
                curveTo(15.7f, 5.5f, 19f, 7.5f, 21.5f, 12f)
                curveTo(19f, 16.5f, 15.7f, 18.5f, 12f, 18.5f)
                curveTo(8.3f, 18.5f, 5f, 16.5f, 2.5f, 12f)
                close()
                moveTo(12f, 14.5f)
                arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, -5f)
                arcToRelative(2.5f, 2.5f, 0f, true, true, 0f, 5f)
            }
        }
    }

    val VisibilityOff: ImageVector by lazy {
        icon("VisibilityOff") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 3f)
                lineTo(21f, 21f)
                moveTo(5.2f, 8.8f)
                curveTo(4f, 9.8f, 3.1f, 10.9f, 2.5f, 12f)
                curveTo(5f, 16.5f, 8.3f, 18.5f, 12f, 18.5f)
                curveTo(13.6f, 18.5f, 15.2f, 18.1f, 16.6f, 17.3f)
                moveTo(9.8f, 5.8f)
                curveTo(10.5f, 5.6f, 11.2f, 5.5f, 12f, 5.5f)
                curveTo(15.7f, 5.5f, 19f, 7.5f, 21.5f, 12f)
                curveTo(20.9f, 13.1f, 20f, 14.2f, 18.9f, 15.1f)
            }
        }
    }

    val SparkAi: ImageVector by lazy {
        icon("SparkAi") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2.5f)
                lineTo(14.3f, 9.7f)
                lineTo(21.5f, 12f)
                lineTo(14.3f, 14.3f)
                lineTo(12f, 21.5f)
                lineTo(9.7f, 14.3f)
                lineTo(2.5f, 12f)
                lineTo(9.7f, 9.7f)
                close()
            }
        }
    }

    val Fuel: ImageVector by lazy {
        icon("Fuel") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 20f)
                lineTo(5f, 5f)
                lineTo(14f, 5f)
                lineTo(14f, 20f)
                moveTo(4f, 20f)
                lineTo(15f, 20f)
                moveTo(7.5f, 8f)
                lineTo(11.5f, 8f)
                lineTo(11.5f, 12f)
                lineTo(7.5f, 12f)
                close()
                moveTo(14f, 10f)
                lineTo(17f, 10f)
                lineTo(18.5f, 12f)
                lineTo(18.5f, 17f)
                arcToRelative(1.2f, 1.2f, 0f, false, false, 2.4f, 0f)
                lineTo(20.9f, 9.5f)
                lineTo(18.5f, 7f)
            }
        }
    }

    val Engine: ImageVector by lazy {
        icon("Engine") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(8f, 6f)
                lineTo(15f, 6f)
                moveTo(11.5f, 6f)
                lineTo(11.5f, 9f)
                moveTo(4f, 11f)
                lineTo(4f, 16f)
                moveTo(4f, 13.5f)
                lineTo(6.5f, 13.5f)
                moveTo(6.5f, 9.5f)
                lineTo(16f, 9.5f)
                lineTo(18f, 11.5f)
                lineTo(20.5f, 11.5f)
                lineTo(20.5f, 16.5f)
                lineTo(18f, 16.5f)
                lineTo(16.5f, 18.5f)
                lineTo(9f, 18.5f)
                lineTo(6.5f, 16f)
                close()
            }
        }
    }

    val Add: ImageVector by lazy {
        icon("Add") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 5f)
                lineTo(12f, 19f)
                moveTo(5f, 12f)
                lineTo(19f, 12f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        icon("Edit") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 20f)
                lineTo(8.5f, 19f)
                lineTo(19f, 8.5f)
                lineTo(15.5f, 5f)
                lineTo(5f, 15.5f)
                close()
                moveTo(13.5f, 7f)
                lineTo(17f, 10.5f)
            }
        }
    }

    val Delete: ImageVector by lazy {
        icon("Delete") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 7f)
                lineTo(20f, 7f)
                moveTo(9f, 7f)
                lineTo(9f, 4.5f)
                lineTo(15f, 4.5f)
                lineTo(15f, 7f)
                moveTo(6.5f, 7f)
                lineTo(7.5f, 19.5f)
                lineTo(16.5f, 19.5f)
                lineTo(17.5f, 7f)
                moveTo(10f, 10.5f)
                lineTo(10f, 16.5f)
                moveTo(14f, 10.5f)
                lineTo(14f, 16.5f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        icon("Copy") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 9f)
                lineTo(19f, 9f)
                lineTo(19f, 20f)
                lineTo(9f, 20f)
                close()
                moveTo(15f, 9f)
                lineTo(15f, 5f)
                lineTo(5f, 5f)
                lineTo(5f, 16f)
                lineTo(9f, 16f)
            }
        }
    }

    val Swap: ImageVector by lazy {
        icon("Swap") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 8f)
                lineTo(20f, 8f)
                moveTo(16f, 4f)
                lineTo(20f, 8f)
                lineTo(16f, 12f)
                moveTo(20f, 16f)
                lineTo(4f, 16f)
                moveTo(8f, 12f)
                lineTo(4f, 16f)
                lineTo(8f, 20f)
            }
        }
    }

    val Layers: ImageVector by lazy {
        icon("Layers") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                lineTo(20.5f, 8f)
                lineTo(12f, 12.5f)
                lineTo(3.5f, 8f)
                close()
                moveTo(3.5f, 12.5f)
                lineTo(12f, 17f)
                lineTo(20.5f, 12.5f)
                moveTo(3.5f, 16.5f)
                lineTo(12f, 21f)
                lineTo(20.5f, 16.5f)
            }
        }
    }

    val Palette: ImageVector by lazy {
        icon("Palette") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                arcToRelative(8.5f, 8.5f, 0f, true, false, 0f, 17f)
                curveTo(13.5f, 20.5f, 14.5f, 19.5f, 14.5f, 18.2f)
                curveTo(14.5f, 17.5f, 14f, 17f, 14f, 16.3f)
                curveTo(14f, 15.4f, 14.8f, 14.8f, 15.8f, 14.8f)
                lineTo(17.8f, 14.8f)
                curveTo(19.6f, 14.8f, 20.5f, 13.5f, 20.5f, 11.8f)
                arcToRelative(8.5f, 8.5f, 0f, false, false, -8.5f, -8.3f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(8f, 10.5f)
                arcToRelative(1.1f, 1.1f, 0f, true, true, 0f, -2.2f)
                arcToRelative(1.1f, 1.1f, 0f, true, true, 0f, 2.2f)
                moveTo(11.5f, 8f)
                arcToRelative(1.1f, 1.1f, 0f, true, true, 0f, -2.2f)
                arcToRelative(1.1f, 1.1f, 0f, true, true, 0f, 2.2f)
                moveTo(15.5f, 9.5f)
                arcToRelative(1.1f, 1.1f, 0f, true, true, 0f, -2.2f)
                arcToRelative(1.1f, 1.1f, 0f, true, true, 0f, 2.2f)
            }
        }
    }

    val VolumeUp: ImageVector by lazy {
        icon("VolumeUp") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 9.5f)
                lineTo(8f, 9.5f)
                lineTo(13f, 5f)
                lineTo(13f, 19f)
                lineTo(8f, 14.5f)
                lineTo(4f, 14.5f)
                close()
                moveTo(16.5f, 9f)
                arcToRelative(4.2f, 4.2f, 0f, false, true, 0f, 6f)
                moveTo(19f, 6.5f)
                arcToRelative(7.8f, 7.8f, 0f, false, true, 0f, 11f)
            }
        }
    }

    val HudMirror: ImageVector by lazy {
        icon("HudMirror") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 4f)
                lineTo(12f, 20f)
                moveTo(9f, 7f)
                lineTo(4f, 12f)
                lineTo(9f, 17f)
                close()
                moveTo(15f, 7f)
                lineTo(20f, 12f)
                lineTo(15f, 17f)
                close()
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.3f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 12.5f)
                lineTo(9.8f, 17.2f)
                lineTo(19.5f, 7f)
            }
        }
    }

    val Tune: ImageVector by lazy {
        icon("Tune") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 7f)
                lineTo(14f, 7f)
                moveTo(18f, 7f)
                lineTo(20f, 7f)
                moveTo(16f, 4.5f)
                lineTo(16f, 9.5f)
                moveTo(4f, 12f)
                lineTo(7f, 12f)
                moveTo(11f, 12f)
                lineTo(20f, 12f)
                moveTo(9f, 9.5f)
                lineTo(9f, 14.5f)
                moveTo(4f, 17f)
                lineTo(13f, 17f)
                moveTo(17f, 17f)
                lineTo(20f, 17f)
                moveTo(15f, 14.5f)
                lineTo(15f, 19.5f)
            }
        }
    }

    val VolumeOff: ImageVector by lazy {
        icon("VolumeOff") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 9.5f)
                lineTo(8f, 9.5f)
                lineTo(13f, 5f)
                lineTo(13f, 19f)
                lineTo(8f, 14.5f)
                lineTo(4f, 14.5f)
                close()
                moveTo(16f, 9.5f)
                lineTo(20.5f, 14.5f)
                moveTo(20.5f, 9.5f)
                lineTo(16f, 14.5f)
            }
        }
    }

    val Fullscreen: ImageVector by lazy {
        icon("Fullscreen") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 9f)
                lineTo(4f, 4f)
                lineTo(9f, 4f)
                moveTo(15f, 4f)
                lineTo(20f, 4f)
                lineTo(20f, 9f)
                moveTo(20f, 15f)
                lineTo(20f, 20f)
                lineTo(15f, 20f)
                moveTo(9f, 20f)
                lineTo(4f, 20f)
                lineTo(4f, 15f)
            }
        }
    }

    val FullscreenExit: ImageVector by lazy {
        icon("FullscreenExit") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 9f)
                lineTo(9f, 9f)
                lineTo(9f, 4f)
                moveTo(20f, 9f)
                lineTo(15f, 9f)
                lineTo(15f, 4f)
                moveTo(20f, 15f)
                lineTo(15f, 15f)
                lineTo(15f, 20f)
                moveTo(4f, 15f)
                lineTo(9f, 15f)
                lineTo(9f, 20f)
            }
        }
    }

    val HelpQuestion: ImageVector by lazy {
        icon("HelpQuestion") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 21f)
                arcToRelative(9f, 9f, 0f, true, true, 0f, -18f)
                arcToRelative(9f, 9f, 0f, true, true, 0f, 18f)
                moveTo(9.4f, 9.2f)
                curveTo(9.6f, 7.8f, 10.7f, 7f, 12f, 7f)
                curveTo(13.4f, 7f, 14.5f, 7.9f, 14.5f, 9.2f)
                curveTo(14.5f, 10.4f, 13.5f, 11f, 12.4f, 11.7f)
                curveTo(12f, 12f, 12f, 12.6f, 12f, 13.4f)
                moveTo(12f, 16.5f)
                lineTo(12f, 16.8f)
            }
        }
    }

    val Charts: ImageVector by lazy {
        icon("Charts") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 4f)
                lineTo(4f, 19f)
                lineTo(20f, 19f)
                moveTo(7f, 14f)
                lineTo(10.5f, 9.5f)
                lineTo(14f, 12.5f)
                lineTo(19.5f, 6.5f)
            }
        }
    }

    val DtcFaults: ImageVector by lazy {
        icon("DtcFaults") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                lineTo(20f, 7f)
                lineTo(20f, 13f)
                curveTo(20f, 17.4f, 16.5f, 20.3f, 12f, 21.5f)
                curveTo(7.5f, 20.3f, 4f, 17.4f, 4f, 13f)
                lineTo(4f, 7f)
                close()
                moveTo(12f, 8.2f)
                lineTo(12f, 13f)
                moveTo(12f, 16f)
                lineTo(12f, 16.3f)
            }
        }
    }

    val Acceleration: ImageVector by lazy {
        icon("Acceleration") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 3f)
                lineTo(15f, 3f)
                moveTo(12f, 3f)
                lineTo(12f, 5.5f)
                moveTo(12f, 21f)
                arcToRelative(7.8f, 7.8f, 0f, true, true, 0f, -15.6f)
                arcToRelative(7.8f, 7.8f, 0f, true, true, 0f, 15.6f)
                moveTo(12f, 13.2f)
                lineTo(15.6f, 9.6f)
                moveTo(18.5f, 6.5f)
                lineTo(20f, 5f)
            }
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7f, 5.5f)
                lineTo(10.5f, 5.5f)
                lineTo(10.5f, 18.5f)
                lineTo(7f, 18.5f)
                close()
                moveTo(13.5f, 5.5f)
                lineTo(17f, 5.5f)
                lineTo(17f, 18.5f)
                lineTo(13.5f, 18.5f)
                close()
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        icon("ChevronDown") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 9f)
                lineTo(12f, 15f)
                lineTo(18f, 9f)
            }
        }
    }

    val ChevronUp: ImageVector by lazy {
        icon("ChevronUp") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 15f)
                lineTo(12f, 9f)
                lineTo(18f, 15f)
            }
        }
    }

    val Flag: ImageVector by lazy {
        icon("Flag") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 20f)
                lineTo(6f, 4f)
                lineTo(18f, 4f)
                lineTo(15.5f, 8.5f)
                lineTo(18f, 13f)
                lineTo(6f, 13f)
            }
        }
    }

    val Home: ImageVector by lazy {
        icon("Home") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3.5f, 10.5f)
                lineTo(12f, 3.5f)
                lineTo(20.5f, 10.5f)
                moveTo(6f, 9f)
                lineTo(6f, 20f)
                lineTo(18f, 20f)
                lineTo(18f, 9f)
                moveTo(10f, 20f)
                lineTo(10f, 14f)
                lineTo(14f, 14f)
                lineTo(14f, 20f)
            }
        }
    }

    val ArrowBack: ImageVector by lazy {
        ImageVector.Builder(
            name = "ArrowBack",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = true
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(19f, 12f)
                lineTo(5f, 12f)
                moveTo(11f, 6f)
                lineTo(5f, 12f)
                lineTo(11f, 18f)
            }
        }.build()
    }

    val Car: ImageVector by lazy {
        icon("Car") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(5f, 11f)
                lineTo(7f, 6f)
                lineTo(17f, 6f)
                lineTo(19f, 11f)
                lineTo(20.5f, 12.5f)
                lineTo(20.5f, 17f)
                lineTo(3.5f, 17f)
                lineTo(3.5f, 12.5f)
                close()
                moveTo(6.5f, 17f)
                lineTo(6.5f, 19.5f)
                moveTo(17.5f, 17f)
                lineTo(17.5f, 19.5f)
                moveTo(7f, 14f)
                lineTo(8.5f, 14f)
                moveTo(15.5f, 14f)
                lineTo(17f, 14f)
            }
        }
    }

    val RouteTrip: ImageVector by lazy {
        icon("RouteTrip") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 19f)
                arcToRelative(2.2f, 2.2f, 0f, true, true, 0f, -4.4f)
                arcToRelative(2.2f, 2.2f, 0f, true, true, 0f, 4.4f)
                moveTo(18f, 9.4f)
                arcToRelative(2.2f, 2.2f, 0f, true, true, 0f, -4.4f)
                arcToRelative(2.2f, 2.2f, 0f, true, true, 0f, 4.4f)
                moveTo(8.2f, 16.8f)
                lineTo(15f, 16.8f)
                curveTo(17.5f, 16.8f, 17.5f, 12f, 14.5f, 12f)
                lineTo(9.5f, 12f)
                curveTo(6.5f, 12f, 6.5f, 7.2f, 9f, 7.2f)
                lineTo(15.8f, 7.2f)
            }
        }
    }

    val MaintenanceWrench: ImageVector by lazy {
        icon("MaintenanceWrench") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(14.7f, 6.3f)
                arcToRelative(4.2f, 4.2f, 0f, false, false, -5.4f, 5.4f)
                lineTo(4.2f, 16.8f)
                arcToRelative(1.6f, 1.6f, 0f, true, false, 2.3f, 2.3f)
                lineTo(11.6f, 14f)
                arcToRelative(4.2f, 4.2f, 0f, false, false, 5.4f, -5.4f)
                lineTo(14.5f, 11.1f)
                lineTo(12.2f, 8.8f)
                close()
            }
        }
    }

    val Trophy: ImageVector by lazy {
        icon("Trophy") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(7f, 4f)
                lineTo(17f, 4f)
                lineTo(17f, 10f)
                arcToRelative(5f, 5f, 0f, false, true, -10f, 0f)
                close()
                moveTo(7f, 6f)
                lineTo(4f, 6f)
                lineTo(4f, 9f)
                curveTo(4f, 10.6f, 5.3f, 11.5f, 7f, 11.5f)
                moveTo(17f, 6f)
                lineTo(20f, 6f)
                lineTo(20f, 9f)
                curveTo(20f, 10.6f, 18.7f, 11.5f, 17f, 11.5f)
                moveTo(12f, 15f)
                lineTo(12f, 19.5f)
                moveTo(8.5f, 19.5f)
                lineTo(15.5f, 19.5f)
            }
        }
    }

    val ArrowUp: ImageVector by lazy {
        icon("ArrowUp") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 19f)
                lineTo(12f, 5f)
                moveTo(6.5f, 10.5f)
                lineTo(12f, 5f)
                lineTo(17.5f, 10.5f)
            }
        }
    }

    val ArrowDown: ImageVector by lazy {
        icon("ArrowDown") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 5f)
                lineTo(12f, 19f)
                moveTo(6.5f, 13.5f)
                lineTo(12f, 19f)
                lineTo(17.5f, 13.5f)
            }
        }
    }

    val ShieldCheck: ImageVector by lazy {
        icon("ShieldCheck") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                lineTo(20f, 6.8f)
                lineTo(20f, 12.6f)
                curveTo(20f, 17.2f, 16.5f, 20.2f, 12f, 21.5f)
                curveTo(7.5f, 20.2f, 4f, 17.2f, 4f, 12.6f)
                lineTo(4f, 6.8f)
                close()
                moveTo(9f, 12.2f)
                lineTo(11.2f, 14.4f)
                lineTo(15.4f, 9.8f)
            }
        }
    }

    val MoreVert: ImageVector by lazy {
        icon("MoreVert") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 6.5f)
                arcToRelative(1.75f, 1.75f, 0f, true, true, 0f, -3.5f)
                arcToRelative(1.75f, 1.75f, 0f, true, true, 0f, 3.5f)
                moveTo(12f, 13.75f)
                arcToRelative(1.75f, 1.75f, 0f, true, true, 0f, -3.5f)
                arcToRelative(1.75f, 1.75f, 0f, true, true, 0f, 3.5f)
                moveTo(12f, 21f)
                arcToRelative(1.75f, 1.75f, 0f, true, true, 0f, -3.5f)
                arcToRelative(1.75f, 1.75f, 0f, true, true, 0f, 3.5f)
            }
        }
    }

    val Mic: ImageVector by lazy {
        icon("Mic") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3.5f)
                arcToRelative(3f, 3f, 0f, false, true, 3f, 3f)
                lineTo(15f, 11.5f)
                arcToRelative(3f, 3f, 0f, false, true, -6f, 0f)
                lineTo(9f, 6.5f)
                arcToRelative(3f, 3f, 0f, false, true, 3f, -3f)
                close()
                moveTo(6f, 11f)
                arcToRelative(6f, 6f, 0f, false, false, 12f, 0f)
                moveTo(12f, 17f)
                lineTo(12f, 20.5f)
                moveTo(8.5f, 20.5f)
                lineTo(15.5f, 20.5f)
            }
        }
    }

    val Share: ImageVector by lazy {
        icon("Share") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(18f, 7.5f)
                arcToRelative(2.3f, 2.3f, 0f, true, true, 0f, -4.6f)
                arcToRelative(2.3f, 2.3f, 0f, true, true, 0f, 4.6f)
                moveTo(6f, 14.3f)
                arcToRelative(2.3f, 2.3f, 0f, true, true, 0f, -4.6f)
                arcToRelative(2.3f, 2.3f, 0f, true, true, 0f, 4.6f)
                moveTo(18f, 21.1f)
                arcToRelative(2.3f, 2.3f, 0f, true, true, 0f, -4.6f)
                arcToRelative(2.3f, 2.3f, 0f, true, true, 0f, 4.6f)
                moveTo(8.1f, 10.9f)
                lineTo(15.9f, 6.3f)
                moveTo(8.1f, 13.1f)
                lineTo(15.9f, 17.7f)
            }
        }
    }

    val Calendar: ImageVector by lazy {
        icon("Calendar") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 6f)
                lineTo(20f, 6f)
                lineTo(20f, 20f)
                lineTo(4f, 20f)
                close()
                moveTo(4f, 10f)
                lineTo(20f, 10f)
                moveTo(8f, 3.5f)
                lineTo(8f, 7f)
                moveTo(16f, 3.5f)
                lineTo(16f, 7f)
            }
        }
    }

    val Sync: ImageVector by lazy {
        icon("Sync") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20f, 12f)
                arcToRelative(8f, 8f, 0f, false, false, -14.5f, -4.5f)
                moveTo(4f, 5f)
                lineTo(5.5f, 8f)
                lineTo(8.5f, 7f)
                moveTo(4f, 12f)
                arcToRelative(8f, 8f, 0f, false, false, 14.5f, 4.5f)
                moveTo(20f, 19f)
                lineTo(18.5f, 16f)
                lineTo(15.5f, 17f)
            }
        }
    }

    val Remove: ImageVector by lazy {
        icon("Remove") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.4f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(5.5f, 12f)
                lineTo(18.5f, 12f)
            }
        }
    }

    val ChatBubble: ImageVector by lazy {
        icon("ChatBubble") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(21f, 11.5f)
                curveTo(21f, 16f, 16.97f, 19.5f, 12f, 19.5f)
                curveTo(10.46f, 19.5f, 9.01f, 19.16f, 7.74f, 18.56f)
                lineTo(3f, 20f)
                lineTo(4.36f, 16.03f)
                curveTo(3.5f, 14.74f, 3f, 13.18f, 3f, 11.5f)
                curveTo(3f, 7f, 7.03f, 3.5f, 12f, 3.5f)
                curveTo(16.97f, 3.5f, 21f, 7f, 21f, 11.5f)
                close()
            }
        }
    }

    val SendArrow: ImageVector by lazy {
        icon("SendArrow") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(21f, 3f)
                lineTo(10f, 14f)
                moveTo(21f, 3f)
                lineTo(14f, 21f)
                lineTo(10f, 14f)
                lineTo(3f, 10f)
                lineTo(21f, 3f)
                close()
            }
        }
    }

    val TerminalPrompt: ImageVector by lazy {
        icon("TerminalPrompt") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 5f)
                lineTo(20f, 5f)
                lineTo(20f, 19f)
                lineTo(4f, 19f)
                close()
                moveTo(8f, 10f)
                lineTo(11f, 12.5f)
                lineTo(8f, 15f)
                moveTo(13f, 15f)
                lineTo(17f, 15f)
            }
        }
    }

    val PdfDocument: ImageVector by lazy {
        icon("PdfDocument") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 3f)
                lineTo(14f, 3f)
                lineTo(19f, 8f)
                lineTo(19f, 21f)
                lineTo(6f, 21f)
                close()
                moveTo(14f, 3f)
                lineTo(14f, 8f)
                lineTo(19f, 8f)
                moveTo(9f, 13f)
                lineTo(16f, 13f)
                moveTo(9f, 16.5f)
                lineTo(14f, 16.5f)
            }
        }
    }

    val Sun: ImageVector by lazy {
        icon("Sun") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Center circle (r = 4f around 12,12)
                moveTo(16f, 12f)
                arcTo(4f, 4f, 0f, false, true, 8f, 12f)
                arcTo(4f, 4f, 0f, false, true, 16f, 12f)
                // Cardinal rays
                moveTo(12f, 2f)
                lineTo(12f, 4.5f)
                moveTo(12f, 19.5f)
                lineTo(12f, 22f)
                moveTo(2f, 12f)
                lineTo(4.5f, 12f)
                moveTo(19.5f, 12f)
                lineTo(22f, 12f)
                // Diagonal rays
                moveTo(4.93f, 4.93f)
                lineTo(6.7f, 6.7f)
                moveTo(17.3f, 17.3f)
                lineTo(19.07f, 19.07f)
                moveTo(4.93f, 19.07f)
                lineTo(6.7f, 17.3f)
                moveTo(17.3f, 6.7f)
                lineTo(19.07f, 4.93f)
            }
        }
    }

    val Moon: ImageVector by lazy {
        icon("Moon") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20.5f, 14.5f)
                arcTo(8.5f, 8.5f, 0f, true, true, 9.5f, 3.5f)
                arcTo(6.5f, 6.5f, 0f, false, false, 20.5f, 14.5f)
                close()
            }
        }
    }

    private inline fun icon(
        name: String,
        builder: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(builder).build()
}
