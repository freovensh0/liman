package dev.freovensh0.liman.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object LimanIcons {
    val ArrowBack by lazy {
        icon("ArrowBack") {
            moveTo(19f, 12f)
            lineTo(5f, 12f)
            moveTo(12f, 19f)
            lineTo(5f, 12f)
            lineTo(12f, 5f)
        }
    }

    val Plus by lazy {
        icon("Plus") {
            moveTo(12f, 5f)
            lineTo(12f, 19f)
            moveTo(5f, 12f)
            lineTo(19f, 12f)
        }
    }

    val Send by lazy {
        icon("Send") {
            moveTo(7f, 17f)
            lineTo(17f, 7f)
            moveTo(8f, 7f)
            lineTo(17f, 7f)
            lineTo(17f, 16f)
        }
    }

    val Receive by lazy {
        icon("Receive") {
            moveTo(12f, 4f)
            lineTo(12f, 16f)
            moveTo(7f, 11f)
            lineTo(12f, 16f)
            lineTo(17f, 11f)
            moveTo(5f, 20f)
            lineTo(19f, 20f)
        }
    }

    val Folder by lazy {
        icon("Folder") {
            moveTo(3f, 7f)
            lineTo(3f, 19f)
            lineTo(21f, 19f)
            lineTo(21f, 9f)
            lineTo(12f, 9f)
            lineTo(10f, 7f)
            close()
        }
    }

    val Globe by lazy {
        icon("Globe") {
            moveTo(12f, 3f)
            curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
            curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
            curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
            curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
            close()
            moveTo(3f, 12f)
            lineTo(21f, 12f)
            moveTo(12f, 3f)
            curveTo(8.7f, 6.2f, 8.7f, 17.8f, 12f, 21f)
            moveTo(12f, 3f)
            curveTo(15.3f, 6.2f, 15.3f, 17.8f, 12f, 21f)
        }
    }

    val Trash by lazy {
        icon("Trash") {
            moveTo(4f, 7f)
            lineTo(20f, 7f)
            moveTo(9f, 7f)
            lineTo(9f, 5f)
            lineTo(15f, 5f)
            lineTo(15f, 7f)
            moveTo(6f, 7f)
            lineTo(7f, 20f)
            lineTo(17f, 20f)
            lineTo(18f, 7f)
            moveTo(10f, 11f)
            lineTo(10f, 16f)
            moveTo(14f, 11f)
            lineTo(14f, 16f)
        }
    }

    val Refresh by lazy {
        icon("Refresh") {
            moveTo(4f, 12f)
            arcTo(8f, 8f, 0f, false, true, 17.66f, 6.34f)
            moveTo(20f, 4f)
            lineTo(20f, 9f)
            lineTo(15f, 9f)
            moveTo(20f, 12f)
            arcTo(8f, 8f, 0f, false, true, 6.34f, 17.66f)
            moveTo(4f, 20f)
            lineTo(4f, 15f)
            lineTo(9f, 15f)
        }
    }

    val Link by lazy {
        icon("Link") {
            moveTo(10f, 13f)
            arcTo(5f, 5f, 0f, false, false, 17.54f, 13.54f)
            lineTo(20.54f, 10.54f)
            arcTo(5f, 5f, 0f, false, false, 13.47f, 3.47f)
            lineTo(11.75f, 5.18f)
            moveTo(14f, 11f)
            arcTo(5f, 5f, 0f, false, false, 6.46f, 10.46f)
            lineTo(3.46f, 13.46f)
            arcTo(5f, 5f, 0f, false, false, 10.53f, 20.53f)
            lineTo(12.24f, 18.82f)
        }
    }

    val Close by lazy {
        icon("Close") {
            moveTo(6f, 6f)
            lineTo(18f, 18f)
            moveTo(18f, 6f)
            lineTo(6f, 18f)
        }
    }

    val ChevronRight by lazy {
        icon("ChevronRight") {
            moveTo(9f, 5f)
            lineTo(16f, 12f)
            lineTo(9f, 19f)
        }
    }
}

private fun icon(name: String, block: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = "Liman$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            fill = null,
        ) {
            block()
        }
    }.build()
