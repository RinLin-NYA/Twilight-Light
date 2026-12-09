/*
 * Copyright 2026 Twilight Light Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package moe.asahinahotaru.twilight.light.ui.icons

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
 * Clean-room Apache-2.0 Compose ImageVector icon set drawn on a 24x24 grid
 * using crisp geometric strokes and simple filled shapes.
 */
object TwilightIcons {

    val Hash: ImageVector by lazy {
        strokeIcon("Hash") {
            moveTo(10f, 3f); lineTo(8f, 21f)
            moveTo(16f, 3f); lineTo(14f, 21f)
            moveTo(4f, 9f); lineTo(20f, 9f)
            moveTo(3.5f, 15f); lineTo(19.5f, 15f)
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("Lock") {
            moveTo(7f, 11f); lineTo(7f, 8f); arcTo(5f, 5f, 0f, false, true, 17f, 8f); lineTo(17f, 11f)
            moveTo(6f, 11f); lineTo(18f, 11f); arcTo(2f, 2f, 0f, false, true, 20f, 13f)
            lineTo(20f, 19f); arcTo(2f, 2f, 0f, false, true, 18f, 21f)
            lineTo(6f, 21f); arcTo(2f, 2f, 0f, false, true, 4f, 19f)
            lineTo(4f, 13f); arcTo(2f, 2f, 0f, false, true, 6f, 11f); close()
        }
    }

    val ChatBubble: ImageVector by lazy {
        strokeIcon("ChatBubble") {
            moveTo(5f, 5f); lineTo(19f, 5f); arcTo(2f, 2f, 0f, false, true, 21f, 7f)
            lineTo(21f, 15f); arcTo(2f, 2f, 0f, false, true, 19f, 17f)
            lineTo(9f, 17f); lineTo(4f, 21f); lineTo(4f, 7f)
            arcTo(2f, 2f, 0f, false, true, 5f, 5f); close()
        }
    }

    val People: ImageVector by lazy {
        strokeIcon("People") {
            // Left person head + shoulders
            moveTo(9f, 11f); arcTo(3f, 3f, 0f, true, true, 9.01f, 11f)
            moveTo(3f, 19f); arcTo(6f, 5f, 0f, false, true, 15f, 19f)
            // Right person head + shoulder
            moveTo(16.5f, 10.5f); arcTo(2.5f, 2.5f, 0f, true, true, 16.51f, 10.5f)
            moveTo(16f, 14.5f); arcTo(5f, 4.5f, 0f, false, true, 21f, 19f)
        }
    }

    val Mic: ImageVector by lazy {
        strokeIcon("Mic") {
            moveTo(12f, 3f); arcTo(3f, 3f, 0f, false, true, 15f, 6f)
            lineTo(15f, 11f); arcTo(3f, 3f, 0f, false, true, 9f, 11f)
            lineTo(9f, 6f); arcTo(3f, 3f, 0f, false, true, 12f, 3f); close()
            moveTo(6f, 11f); arcTo(6f, 6f, 0f, false, false, 18f, 11f)
            moveTo(12f, 17f); lineTo(12f, 21f)
            moveTo(8.5f, 21f); lineTo(15.5f, 21f)
        }
    }

    val MicOff: ImageVector by lazy {
        strokeIcon("MicOff") {
            moveTo(9f, 9f); lineTo(9f, 11f); arcTo(3f, 3f, 0f, false, false, 14.12f, 13.12f)
            moveTo(15f, 10.5f); lineTo(15f, 6f); arcTo(3f, 3f, 0f, false, false, 9.5f, 4.35f)
            moveTo(6f, 11f); arcTo(6f, 6f, 0f, false, false, 16.2f, 15.2f)
            moveTo(12f, 17f); lineTo(12f, 21f)
            moveTo(8.5f, 21f); lineTo(15.5f, 21f)
            moveTo(3f, 3f); lineTo(21f, 21f)
        }
    }

    val Headphones: ImageVector by lazy {
        strokeIcon("Headphones") {
            moveTo(4f, 14f); lineTo(4f, 12f); arcTo(8f, 8f, 0f, false, true, 20f, 12f); lineTo(20f, 14f)
            moveTo(4f, 14f); lineTo(6.5f, 14f); arcTo(1.5f, 1.5f, 0f, false, true, 8f, 15.5f)
            lineTo(8f, 18.5f); arcTo(1.5f, 1.5f, 0f, false, true, 6.5f, 20f)
            lineTo(5.5f, 20f); arcTo(1.5f, 1.5f, 0f, false, true, 4f, 18.5f); close()
            moveTo(20f, 14f); lineTo(17.5f, 14f); arcTo(1.5f, 1.5f, 0f, false, false, 16f, 15.5f)
            lineTo(16f, 18.5f); arcTo(1.5f, 1.5f, 0f, false, false, 17.5f, 20f)
            lineTo(18.5f, 20f); arcTo(1.5f, 1.5f, 0f, false, false, 20f, 18.5f); close()
        }
    }

    val HeadsetOff: ImageVector by lazy {
        strokeIcon("HeadsetOff") {
            moveTo(4f, 14f); lineTo(4f, 12f); arcTo(8f, 8f, 0f, false, true, 10f, 4.3f)
            moveTo(14.5f, 4.5f); arcTo(8f, 8f, 0f, false, true, 20f, 12f); lineTo(20f, 14f)
            moveTo(4f, 14f); lineTo(6.5f, 14f); arcTo(1.5f, 1.5f, 0f, false, true, 8f, 15.5f)
            lineTo(8f, 18.5f); arcTo(1.5f, 1.5f, 0f, false, true, 6.5f, 20f)
            lineTo(5.5f, 20f); arcTo(1.5f, 1.5f, 0f, false, true, 4f, 18.5f); close()
            moveTo(3f, 3f); lineTo(21f, 21f)
        }
    }

    val VolumeUp: ImageVector by lazy {
        strokeIcon("VolumeUp") {
            moveTo(4f, 9.5f); lineTo(8f, 9.5f); lineTo(13f, 5.5f); lineTo(13f, 18.5f)
            lineTo(8f, 14.5f); lineTo(4f, 14.5f); close()
            moveTo(16.5f, 8.8f); arcTo(4.5f, 4.5f, 0f, false, true, 16.5f, 15.2f)
            moveTo(19f, 6.2f); arcTo(8f, 8f, 0f, false, true, 19f, 17.8f)
        }
    }

    val CallEnd: ImageVector by lazy {
        strokeIcon("CallEnd") {
            moveTo(3f, 14.5f)
            quadTo(12f, 8.5f, 21f, 14.5f)
            moveTo(3f, 14.5f); lineTo(5.5f, 17f); lineTo(8.5f, 15f)
            moveTo(21f, 14.5f); lineTo(18.5f, 17f); lineTo(15.5f, 15f)
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            moveTo(12f, 9f); arcTo(3f, 3f, 0f, true, true, 11.99f, 9f)
            moveTo(12f, 3f); lineTo(12f, 5.5f)
            moveTo(12f, 18.5f); lineTo(12f, 21f)
            moveTo(3f, 12f); lineTo(5.5f, 12f)
            moveTo(18.5f, 12f); lineTo(21f, 12f)
            moveTo(5.6f, 5.6f); lineTo(7.4f, 7.4f)
            moveTo(16.6f, 16.6f); lineTo(18.4f, 18.4f)
            moveTo(18.4f, 5.6f); lineTo(16.6f, 7.4f)
            moveTo(7.4f, 16.6f); lineTo(5.6f, 18.4f)
            moveTo(12f, 6.2f); arcTo(5.8f, 5.8f, 0f, true, true, 11.99f, 6.2f)
        }
    }

    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            moveTo(11f, 4f); arcTo(7f, 7f, 0f, true, true, 10.99f, 4f)
            moveTo(16.2f, 16.2f); lineTo(20.5f, 20.5f)
        }
    }

    val Add: ImageVector by lazy {
        strokeIcon("Add") {
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            moveTo(6f, 6f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(6f, 18f)
        }
    }

    val Sticker: ImageVector by lazy {
        strokeIcon("Sticker") {
            moveTo(12f, 3f); arcTo(9f, 9f, 0f, true, true, 11.99f, 3f)
            moveTo(9f, 10f); lineTo(9.01f, 10f)
            moveTo(15f, 10f); lineTo(15.01f, 10f)
            moveTo(8.5f, 14.5f); quadTo(12f, 17.5f, 15.5f, 14.5f)
        }
    }

    val AlternateEmail: ImageVector by lazy {
        strokeIcon("AlternateEmail") {
            moveTo(12f, 9f); arcTo(3f, 3f, 0f, true, true, 11.99f, 9f)
            moveTo(15f, 9f); lineTo(15f, 13.5f); arcTo(2.5f, 2.5f, 0f, false, false, 20f, 13.5f)
            lineTo(20f, 12f); arcTo(8f, 8f, 0f, true, false, 15.5f, 19.2f)
        }
    }

    val Send: ImageVector by lazy {
        strokeIcon("Send") {
            moveTo(3.5f, 11.5f); lineTo(20.5f, 4f); lineTo(16.5f, 20f); lineTo(11f, 14f); close()
            moveTo(20.5f, 4f); lineTo(11f, 14f)
        }
    }

    val Reply: ImageVector by lazy {
        strokeIcon("Reply") {
            moveTo(9f, 7f); lineTo(4f, 12f); lineTo(9f, 17f)
            moveTo(4f, 12f); lineTo(14.5f, 12f); arcTo(5.5f, 5.5f, 0f, false, true, 20f, 17.5f); lineTo(20f, 19f)
        }
    }

    val ContentCopy: ImageVector by lazy {
        strokeIcon("ContentCopy") {
            moveTo(9f, 9f); lineTo(19f, 9f); arcTo(1.5f, 1.5f, 0f, false, true, 20.5f, 10.5f)
            lineTo(20.5f, 19.5f); arcTo(1.5f, 1.5f, 0f, false, true, 19f, 21f)
            lineTo(9f, 21f); arcTo(1.5f, 1.5f, 0f, false, true, 7.5f, 19.5f)
            lineTo(7.5f, 10.5f); arcTo(1.5f, 1.5f, 0f, false, true, 9f, 9f); close()
            moveTo(5f, 15f); lineTo(4.5f, 15f); arcTo(1.5f, 1.5f, 0f, false, true, 3f, 13.5f)
            lineTo(3f, 4.5f); arcTo(1.5f, 1.5f, 0f, false, true, 4.5f, 3f)
            lineTo(14.5f, 3f); arcTo(1.5f, 1.5f, 0f, false, true, 16f, 4.5f); lineTo(16f, 6f)
        }
    }

    val Delete: ImageVector by lazy {
        strokeIcon("Delete") {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(9f, 7f); lineTo(9f, 4.5f); lineTo(15f, 4.5f); lineTo(15f, 7f)
            moveTo(6.5f, 7f); lineTo(7.5f, 20f); lineTo(16.5f, 20f); lineTo(17.5f, 7f)
            moveTo(10f, 11f); lineTo(10f, 16.5f)
            moveTo(14f, 11f); lineTo(14f, 16.5f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight") {
            moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
        }
    }

    val ExpandMore: ImageVector by lazy {
        strokeIcon("ExpandMore") {
            moveTo(6f, 9f); lineTo(12f, 15f); lineTo(18f, 9f)
        }
    }

    val ArrowDownward: ImageVector by lazy {
        strokeIcon("ArrowDownward") {
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(6.5f, 13.5f); lineTo(12f, 19f); lineTo(17.5f, 13.5f)
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh") {
            moveTo(19f, 12f); arcTo(7f, 7f, 0f, true, true, 16.95f, 7.05f)
            moveTo(19f, 4.5f); lineTo(19f, 8.5f); lineTo(15f, 8.5f)
        }
    }

    val SwapHoriz: ImageVector by lazy {
        strokeIcon("SwapHoriz") {
            moveTo(4f, 9f); lineTo(19f, 9f)
            moveTo(15f, 5f); lineTo(19f, 9f); lineTo(15f, 13f)
            moveTo(20f, 16f); lineTo(5f, 16f)
            moveTo(9f, 12f); lineTo(5f, 16f); lineTo(9f, 20f)
        }
    }

    val Menu: ImageVector by lazy {
        strokeIcon("Menu") {
            moveTo(4f, 6.5f); lineTo(20f, 6.5f)
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(4f, 17.5f); lineTo(20f, 17.5f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19.5f, 7f)
        }
    }

    val Roleplay: ImageVector by lazy {
        strokeIcon("Roleplay") {
            moveTo(4f, 6f); lineTo(15f, 6f); lineTo(15f, 13f)
            arcTo(5.5f, 5.5f, 0f, false, true, 4f, 13f); close()
            moveTo(7.5f, 10f); lineTo(7.51f, 10f)
            moveTo(11.5f, 10f); lineTo(11.51f, 10f)
            moveTo(7.5f, 13.5f); quadTo(9.5f, 15.2f, 11.5f, 13.5f)
            moveTo(15f, 9f); lineTo(20f, 9f); lineTo(20f, 15f)
            arcTo(5f, 5f, 0f, false, true, 12.5f, 19.3f)
        }
    }

    val PersonAdd: ImageVector by lazy {
        strokeIcon("PersonAdd") {
            moveTo(9.5f, 10.5f); arcTo(3.5f, 3.5f, 0f, true, true, 9.51f, 10.5f)
            moveTo(3f, 19.5f); arcTo(6.5f, 5.5f, 0f, false, true, 16f, 19.5f)
            moveTo(19f, 8f); lineTo(19f, 14f)
            moveTo(16f, 11f); lineTo(22f, 11f)
        }
    }

    val PublicGlobe: ImageVector by lazy {
        strokeIcon("PublicGlobe") {
            moveTo(12f, 3f); arcTo(9f, 9f, 0f, true, true, 11.99f, 3f)
            moveTo(3.5f, 12f); lineTo(20.5f, 12f)
            moveTo(12f, 3f); quadTo(16.5f, 12f, 12f, 21f)
            moveTo(12f, 3f); quadTo(7.5f, 12f, 12f, 21f)
        }
    }

    val MoreVert: ImageVector by lazy {
        filledIcon("MoreVert") {
            moveTo(12f, 5.5f); arcTo(1.5f, 1.5f, 0f, true, true, 11.99f, 5.5f); close()
            moveTo(12f, 11.5f); arcTo(1.5f, 1.5f, 0f, true, true, 11.99f, 11.5f); close()
            moveTo(12f, 17.5f); arcTo(1.5f, 1.5f, 0f, true, true, 11.99f, 17.5f); close()
        }
    }

    val Palette: ImageVector by lazy {
        strokeIcon("Palette") {
            // Smooth closed circle with bottom-right artist cutout
            moveTo(12f, 3f)
            arcTo(9f, 9f, 0f, true, false, 12f, 21f)
            arcTo(2.2f, 2.2f, 0f, false, false, 14.2f, 18.8f)
            lineTo(14.2f, 17.4f)
            arcTo(1.8f, 1.8f, 0f, false, true, 16f, 15.6f)
            lineTo(18.1f, 15.6f)
            arcTo(2.9f, 2.9f, 0f, false, false, 21f, 12.7f)
            arcTo(9f, 9f, 0f, false, false, 12f, 3f)
            close()
            // Four crisp paint dots
            moveTo(7.5f, 11.5f); lineTo(7.55f, 11.5f)
            moveTo(9.5f, 7.8f); lineTo(9.55f, 7.8f)
            moveTo(14.2f, 7.6f); lineTo(14.25f, 7.6f)
            moveTo(17f, 10.8f); lineTo(17.05f, 10.8f)
        }
    }

    val Translate: ImageVector by lazy {
        strokeIcon("Translate") {
            moveTo(4f, 6f); lineTo(13f, 6f)
            moveTo(8.5f, 4f); lineTo(8.5f, 6f)
            moveTo(11f, 6f); quadTo(10f, 12f, 5f, 15.5f)
            moveTo(6.5f, 9.5f); quadTo(8.5f, 12.5f, 12f, 14.5f)
            moveTo(13f, 19f); lineTo(16.5f, 10.5f); lineTo(20f, 19f)
            moveTo(14.3f, 16f); lineTo(18.7f, 16f)
        }
    }

    val Logout: ImageVector by lazy {
        strokeIcon("Logout") {
            moveTo(10f, 4f); lineTo(5.5f, 4f); arcTo(1.5f, 1.5f, 0f, false, false, 4f, 5.5f)
            lineTo(4f, 18.5f); arcTo(1.5f, 1.5f, 0f, false, false, 5.5f, 20f); lineTo(10f, 20f)
            moveTo(15.5f, 8f); lineTo(20f, 12f); lineTo(15.5f, 16f)
            moveTo(20f, 12f); lineTo(9.5f, 12f)
        }
    }

    val Notifications: ImageVector by lazy {
        strokeIcon("Notifications") {
            moveTo(6f, 15.5f)
            lineTo(6f, 10.5f)
            arcTo(6f, 6f, 0f, false, true, 18f, 10.5f)
            lineTo(18f, 15.5f)
            lineTo(19.5f, 17.5f)
            lineTo(4.5f, 17.5f)
            close()
            moveTo(10f, 17.5f)
            arcTo(2f, 2f, 0f, false, false, 14f, 17.5f)
            moveTo(12f, 3.2f)
            lineTo(12f, 4.5f)
        }
    }

    val NotificationsOff: ImageVector by lazy {
        strokeIcon("NotificationsOff") {
            moveTo(6f, 15.5f)
            lineTo(6f, 10.5f)
            arcTo(6f, 6f, 0f, false, true, 18f, 10.5f)
            lineTo(18f, 15.5f)
            lineTo(19.5f, 17.5f)
            lineTo(4.5f, 17.5f)
            close()
            moveTo(10f, 17.5f)
            arcTo(2f, 2f, 0f, false, false, 14f, 17.5f)
            moveTo(4f, 4f)
            lineTo(20f, 20f)
        }
    }

    val Storage: ImageVector by lazy {
        strokeIcon("Storage") {
            moveTo(4.5f, 6f)
            lineTo(19.5f, 6f)
            lineTo(19.5f, 10.5f)
            lineTo(4.5f, 10.5f)
            close()
            moveTo(4.5f, 13.5f)
            lineTo(19.5f, 13.5f)
            lineTo(19.5f, 18f)
            lineTo(4.5f, 18f)
            close()
            moveTo(7.5f, 8.25f)
            lineTo(8.5f, 8.25f)
            moveTo(7.5f, 15.75f)
            lineTo(8.5f, 15.75f)
        }
    }

    val ArrowBack: ImageVector by lazy {
        strokeIcon("ArrowBack") {
            moveTo(19f, 12f)
            lineTo(5.5f, 12f)
            moveTo(11.5f, 6f)
            lineTo(5.5f, 12f)
            lineTo(11.5f, 18f)
        }
    }

    val Info: ImageVector by lazy {
        strokeIcon("Info") {
            moveTo(12f, 3f)
            arcToRelative(9f, 9f, 0f, true, false, 0f, 18f)
            arcToRelative(9f, 9f, 0f, true, false, 0f, -18f)
            moveTo(12f, 11f)
            lineTo(12f, 16.5f)
            moveTo(12f, 8f)
            lineTo(12f, 8.2f)
        }
    }

    private fun strokeIcon(
        name: String,
        strokeWidth: Float = 1.9f,
        block: PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }.build()

    private fun filledIcon(
        name: String,
        block: PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.White),
            pathFillType = PathFillType.NonZero,
            pathBuilder = block,
        )
    }.build()
}
