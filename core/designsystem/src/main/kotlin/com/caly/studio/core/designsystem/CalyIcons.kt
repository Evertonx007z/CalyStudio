package com.caly.studio.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object CalyIcons {
    val VoiceAi: ImageVector by lazy {
        ImageVector.Builder(
            name = "CalyVoiceAi",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(9.6f, 4.0f)
                arcTo(3.1f, 3.1f, 0f, false, true, 12.7f, 7.1f)
                verticalLineTo(10.3f)
                arcTo(3.1f, 3.1f, 0f, false, true, 6.5f, 10.3f)
                verticalLineTo(7.1f)
                arcTo(3.1f, 3.1f, 0f, false, true, 9.6f, 4.0f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4.2f, 10.6f)
                curveTo(4.2f, 13.6f, 6.6f, 16.0f, 9.6f, 16.0f)
                curveTo(12.6f, 16.0f, 15.0f, 13.6f, 15.0f, 10.6f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9.6f, 16.0f)
                verticalLineTo(19.6f)
                moveTo(6.9f, 19.6f)
                horizontalLineTo(12.3f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(18.4f, 3.2f)
                lineTo(19.45f, 5.95f)
                lineTo(22.2f, 7.0f)
                lineTo(19.45f, 8.05f)
                lineTo(18.4f, 10.8f)
                lineTo(17.35f, 8.05f)
                lineTo(14.6f, 7.0f)
                lineTo(17.35f, 5.95f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(15.8f, 11.45f)
                arcTo(1.15f, 1.15f, 0f, true, true, 15.8f, 13.75f)
                arcTo(1.15f, 1.15f, 0f, true, true, 15.8f, 11.45f)
                close()
            }
        }.build()
    }

    val ImageUpscaleAi: ImageVector by lazy {
        ImageVector.Builder(
            name = "CalyImageUpscaleAi",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12.2f, 4.6f)
                horizontalLineTo(6.6f)
                curveTo(5.1f, 4.6f, 3.9f, 5.8f, 3.9f, 7.3f)
                verticalLineTo(17.4f)
                curveTo(3.9f, 18.9f, 5.1f, 20.1f, 6.6f, 20.1f)
                horizontalLineTo(16.7f)
                curveTo(18.2f, 20.1f, 19.4f, 18.9f, 19.4f, 17.4f)
                verticalLineTo(12.2f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(6.3f, 17.2f)
                lineTo(9.5f, 13.2f)
                curveTo(9.9f, 12.7f, 10.65f, 12.7f, 11.05f, 13.2f)
                lineTo(13.1f, 15.7f)
                lineTo(14.4f, 14.3f)
                curveTo(14.8f, 13.85f, 15.5f, 13.9f, 15.85f, 14.35f)
                lineTo(17.6f, 17.2f)
                horizontalLineTo(6.3f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(8.4f, 7.75f)
                arcTo(1.45f, 1.45f, 0f, true, true, 8.4f, 10.65f)
                arcTo(1.45f, 1.45f, 0f, true, true, 8.4f, 7.75f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(18.3f, 2.7f)
                lineTo(19.45f, 5.65f)
                lineTo(22.4f, 6.8f)
                lineTo(19.45f, 7.95f)
                lineTo(18.3f, 10.9f)
                lineTo(17.15f, 7.95f)
                lineTo(14.2f, 6.8f)
                lineTo(17.15f, 5.65f)
                close()
            }
        }.build()
    }
}
