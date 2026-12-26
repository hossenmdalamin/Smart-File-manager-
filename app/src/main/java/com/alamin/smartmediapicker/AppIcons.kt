package com.alamin.smartmediapicker

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object AppIcons {

    val Home: ImageVector by lazy {
        ImageVector.Builder("Home", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 10.5f); lineTo(12f, 3.5f); lineTo(20.5f, 10.5f)
                moveTo(5.5f, 9f); lineTo(5.5f, 20f); lineTo(18.5f, 20f); lineTo(18.5f, 9f)
                moveTo(10f, 20f); lineTo(10f, 14f); lineTo(14f, 14f); lineTo(14f, 20f)
            }
        }.build()
    }

    val FilesIcon: ImageVector by lazy {
        ImageVector.Builder("FilesIcon", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7f, 4f); lineTo(14.5f, 4f); lineTo(19f, 8.5f); lineTo(19f, 20f); lineTo(7f, 20f); close()
                moveTo(14.5f, 4f); lineTo(14.5f, 8.5f); lineTo(19f, 8.5f)
                moveTo(4f, 8f); lineTo(4f, 21f); lineTo(15f, 21f)
            }
        }.build()
    }

    val Search: ImageVector by lazy {
        ImageVector.Builder("Search", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(11f, 4f)
                arcTo(7f, 7f, 0f, isMoreThanHalf = true, isPositiveArc = false, 11f, 18f)
                arcTo(7f, 7f, 0f, isMoreThanHalf = true, isPositiveArc = false, 11f, 4f)
                moveTo(16.2f, 16.2f); lineTo(20.5f, 20.5f)
            }
        }.build()
    }

    val Close: ImageVector by lazy {
        ImageVector.Builder("Close", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }.build()
    }

    val ArrowBack: ImageVector by lazy {
        ImageVector.Builder("ArrowBack", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(19f, 12f); lineTo(5f, 12f)
                moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
            }
        }.build()
    }

    val ChevronRight: ImageVector by lazy {
        ImageVector.Builder("ChevronRight", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
            }
        }.build()
    }

    val Check: ImageVector by lazy {
        ImageVector.Builder("Check", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.5f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7.5f)
            }
        }.build()
    }

    val Folder: ImageVector by lazy {
        ImageVector.Builder("Folder", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.NonZero) {
                moveTo(3f, 7f)
                arcTo(2f, 2f, 0f, false, true, 5f, 5f)
                lineTo(9.2f, 5f)
                lineTo(11.2f, 7f)
                lineTo(19f, 7f)
                arcTo(2f, 2f, 0f, false, true, 21f, 9f)
                lineTo(21f, 18f)
                arcTo(2f, 2f, 0f, false, true, 19f, 20f)
                lineTo(5f, 20f)
                arcTo(2f, 2f, 0f, false, true, 3f, 18f)
                close()
            }
        }.build()
    }

    val FolderPlus: ImageVector by lazy {
        ImageVector.Builder("FolderPlus", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 7f)
                arcTo(1.5f, 1.5f, 0f, false, true, 5f, 5.5f)
                lineTo(9.2f, 5.5f)
                lineTo(11.2f, 7.5f)
                lineTo(19f, 7.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 20.5f, 9f)
                lineTo(20.5f, 18f)
                arcTo(1.5f, 1.5f, 0f, false, true, 19f, 19.5f)
                lineTo(5f, 19.5f)
                arcTo(1.5f, 1.5f, 0f, false, true, 3.5f, 18f)
                close()
                moveTo(12f, 11f); lineTo(12f, 16f)
                moveTo(9.5f, 13.5f); lineTo(14.5f, 13.5f)
            }
        }.build()
    }

    val GridView: ImageVector by lazy {
        ImageVector.Builder("GridView", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(3f, 4f); lineTo(10.5f, 4f); lineTo(10.5f, 10.5f); lineTo(3f, 10.5f); close()
                moveTo(13.5f, 4f); lineTo(21f, 4f); lineTo(21f, 10.5f); lineTo(13.5f, 10.5f); close()
                moveTo(3f, 13.5f); lineTo(10.5f, 13.5f); lineTo(10.5f, 20f); lineTo(3f, 20f); close()
                moveTo(13.5f, 13.5f); lineTo(21f, 13.5f); lineTo(21f, 20f); lineTo(13.5f, 20f); close()
            }
        }.build()
    }

    val ListView: ImageVector by lazy {
        ImageVector.Builder("ListView", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(8f, 6.5f); lineTo(20f, 6.5f)
                moveTo(8f, 12f); lineTo(20f, 12f)
                moveTo(8f, 17.5f); lineTo(20f, 17.5f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(4.2f, 5.3f); arcTo(1.2f, 1.2f, 0f, true, false, 4.2f, 7.7f); arcTo(1.2f, 1.2f, 0f, true, false, 4.2f, 5.3f)
                moveTo(4.2f, 10.8f); arcTo(1.2f, 1.2f, 0f, true, false, 4.2f, 13.2f); arcTo(1.2f, 1.2f, 0f, true, false, 4.2f, 10.8f)
                moveTo(4.2f, 16.3f); arcTo(1.2f, 1.2f, 0f, true, false, 4.2f, 18.7f); arcTo(1.2f, 1.2f, 0f, true, false, 4.2f, 16.3f)
            }
        }.build()
    }

    val ImageIcon: ImageVector by lazy {
        ImageVector.Builder("ImageIcon", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6f)
                arcTo(2f, 2f, 0f, false, true, 6f, 4f)
                lineTo(18f, 4f)
                arcTo(2f, 2f, 0f, false, true, 20f, 6f)
                lineTo(20f, 18f)
                arcTo(2f, 2f, 0f, false, true, 18f, 20f)
                lineTo(6f, 20f)
                arcTo(2f, 2f, 0f, false, true, 4f, 18f)
                close()
                moveTo(4.5f, 16.5f); lineTo(9.5f, 11.5f); lineTo(13.5f, 15.5f); lineTo(16f, 13f); lineTo(19.5f, 16.5f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(9f, 8f); arcTo(1.5f, 1.5f, 0f, true, false, 9f, 11f); arcTo(1.5f, 1.5f, 0f, true, false, 9f, 8f)
            }
        }.build()
    }

    val AudioNote: ImageVector by lazy {
        ImageVector.Builder("AudioNote", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 17f); lineTo(9f, 6f); lineTo(19f, 4.5f); lineTo(19f, 15.5f)
                moveTo(6.5f, 15f); arcTo(2.5f, 2.5f, 0f, true, false, 6.5f, 20f); arcTo(2.5f, 2.5f, 0f, true, false, 6.5f, 15f)
                moveTo(16.5f, 13.5f); arcTo(2.5f, 2.5f, 0f, true, false, 16.5f, 18.5f); arcTo(2.5f, 2.5f, 0f, true, false, 16.5f, 13.5f)
            }
        }.build()
    }

    val ArchiveBox: ImageVector by lazy {
        ImageVector.Builder("ArchiveBox", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 9f); lineTo(4f, 9f); close()
                moveTo(5.5f, 9f); lineTo(5.5f, 19.5f); lineTo(18.5f, 19.5f); lineTo(18.5f, 9f)
                moveTo(10f, 13f); lineTo(14f, 13f)
            }
        }.build()
    }

    val PackageApk: ImageVector by lazy {
        ImageVector.Builder("PackageApk", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.5f); lineTo(20f, 7.8f); lineTo(20f, 16.2f); lineTo(12f, 20.5f); lineTo(4f, 16.2f); lineTo(4f, 7.8f); close()
                moveTo(4f, 7.8f); lineTo(12f, 12f); lineTo(20f, 7.8f)
                moveTo(12f, 12f); lineTo(12f, 20.5f)
            }
        }.build()
    }

    val Play: ImageVector by lazy {
        ImageVector.Builder("Play", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7f, 5.5f); lineTo(19f, 12f); lineTo(7f, 18.5f); close()
            }
        }.build()
    }

    val Share: ImageVector by lazy {
        ImageVector.Builder("Share", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8.5f, 11f); lineTo(15.5f, 7f)
                moveTo(8.5f, 13f); lineTo(15.5f, 17f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 9.5f); arcTo(2.5f, 2.5f, 0f, true, false, 6f, 14.5f); arcTo(2.5f, 2.5f, 0f, true, false, 6f, 9.5f)
                moveTo(18f, 3.5f); arcTo(2.5f, 2.5f, 0f, true, false, 18f, 8.5f); arcTo(2.5f, 2.5f, 0f, true, false, 18f, 3.5f)
                moveTo(18f, 15.5f); arcTo(2.5f, 2.5f, 0f, true, false, 18f, 20.5f); arcTo(2.5f, 2.5f, 0f, true, false, 18f, 15.5f)
            }
        }.build()
    }

    val ExternalOpen: ImageVector by lazy {
        ImageVector.Builder("ExternalOpen", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(14f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 10f)
                moveTo(10.5f, 13.5f); lineTo(19.5f, 4.5f)
                moveTo(17.5f, 14f); lineTo(17.5f, 19.5f); lineTo(4.5f, 19.5f); lineTo(4.5f, 6.5f); lineTo(10f, 6.5f)
            }
        }.build()
    }

    val Sliders: ImageVector by lazy {
        ImageVector.Builder("Sliders", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4f, 7f); lineTo(9f, 7f); moveTo(13f, 7f); lineTo(20f, 7f)
                moveTo(4f, 12f); lineTo(14f, 12f); moveTo(18f, 12f); lineTo(20f, 12f)
                moveTo(4f, 17f); lineTo(7f, 17f); moveTo(11f, 17f); lineTo(20f, 17f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(11f, 5f); arcTo(2f, 2f, 0f, true, false, 11f, 9f); arcTo(2f, 2f, 0f, true, false, 11f, 5f)
                moveTo(16f, 10f); arcTo(2f, 2f, 0f, true, false, 16f, 14f); arcTo(2f, 2f, 0f, true, false, 16f, 10f)
                moveTo(9f, 15f); arcTo(2f, 2f, 0f, true, false, 9f, 19f); arcTo(2f, 2f, 0f, true, false, 9f, 15f)
            }
        }.build()
    }

    val WatermarkStamp: ImageVector by lazy {
        ImageVector.Builder("WatermarkStamp", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 11.5f)
                curveTo(19f, 16f, 15.8f, 19.3f, 12f, 21f)
                curveTo(8.2f, 19.3f, 5f, 16f, 5f, 11.5f)
                lineTo(5f, 6f); close()
                moveTo(8.8f, 12.2f); lineTo(11f, 14.4f); lineTo(15.5f, 9.6f)
            }
        }.build()
    }

    val Info: ImageVector by lazy {
        ImageVector.Builder("Info", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, true, false, 12f, 21f)
                arcTo(9f, 9f, 0f, true, false, 12f, 3f)
                moveTo(12f, 11f); lineTo(12f, 16f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 7.2f); arcTo(1.1f, 1.1f, 0f, true, false, 12f, 9.4f); arcTo(1.1f, 1.1f, 0f, true, false, 12f, 7.2f)
            }
        }.build()
    }

    val Sort: ImageVector by lazy {
        ImageVector.Builder("Sort", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4f, 7f); lineTo(20f, 7f)
                moveTo(7f, 12f); lineTo(17f, 12f)
                moveTo(10f, 17f); lineTo(14f, 17f)
            }
        }.build()
    }

    val Sun: ImageVector by lazy {
        ImageVector.Builder("Sun", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 8f); arcTo(4f, 4f, 0f, true, false, 12f, 16f); arcTo(4f, 4f, 0f, true, false, 12f, 8f)
                moveTo(12f, 2.5f); lineTo(12f, 4.5f)
                moveTo(12f, 19.5f); lineTo(12f, 21.5f)
                moveTo(2.5f, 12f); lineTo(4.5f, 12f)
                moveTo(19.5f, 12f); lineTo(21.5f, 12f)
                moveTo(5.3f, 5.3f); lineTo(6.7f, 6.7f)
                moveTo(17.3f, 17.3f); lineTo(18.7f, 18.7f)
                moveTo(18.7f, 5.3f); lineTo(17.3f, 6.7f)
                moveTo(6.7f, 17.3f); lineTo(5.3f, 18.7f)
            }
        }.build()
    }

    val Moon: ImageVector by lazy {
        ImageVector.Builder("Moon", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(20.5f, 14.5f)
                arcTo(8.5f, 8.5f, 0f, false, true, 9.5f, 3.5f)
                arcTo(8.5f, 8.5f, 0f, true, false, 20.5f, 14.5f)
                close()
            }
        }.build()
    }

    val Edit: ImageVector by lazy {
        ImageVector.Builder("Edit", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 20f); lineTo(8.5f, 19f); lineTo(19f, 8.5f)
                lineTo(15.5f, 5f); lineTo(5f, 15.5f); close()
                moveTo(13.5f, 7f); lineTo(17f, 10.5f)
            }
        }.build()
    }

    val Refresh: ImageVector by lazy {
        ImageVector.Builder("Refresh", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(20f, 12f)
                arcTo(8f, 8f, 0f, true, true, 17.6f, 6.3f)
                moveTo(20f, 4f); lineTo(20f, 8.5f); lineTo(15.5f, 8.5f)
            }
        }.build()
    }

    val Camera: ImageVector by lazy {
        ImageVector.Builder("Camera", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 8f); lineTo(7.5f, 8f); lineTo(9f, 5.5f); lineTo(15f, 5.5f); lineTo(16.5f, 8f)
                lineTo(20f, 8f); lineTo(20f, 19f); lineTo(4f, 19f); close()
                moveTo(12f, 10.5f); arcTo(3f, 3f, 0f, true, false, 12f, 16.5f); arcTo(3f, 3f, 0f, true, false, 12f, 10.5f)
            }
        }.build()
    }

    val Star: ImageVector by lazy {
        ImageVector.Builder("Star", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 3f); lineTo(14.8f, 8.8f); lineTo(21f, 9.7f); lineTo(16.5f, 14.1f)
                lineTo(17.6f, 20.3f); lineTo(12f, 17.3f); lineTo(6.4f, 20.3f); lineTo(7.5f, 14.1f)
                lineTo(3f, 9.7f); lineTo(9.2f, 8.8f); close()
            }
        }.build()
    }

    val Heart: ImageVector by lazy {
        ImageVector.Builder("Heart", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 20.5f)
                curveTo(12f, 20.5f, 4f, 15.2f, 4f, 9.5f)
                curveTo(4f, 6.5f, 6.5f, 4.5f, 9f, 4.5f)
                curveTo(10.6f, 4.5f, 11.6f, 5.3f, 12f, 6.2f)
                curveTo(12.4f, 5.3f, 13.4f, 4.5f, 15f, 4.5f)
                curveTo(17.5f, 4.5f, 20f, 6.5f, 20f, 9.5f)
                curveTo(20f, 15.2f, 12f, 20.5f, 12f, 20.5f)
                close()
            }
        }.build()
    }

    val Briefcase: ImageVector by lazy {
        ImageVector.Builder("Briefcase", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 8f); lineTo(20f, 8f); lineTo(20f, 19f); lineTo(4f, 19f); close()
                moveTo(9f, 8f); lineTo(9f, 5.5f); lineTo(15f, 5.5f); lineTo(15f, 8f)
                moveTo(4f, 12.5f); lineTo(20f, 12.5f)
            }
        }.build()
    }

    val Download: ImageVector by lazy {
        ImageVector.Builder("Download", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4f); lineTo(12f, 15f)
                moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
                moveTo(5f, 19f); lineTo(19f, 19f)
            }
        }.build()
    }

    val Document: ImageVector by lazy {
        ImageVector.Builder("Document", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 3.5f); lineTo(14f, 3.5f); lineTo(18.5f, 8f); lineTo(18.5f, 20.5f); lineTo(6f, 20.5f); close()
                moveTo(14f, 3.5f); lineTo(14f, 8f); lineTo(18.5f, 8f)
                moveTo(9f, 12.5f); lineTo(15f, 12.5f)
                moveTo(9f, 16f); lineTo(14f, 16f)
            }
        }.build()
    }

    val ShoppingBag: ImageVector by lazy {
        ImageVector.Builder("ShoppingBag", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 8f); lineTo(19f, 8f); lineTo(20f, 20f); lineTo(4f, 20f); close()
                moveTo(8.5f, 8f); arcTo(3.5f, 3.5f, 0f, false, true, 15.5f, 8f)
            }
        }.build()
    }

    val Lock: ImageVector by lazy {
        ImageVector.Builder("Lock", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.5f, 11f); lineTo(18.5f, 11f); lineTo(18.5f, 20f); lineTo(5.5f, 20f); close()
                moveTo(8.5f, 11f); lineTo(8.5f, 7.5f)
                arcTo(3.5f, 3.5f, 0f, false, true, 15.5f, 7.5f)
                lineTo(15.5f, 11f)
            }
        }.build()
    }

    val VideoIcon: ImageVector by lazy {
        ImageVector.Builder("VideoIcon", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 7f); lineTo(15f, 7f); lineTo(15f, 17f); lineTo(3.5f, 17f); close()
                moveTo(15f, 10.5f); lineTo(20.5f, 7.5f); lineTo(20.5f, 16.5f); lineTo(15f, 13.5f)
            }
        }.build()
    }

    val AppsGrid: ImageVector by lazy {
        ImageVector.Builder("AppsGrid", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(5.5f, 3.5f); arcTo(2f, 2f, 0f, true, false, 5.5f, 7.5f); arcTo(2f, 2f, 0f, true, false, 5.5f, 3.5f)
                moveTo(12f, 3.5f); arcTo(2f, 2f, 0f, true, false, 12f, 7.5f); arcTo(2f, 2f, 0f, true, false, 12f, 3.5f)
                moveTo(18.5f, 3.5f); arcTo(2f, 2f, 0f, true, false, 18.5f, 7.5f); arcTo(2f, 2f, 0f, true, false, 18.5f, 3.5f)
                moveTo(5.5f, 10f); arcTo(2f, 2f, 0f, true, false, 5.5f, 14f); arcTo(2f, 2f, 0f, true, false, 5.5f, 10f)
                moveTo(12f, 10f); arcTo(2f, 2f, 0f, true, false, 12f, 14f); arcTo(2f, 2f, 0f, true, false, 12f, 10f)
                moveTo(18.5f, 10f); arcTo(2f, 2f, 0f, true, false, 18.5f, 14f); arcTo(2f, 2f, 0f, true, false, 18.5f, 10f)
                moveTo(5.5f, 16.5f); arcTo(2f, 2f, 0f, true, false, 5.5f, 20.5f); arcTo(2f, 2f, 0f, true, false, 5.5f, 16.5f)
                moveTo(12f, 16.5f); arcTo(2f, 2f, 0f, true, false, 12f, 20.5f); arcTo(2f, 2f, 0f, true, false, 12f, 16.5f)
                moveTo(18.5f, 16.5f); arcTo(2f, 2f, 0f, true, false, 18.5f, 20.5f); arcTo(2f, 2f, 0f, true, false, 18.5f, 16.5f)
            }
        }.build()
    }

    val Trash: ImageVector by lazy {
        ImageVector.Builder("Trash", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 6.5f); lineTo(20f, 6.5f)
                moveTo(9.5f, 6.5f); lineTo(9.5f, 4f); lineTo(14.5f, 4f); lineTo(14.5f, 6.5f)
                moveTo(6.5f, 6.5f); lineTo(7.5f, 20f); lineTo(16.5f, 20f); lineTo(17.5f, 6.5f)
                moveTo(10.5f, 11f); lineTo(10.5f, 16f)
                moveTo(13.5f, 11f); lineTo(13.5f, 16f)
            }
        }.build()
    }

    val Settings: ImageVector by lazy {
        ImageVector.Builder("Settings", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 9f); arcTo(3f, 3f, 0f, true, false, 12f, 15f); arcTo(3f, 3f, 0f, true, false, 12f, 9f)
                moveTo(12f, 2.5f); lineTo(13.8f, 5.2f); lineTo(17f, 4.7f); lineTo(17.3f, 7.9f)
                lineTo(20.2f, 9.5f); lineTo(18.8f, 12f); lineTo(20.2f, 14.5f); lineTo(17.3f, 16.1f)
                lineTo(17f, 19.3f); lineTo(13.8f, 18.8f); lineTo(12f, 21.5f); lineTo(10.2f, 18.8f)
                lineTo(7f, 19.3f); lineTo(6.7f, 16.1f); lineTo(3.8f, 14.5f); lineTo(5.2f, 12f)
                lineTo(3.8f, 9.5f); lineTo(6.7f, 7.9f); lineTo(7f, 4.7f); lineTo(10.2f, 5.2f); close()
            }
        }.build()
    }

    val Copy: ImageVector by lazy {
        ImageVector.Builder("Copy", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 9f); lineTo(19.5f, 9f); lineTo(19.5f, 20f); lineTo(9f, 20f); close()
                moveTo(15f, 9f); lineTo(15f, 4.5f); lineTo(4.5f, 4.5f); lineTo(4.5f, 15.5f); lineTo(9f, 15.5f)
            }
        }.build()
    }

    val Move: ImageVector by lazy {
        ImageVector.Builder("Move", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 7f); lineTo(9f, 7f); lineTo(11f, 9f); lineTo(20.5f, 9f); lineTo(20.5f, 19f); lineTo(3.5f, 19f); close()
                moveTo(9f, 14f); lineTo(15.5f, 14f)
                moveTo(13f, 11.5f); lineTo(15.5f, 14f); lineTo(13f, 16.5f)
            }
        }.build()
    }

    val Tag: ImageVector by lazy {
        ImageVector.Builder("Tag", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 12f); lineTo(3.5f, 4.5f); lineTo(11f, 4.5f); lineTo(20.5f, 14f); lineTo(13f, 21.5f); close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(7.8f, 7.2f); arcTo(1.2f, 1.2f, 0f, true, false, 7.8f, 9.6f); arcTo(1.2f, 1.2f, 0f, true, false, 7.8f, 7.2f)
            }
        }.build()
    }

    val MoreVert: ImageVector by lazy {
        ImageVector.Builder("MoreVert", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 4.2f); arcTo(1.8f, 1.8f, 0f, true, false, 12f, 7.8f); arcTo(1.8f, 1.8f, 0f, true, false, 12f, 4.2f)
                moveTo(12f, 10.2f); arcTo(1.8f, 1.8f, 0f, true, false, 12f, 13.8f); arcTo(1.8f, 1.8f, 0f, true, false, 12f, 10.2f)
                moveTo(12f, 16.2f); arcTo(1.8f, 1.8f, 0f, true, false, 12f, 19.8f); arcTo(1.8f, 1.8f, 0f, true, false, 12f, 16.2f)
            }
        }.build()
    }

    val Fingerprint: ImageVector by lazy {
        ImageVector.Builder("Fingerprint", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 3.5f); curveTo(7.5f, 3.5f, 4.5f, 6.8f, 4.5f, 11.2f)
                moveTo(19.5f, 11.2f); curveTo(19.5f, 6.8f, 16.5f, 3.5f, 12f, 3.5f)
                moveTo(7.2f, 12.5f); curveTo(7.2f, 9f, 9.2f, 6.8f, 12f, 6.8f); curveTo(14.8f, 6.8f, 16.8f, 9f, 16.8f, 12.5f)
                moveTo(10f, 13.2f); curveTo(10f, 11.4f, 10.8f, 10.2f, 12f, 10.2f); curveTo(13.2f, 10.2f, 14f, 11.4f, 14f, 13.2f)
                moveTo(12f, 13.2f); lineTo(12f, 19.5f)
                moveTo(9f, 19.2f); lineTo(9f, 14.5f)
                moveTo(15f, 19f); lineTo(15f, 15.2f)
                moveTo(6.5f, 17f); lineTo(6.5f, 14f)
                moveTo(17.5f, 17.5f); lineTo(17.5f, 14.5f)
            }
        }.build()
    }

    val Bookmark: ImageVector by lazy {
        ImageVector.Builder("Bookmark", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 4f); lineTo(18f, 4f); lineTo(18f, 20.5f); lineTo(12f, 16.5f); lineTo(6f, 20.5f); close()
            }
        }.build()
    }

    val Restore: ImageVector by lazy {
        ImageVector.Builder("Restore", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 12f); arcTo(8f, 8f, 0f, true, false, 6.4f, 6.3f)
                moveTo(4f, 4f); lineTo(4f, 8.5f); lineTo(8.5f, 8.5f)
                moveTo(12f, 8.5f); lineTo(12f, 12.5f); lineTo(15f, 14f)
            }
        }.build()
    }

    val SdCard: ImageVector by lazy {
        ImageVector.Builder("SdCard", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 4f); lineTo(18.5f, 4f); lineTo(18.5f, 20f); lineTo(5.5f, 20f); lineTo(5.5f, 7.5f); close()
                moveTo(9.5f, 7.5f); lineTo(9.5f, 10f)
                moveTo(12.5f, 7.5f); lineTo(12.5f, 10f)
                moveTo(15.5f, 7.5f); lineTo(15.5f, 10f)
            }
        }.build()
    }

    val PlusFile: ImageVector by lazy {
        ImageVector.Builder("PlusFile", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 3.5f); lineTo(14f, 3.5f); lineTo(18.5f, 8f); lineTo(18.5f, 20.5f); lineTo(6f, 20.5f); close()
                moveTo(14f, 3.5f); lineTo(14f, 8f); lineTo(18.5f, 8f)
                moveTo(12f, 11.5f); lineTo(12f, 17f)
                moveTo(9.2f, 14.2f); lineTo(14.8f, 14.2f)
            }
        }.build()
    }

    val Shield: ImageVector by lazy {
        ImageVector.Builder("Shield", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f); lineTo(19f, 6f); lineTo(19f, 11.5f)
                curveTo(19f, 16f, 15.8f, 19.3f, 12f, 21f)
                curveTo(8.2f, 19.3f, 5f, 16f, 5f, 11.5f)
                lineTo(5f, 6f); close()
            }
        }.build()
    }

    val Sparkles: ImageVector by lazy {
        ImageVector.Builder("Sparkles", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Main 4-point star
                moveTo(11f, 3f)
                lineTo(13.2f, 8.8f)
                lineTo(19f, 11f)
                lineTo(13.2f, 13.2f)
                lineTo(11f, 19f)
                lineTo(8.8f, 13.2f)
                lineTo(3f, 11f)
                lineTo(8.8f, 8.8f)
                close()
                // Small secondary sparkle
                moveTo(18.5f, 15f)
                lineTo(19.3f, 17.2f)
                lineTo(21.5f, 18f)
                lineTo(19.3f, 18.8f)
                lineTo(18.5f, 21f)
                lineTo(17.7f, 18.8f)
                lineTo(15.5f, 18f)
                lineTo(17.7f, 17.2f)
                close()
            }
        }.build()
    }

    fun forFolderPreset(preset: FolderPresetIcon): ImageVector = when (preset) {
        FolderPresetIcon.FOLDER -> Folder
        FolderPresetIcon.CAMERA -> Camera
        FolderPresetIcon.VIDEO -> VideoIcon
        FolderPresetIcon.STAR -> Star
        FolderPresetIcon.HEART -> Heart
        FolderPresetIcon.WORK -> Briefcase
        FolderPresetIcon.DOWNLOAD -> Download
        FolderPresetIcon.DOCUMENT -> Document
        FolderPresetIcon.SHOPPING -> ShoppingBag
        FolderPresetIcon.LOCK -> Lock
    }

    fun forFileCategory(cat: FileCategory): ImageVector = when (cat) {
        FileCategory.ALL -> FilesIcon
        FileCategory.IMAGES -> ImageIcon
        FileCategory.VIDEOS -> VideoIcon
        FileCategory.AUDIO -> AudioNote
        FileCategory.DOCUMENTS -> Document
        FileCategory.ARCHIVES -> ArchiveBox
        FileCategory.APKS -> PackageApk
        FileCategory.OTHER -> FilesIcon
    }
}
