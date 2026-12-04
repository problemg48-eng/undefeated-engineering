package ai.cosmic.toolkit.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Consistent 24dp outline icon system for COSMIC AI Toolkit.
 * Built directly as vector paths to stay independent of material-icons-extended.
 */
object CosmicIcons {

    private fun outlineIcon(
        name: String,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 1.75f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
            pathBuilder = block
        )
    }.build()

    val CosmicOrbit: ImageVector by lazy {
        outlineIcon("CosmicOrbit") {
            moveTo(12f, 8.5f)
            arcTo(3.5f, 3.5f, 0f, true, true, 8.5f, 12f)
            arcTo(3.5f, 3.5f, 0f, true, true, 12f, 8.5f)
            moveTo(3.5f, 12f)
            curveTo(3.5f, 8.2f, 7.3f, 5.5f, 12f, 5.5f)
            curveTo(16.7f, 5.5f, 20.5f, 8.2f, 20.5f, 12f)
            curveTo(20.5f, 15.8f, 16.7f, 18.5f, 12f, 18.5f)
            curveTo(7.3f, 18.5f, 3.5f, 15.8f, 3.5f, 12f)
            moveTo(12f, 2.5f)
            lineTo(12f, 4f)
            moveTo(12f, 20f)
            lineTo(12f, 21.5f)
        }
    }

    val Home: ImageVector by lazy {
        outlineIcon("Home") {
            moveTo(3f, 10.5f)
            lineTo(12f, 3.5f)
            lineTo(21f, 10.5f)
            moveTo(5.5f, 9f)
            lineTo(5.5f, 20f)
            lineTo(18.5f, 20f)
            lineTo(18.5f, 9f)
            moveTo(9.5f, 20f)
            lineTo(9.5f, 14f)
            lineTo(14.5f, 14f)
            lineTo(14.5f, 20f)
        }
    }

    val Sessions: ImageVector by lazy {
        outlineIcon("Sessions") {
            moveTo(4f, 5.5f)
            lineTo(20f, 5.5f)
            lineTo(20f, 16.5f)
            lineTo(9f, 16.5f)
            lineTo(4.5f, 20f)
            lineTo(4.5f, 5.5f)
            close()
            moveTo(8f, 9.5f)
            lineTo(16f, 9.5f)
            moveTo(8f, 12.5f)
            lineTo(13f, 12.5f)
        }
    }

    val Models: ImageVector by lazy {
        outlineIcon("Models") {
            moveTo(12f, 3f)
            lineTo(20f, 7.5f)
            lineTo(20f, 16.5f)
            lineTo(12f, 21f)
            lineTo(4f, 16.5f)
            lineTo(4f, 7.5f)
            close()
            moveTo(12f, 12f)
            lineTo(20f, 7.5f)
            moveTo(12f, 12f)
            lineTo(4f, 7.5f)
            moveTo(12f, 12f)
            lineTo(12f, 21f)
        }
    }

    val Settings: ImageVector by lazy {
        outlineIcon("Settings") {
            moveTo(12f, 8.8f)
            arcTo(3.2f, 3.2f, 0f, true, true, 8.8f, 12f)
            arcTo(3.2f, 3.2f, 0f, true, true, 12f, 8.8f)
            moveTo(12f, 2.8f)
            lineTo(12f, 5f)
            moveTo(12f, 19f)
            lineTo(12f, 21.2f)
            moveTo(2.8f, 12f)
            lineTo(5f, 12f)
            moveTo(19f, 12f)
            lineTo(21.2f, 12f)
            moveTo(5.5f, 5.5f)
            lineTo(7.1f, 7.1f)
            moveTo(16.9f, 16.9f)
            lineTo(18.5f, 18.5f)
            moveTo(18.5f, 5.5f)
            lineTo(16.9f, 7.1f)
            moveTo(7.1f, 16.9f)
            lineTo(5.5f, 18.5f)
        }
    }

    val Search: ImageVector by lazy {
        outlineIcon("Search") {
            moveTo(10.5f, 4.5f)
            arcTo(6f, 6f, 0f, true, true, 4.5f, 10.5f)
            arcTo(6f, 6f, 0f, true, true, 10.5f, 4.5f)
            moveTo(15f, 15f)
            lineTo(20f, 20f)
        }
    }

    val Add: ImageVector by lazy {
        outlineIcon("Add") {
            moveTo(12f, 5f)
            lineTo(12f, 19f)
            moveTo(5f, 12f)
            lineTo(19f, 12f)
        }
    }

    val Back: ImageVector by lazy {
        outlineIcon("Back") {
            moveTo(19f, 12f)
            lineTo(5f, 12f)
            moveTo(11f, 6f)
            lineTo(5f, 12f)
            lineTo(11f, 18f)
        }
    }

    val ArrowForward: ImageVector by lazy {
        outlineIcon("ArrowForward") {
            moveTo(5f, 12f)
            lineTo(19f, 12f)
            moveTo(13f, 6f)
            lineTo(19f, 12f)
            lineTo(13f, 18f)
        }
    }

    val Close: ImageVector by lazy {
        outlineIcon("Close") {
            moveTo(6f, 6f)
            lineTo(18f, 18f)
            moveTo(18f, 6f)
            lineTo(6f, 18f)
        }
    }

    val Send: ImageVector by lazy {
        outlineIcon("Send") {
            moveTo(12f, 19f)
            lineTo(12f, 5f)
            moveTo(6.5f, 10.5f)
            lineTo(12f, 5f)
            lineTo(17.5f, 10.5f)
        }
    }

    val Stop: ImageVector by lazy {
        outlineIcon("Stop") {
            moveTo(7f, 7f)
            lineTo(17f, 7f)
            lineTo(17f, 17f)
            lineTo(7f, 17f)
            close()
        }
    }

    val Attach: ImageVector by lazy {
        outlineIcon("Attach") {
            moveTo(16.5f, 7.5f)
            lineTo(9f, 15f)
            curveTo(7.7f, 16.3f, 5.7f, 16.3f, 4.5f, 15f)
            curveTo(3.2f, 13.7f, 3.2f, 11.7f, 4.5f, 10.5f)
            lineTo(12.8f, 2.2f)
            curveTo(14.7f, 0.3f, 17.8f, 0.3f, 19.7f, 2.2f)
            curveTo(21.6f, 4.1f, 21.6f, 7.2f, 19.7f, 9.1f)
            lineTo(10.5f, 18.3f)
        }
    }

    val Image: ImageVector by lazy {
        outlineIcon("Image") {
            moveTo(3.5f, 5f)
            lineTo(20.5f, 5f)
            lineTo(20.5f, 19f)
            lineTo(3.5f, 19f)
            close()
            moveTo(8.5f, 9f)
            arcTo(1.5f, 1.5f, 0f, true, true, 7f, 10.5f)
            arcTo(1.5f, 1.5f, 0f, true, true, 8.5f, 9f)
            moveTo(4f, 16.5f)
            lineTo(9.5f, 12f)
            lineTo(13.5f, 15.5f)
            lineTo(16.5f, 13f)
            lineTo(20f, 16.5f)
        }
    }

    val Video: ImageVector by lazy {
        outlineIcon("Video") {
            moveTo(3f, 6.5f)
            lineTo(15.5f, 6.5f)
            lineTo(15.5f, 17.5f)
            lineTo(3f, 17.5f)
            close()
            moveTo(15.5f, 10f)
            lineTo(21f, 7f)
            lineTo(21f, 17f)
            lineTo(15.5f, 14f)
        }
    }

    val Edit: ImageVector by lazy {
        outlineIcon("Edit") {
            moveTo(4f, 20f)
            lineTo(8f, 19f)
            lineTo(18.5f, 8.5f)
            lineTo(15.5f, 5.5f)
            lineTo(5f, 16f)
            close()
            moveTo(13.5f, 7.5f)
            lineTo(16.5f, 10.5f)
        }
    }

    val Code: ImageVector by lazy {
        outlineIcon("Code") {
            moveTo(8.5f, 7f)
            lineTo(3.5f, 12f)
            lineTo(8.5f, 17f)
            moveTo(15.5f, 7f)
            lineTo(20.5f, 12f)
            lineTo(15.5f, 17f)
            moveTo(13.5f, 5f)
            lineTo(10.5f, 19f)
        }
    }

    val Document: ImageVector by lazy {
        outlineIcon("Document") {
            moveTo(6f, 3.5f)
            lineTo(14.5f, 3.5f)
            lineTo(18.5f, 7.5f)
            lineTo(18.5f, 20.5f)
            lineTo(6f, 20.5f)
            close()
            moveTo(14.5f, 3.5f)
            lineTo(14.5f, 7.5f)
            lineTo(18.5f, 7.5f)
            moveTo(9f, 12f)
            lineTo(15.5f, 12f)
            moveTo(9f, 15.5f)
            lineTo(13.5f, 15.5f)
        }
    }

    val Automation: ImageVector by lazy {
        outlineIcon("Automation") {
            moveTo(13f, 2.5f)
            lineTo(5.5f, 13f)
            lineTo(11.5f, 13f)
            lineTo(10.5f, 21.5f)
            lineTo(18.5f, 10.5f)
            lineTo(12.5f, 10.5f)
            close()
        }
    }

    val MoreTools: ImageVector by lazy {
        outlineIcon("MoreTools") {
            moveTo(4f, 4f)
            lineTo(10f, 4f)
            lineTo(10f, 10f)
            lineTo(4f, 10f)
            close()
            moveTo(14f, 4f)
            lineTo(20f, 4f)
            lineTo(20f, 10f)
            lineTo(14f, 10f)
            close()
            moveTo(4f, 14f)
            lineTo(10f, 14f)
            lineTo(10f, 20f)
            lineTo(4f, 20f)
            close()
            moveTo(14f, 14f)
            lineTo(20f, 14f)
            lineTo(20f, 20f)
            lineTo(14f, 20f)
            close()
        }
    }

    val Provider: ImageVector by lazy {
        outlineIcon("Provider") {
            moveTo(5f, 6f)
            lineTo(19f, 6f)
            lineTo(19f, 10.5f)
            lineTo(5f, 10.5f)
            close()
            moveTo(5f, 13.5f)
            lineTo(19f, 13.5f)
            lineTo(19f, 18f)
            lineTo(5f, 18f)
            close()
            moveTo(8f, 8.2f)
            lineTo(8.5f, 8.2f)
            moveTo(8f, 15.8f)
            lineTo(8.5f, 15.8f)
        }
    }

    val Key: ImageVector by lazy {
        outlineIcon("Key") {
            moveTo(8.5f, 8f)
            arcTo(4f, 4f, 0f, true, true, 4.5f, 12f)
            arcTo(4f, 4f, 0f, true, true, 8.5f, 8f)
            moveTo(12.5f, 12f)
            lineTo(20.5f, 12f)
            lineTo(20.5f, 15f)
            moveTo(17.5f, 12f)
            lineTo(17.5f, 14.5f)
        }
    }

    val Shield: ImageVector by lazy {
        outlineIcon("Shield") {
            moveTo(12f, 3f)
            lineTo(19f, 6f)
            lineTo(19f, 11.5f)
            curveTo(19f, 16f, 16f, 19.5f, 12f, 21f)
            curveTo(8f, 19.5f, 5f, 16f, 5f, 11.5f)
            lineTo(5f, 6f)
            close()
            moveTo(9.5f, 12f)
            lineTo(11.3f, 13.8f)
            lineTo(14.8f, 10f)
        }
    }

    val Folder: ImageVector by lazy {
        outlineIcon("Folder") {
            moveTo(3.5f, 6f)
            lineTo(9.5f, 6f)
            lineTo(11.5f, 8.5f)
            lineTo(20.5f, 8.5f)
            lineTo(20.5f, 19f)
            lineTo(3.5f, 19f)
            close()
        }
    }

    val Check: ImageVector by lazy {
        outlineIcon("Check") {
            moveTo(5f, 12.5f)
            lineTo(10f, 17.5f)
            lineTo(19.5f, 7f)
        }
    }

    val Warning: ImageVector by lazy {
        outlineIcon("Warning") {
            moveTo(12f, 4f)
            lineTo(21f, 19.5f)
            lineTo(3f, 19.5f)
            close()
            moveTo(12f, 10f)
            lineTo(12f, 14f)
            moveTo(12f, 16.8f)
            lineTo(12f, 17.1f)
        }
    }

    val Refresh: ImageVector by lazy {
        outlineIcon("Refresh") {
            moveTo(19.5f, 10f)
            arcTo(7.5f, 7.5f, 0f, true, false, 18.5f, 16.5f)
            moveTo(19.5f, 4.5f)
            lineTo(19.5f, 10f)
            lineTo(14f, 10f)
        }
    }

    val Delete: ImageVector by lazy {
        outlineIcon("Delete") {
            moveTo(4.5f, 6.5f)
            lineTo(19.5f, 6.5f)
            moveTo(9f, 6.5f)
            lineTo(9.5f, 4f)
            lineTo(14.5f, 4f)
            lineTo(15f, 6.5f)
            moveTo(6.5f, 6.5f)
            lineTo(7.5f, 20f)
            lineTo(16.5f, 20f)
            lineTo(17.5f, 6.5f)
        }
    }

    val Eye: ImageVector by lazy {
        outlineIcon("Eye") {
            moveTo(2.5f, 12f)
            curveTo(5.5f, 7f, 18.5f, 7f, 21.5f, 12f)
            curveTo(18.5f, 17f, 5.5f, 17f, 2.5f, 12f)
            moveTo(12f, 9.8f)
            arcTo(2.2f, 2.2f, 0f, true, true, 9.8f, 12f)
            arcTo(2.2f, 2.2f, 0f, true, true, 12f, 9.8f)
        }
    }

    val Bell: ImageVector by lazy {
        outlineIcon("Bell") {
            moveTo(6f, 16f)
            lineTo(18f, 16f)
            lineTo(17f, 10f)
            arcTo(5f, 5f, 0f, true, false, 7f, 10f)
            close()
            moveTo(10f, 19f)
            arcTo(2f, 2f, 0f, true, false, 14f, 19f)
        }
    }

    val Storage: ImageVector by lazy {
        outlineIcon("Storage") {
            moveTo(4f, 7f)
            arcTo(8f, 2.5f, 0f, true, true, 20f, 7f)
            arcTo(8f, 2.5f, 0f, true, true, 4f, 7f)
            moveTo(4f, 7f)
            lineTo(4f, 17f)
            arcTo(8f, 2.5f, 0f, true, false, 20f, 17f)
            lineTo(20f, 7f)
            moveTo(4f, 12f)
            arcTo(8f, 2.5f, 0f, true, false, 20f, 12f)
        }
    }

    val Play: ImageVector by lazy {
        outlineIcon("Play") {
            moveTo(7f, 5.5f)
            lineTo(19f, 12f)
            lineTo(7f, 18.5f)
            close()
        }
    }

    val Download: ImageVector by lazy {
        outlineIcon("Download") {
            moveTo(12f, 4f)
            lineTo(12f, 15.5f)
            moveTo(7.5f, 11f)
            lineTo(12f, 15.5f)
            lineTo(16.5f, 11f)
            moveTo(4.5f, 19.5f)
            lineTo(19.5f, 19.5f)
        }
    }

    val Info: ImageVector by lazy {
        outlineIcon("Info") {
            moveTo(12f, 3.5f)
            arcTo(8.5f, 8.5f, 0f, true, true, 3.5f, 12f)
            arcTo(8.5f, 8.5f, 0f, true, true, 12f, 3.5f)
            moveTo(12f, 11f)
            lineTo(12f, 16.5f)
            moveTo(12f, 7.8f)
            lineTo(12f, 8.1f)
        }
    }

    val Sliders: ImageVector by lazy {
        outlineIcon("Sliders") {
            moveTo(4f, 7f)
            lineTo(20f, 7f)
            moveTo(4f, 12f)
            lineTo(20f, 12f)
            moveTo(4f, 17f)
            lineTo(20f, 17f)
            moveTo(9f, 5f)
            lineTo(9f, 9f)
            moveTo(15f, 10f)
            lineTo(15f, 14f)
            moveTo(10f, 15f)
            lineTo(10f, 19f)
        }
    }
}
