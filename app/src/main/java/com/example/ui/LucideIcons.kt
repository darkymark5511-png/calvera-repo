package com.example.ui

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
 * Pure-Kotlin Lucide vector icon builders (24dp viewport, 2dp round stroke)
 * styled for dark translucent tactical HUD & Armory buttons.
 */
object LucideIcons {
    private val stroke = SolidColor(Color.White)
    private val transparent = SolidColor(Color.Transparent)

    private fun buildLucide(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = "Lucide$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = transparent,
                stroke = stroke,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathFillType = PathFillType.NonZero,
                pathBuilder = block
            )
        }.build()

    // Lean Left (CornerUpLeft)
    val CornerUpLeft: ImageVector by lazy {
        buildLucide("CornerUpLeft") {
            moveTo(9f, 14f)
            lineTo(4f, 9f)
            lineTo(9f, 4f)
            moveTo(20f, 20f)
            verticalLineTo(13f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 16f, 9f)
            horizontalLineTo(4f)
        }
    }

    // Lean Right (CornerUpRight)
    val CornerUpRight: ImageVector by lazy {
        buildLucide("CornerUpRight") {
            moveTo(15f, 14f)
            lineTo(20f, 9f)
            lineTo(15f, 4f)
            moveTo(4f, 20f)
            verticalLineTo(13f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 8f, 9f)
            horizontalLineTo(20f)
        }
    }

    // Sprint (Zap)
    val Zap: ImageVector by lazy {
        buildLucide("Zap") {
            moveTo(13f, 2f)
            lineTo(3f, 14f)
            horizontalLineTo(12f)
            lineTo(11f, 22f)
            lineTo(21f, 10f)
            horizontalLineTo(12f)
            close()
        }
    }

    // Squad Command (Users)
    val Users: ImageVector by lazy {
        buildLucide("Users") {
            moveTo(16f, 21f)
            verticalLineTo(19f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 12f, 15f)
            horizontalLineTo(6f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 2f, 19f)
            verticalLineTo(21f)
            moveTo(13f, 7f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 5f, 7f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13f, 7f)
            moveTo(22f, 21f)
            verticalLineTo(19f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 19f, 15.13f)
            moveTo(16f, 3.13f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16f, 10.87f)
        }
    }

    // Crouch (ArrowDownToLine)
    val ArrowDownToLine: ImageVector by lazy {
        buildLucide("ArrowDownToLine") {
            moveTo(12f, 17f)
            verticalLineTo(3f)
            moveTo(6f, 11f)
            lineTo(12f, 17f)
            lineTo(18f, 11f)
            moveTo(19f, 21f)
            horizontalLineTo(5f)
        }
    }

    // Fire (Crosshair)
    val Crosshair: ImageVector by lazy {
        buildLucide("Crosshair") {
            moveTo(22f, 12f)
            arcTo(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = true, 2f, 12f)
            arcTo(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = true, 22f, 12f)
            moveTo(22f, 12f)
            horizontalLineTo(18f)
            moveTo(6f, 12f)
            horizontalLineTo(2f)
            moveTo(12f, 6f)
            verticalLineTo(2f)
            moveTo(12f, 22f)
            verticalLineTo(18f)
        }
    }

    // ADS (Target)
    val Target: ImageVector by lazy {
        buildLucide("Target") {
            moveTo(22f, 12f)
            arcTo(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = true, 2f, 12f)
            arcTo(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = true, 22f, 12f)
            moveTo(18f, 12f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 6f, 12f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 18f, 12f)
            moveTo(14f, 12f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10f, 12f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 14f, 12f)
        }
    }

    // Reload (RotateCw)
    val RotateCw: ImageVector by lazy {
        buildLucide("RotateCw") {
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 18.36f, 5.64f)
            lineTo(21f, 8f)
            moveTo(21f, 3f)
            verticalLineTo(8f)
            horizontalLineTo(16f)
        }
    }

    // Interact (Hand)
    val Hand: ImageVector by lazy {
        buildLucide("Hand") {
            moveTo(18f, 11f)
            verticalLineTo(6f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 14f, 6f)
            moveTo(14f, 10f)
            verticalLineTo(4f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 10f, 4f)
            verticalLineTo(10f)
            moveTo(10f, 10.5f)
            verticalLineTo(6f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 6f, 6f)
            verticalLineTo(14f)
            moveTo(18f, 8f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 22f, 8f)
            verticalLineTo(14f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14f, 22f)
            horizontalLineTo(12f)
            curveTo(9.2f, 22f, 7.5f, 21.14f, 5.59f, 19.2f)
            lineTo(3.41f, 17f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.24f, 14.17f)
            lineTo(8f, 16f)
        }
    }

    // Medkit (HeartPulse)
    val HeartPulse: ImageVector by lazy {
        buildLucide("HeartPulse") {
            moveTo(19f, 14f)
            curveTo(20.49f, 12.54f, 22f, 10.79f, 22f, 8.5f)
            arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 16.5f, 3f)
            curveTo(14.74f, 3f, 13.5f, 3.5f, 12f, 5f)
            curveTo(10.5f, 3.5f, 9.26f, 3f, 7.5f, 3f)
            arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 2f, 8.5f)
            curveTo(2f, 10.8f, 3.5f, 12.55f, 5f, 14f)
            lineTo(12f, 21f)
            close()
            moveTo(3.22f, 12f)
            horizontalLineTo(9.5f)
            lineTo(11f, 10f)
            lineTo(13f, 14.5f)
            lineTo(14.5f, 12f)
            horizontalLineTo(20.78f)
        }
    }

    // Radio TOC (Radio)
    val Radio: ImageVector by lazy {
        buildLucide("Radio") {
            moveTo(4.9f, 19.1f)
            curveTo(1f, 15.2f, 1f, 8.8f, 4.9f, 4.9f)
            moveTo(7.8f, 16.2f)
            curveTo(5.5f, 13.9f, 5.5f, 10.1f, 7.8f, 7.8f)
            moveTo(16.2f, 7.8f)
            curveTo(18.5f, 10.1f, 18.5f, 13.9f, 16.2f, 16.2f)
            moveTo(19.1f, 4.9f)
            curveTo(23f, 8.8f, 23f, 15.1f, 19.1f, 19f)
            moveTo(14f, 12f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10f, 12f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 14f, 12f)
        }
    }

    // Map / Waypoint (MapPin)
    val MapPin: ImageVector by lazy {
        buildLucide("MapPin") {
            moveTo(20f, 10f)
            curveTo(20f, 16f, 12f, 22f, 12f, 22f)
            reflectiveCurveTo(4f, 16f, 4f, 10f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 20f, 10f)
            close()
            moveTo(15f, 10f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9f, 10f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15f, 10f)
        }
    }

    // Pause (Pause)
    val Pause: ImageVector by lazy {
        buildLucide("Pause") {
            moveTo(8f, 4f)
            horizontalLineTo(6f)
            verticalLineTo(20f)
            horizontalLineTo(8f)
            close()
            moveTo(18f, 4f)
            horizontalLineTo(16f)
            verticalLineTo(20f)
            horizontalLineTo(18f)
            close()
        }
    }

    // Swap Weapon (Repeat)
    val Repeat: ImageVector by lazy {
        buildLucide("Repeat") {
            moveTo(17f, 2f)
            lineTo(21f, 6f)
            lineTo(17f, 10f)
            moveTo(3f, 11f)
            verticalLineTo(9f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 7f, 5f)
            horizontalLineTo(21f)
            moveTo(7f, 22f)
            lineTo(3f, 18f)
            lineTo(7f, 14f)
            moveTo(21f, 13f)
            verticalLineTo(15f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17f, 19f)
            horizontalLineTo(3f)
        }
    }

    // Grenade (Bomb)
    val Bomb: ImageVector by lazy {
        buildLucide("Bomb") {
            moveTo(18f, 13f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 2f, 13f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 18f, 13f)
            moveTo(14.35f, 4.65f)
            lineTo(16.3f, 2.7f)
            arcTo(2.41f, 2.41f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.7f, 2.7f)
            lineTo(21.3f, 4.3f)
            arcTo(2.41f, 2.41f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21.3f, 7.7f)
            lineTo(19.35f, 9.65f)
            moveTo(15f, 13f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 11f, 9f)
        }
    }

    // Tools / Tactical Optics (Flashlight)
    val Flashlight: ImageVector by lazy {
        buildLucide("Flashlight") {
            moveTo(18f, 6f)
            curveTo(18f, 8f, 16f, 10f, 16f, 12f)
            verticalLineTo(20f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14f, 22f)
            horizontalLineTo(10f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 8f, 20f)
            verticalLineTo(12f)
            curveTo(8f, 10f, 6f, 8f, 6f, 6f)
            verticalLineTo(2f)
            horizontalLineTo(18f)
            close()
            moveTo(6f, 6f)
            horizontalLineTo(18f)
            moveTo(12f, 12f)
            verticalLineTo(13f)
        }
    }

    // Sliders / Armory Tuning & Door Actions (SlidersHorizontal)
    val SlidersHorizontal: ImageVector by lazy {
        buildLucide("SlidersHorizontal") {
            moveTo(21f, 4f)
            horizontalLineTo(14f)
            moveTo(10f, 4f)
            horizontalLineTo(3f)
            moveTo(21f, 12f)
            horizontalLineTo(12f)
            moveTo(8f, 12f)
            horizontalLineTo(3f)
            moveTo(21f, 20f)
            horizontalLineTo(16f)
            moveTo(12f, 20f)
            horizontalLineTo(3f)
            moveTo(14f, 2f)
            verticalLineTo(6f)
            moveTo(8f, 10f)
            verticalLineTo(14f)
            moveTo(16f, 18f)
            verticalLineTo(22f)
        }
    }

    // Admin Shield (ShieldAlert)
    val ShieldAlert: ImageVector by lazy {
        buildLucide("ShieldAlert") {
            moveTo(12f, 22f)
            reflectiveCurveTo(20f, 18f, 20f, 12f)
            verticalLineTo(5f)
            lineTo(12f, 2f)
            lineTo(4f, 5f)
            verticalLineTo(12f)
            curveTo(4f, 18f, 12f, 22f, 12f, 22f)
            close()
            moveTo(12f, 8f)
            verticalLineTo(12f)
            moveTo(12f, 16f)
            horizontalLineTo(12.01f)
        }
    }

    // Google OAuth / Verified Operator (UserCheck)
    val UserCheck: ImageVector by lazy {
        buildLucide("UserCheck") {
            moveTo(16f, 21f)
            verticalLineTo(19f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 12f, 15f)
            horizontalLineTo(6f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 2f, 19f)
            verticalLineTo(21f)
            moveTo(13f, 7f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 5f, 7f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13f, 7f)
            moveTo(16f, 11f)
            lineTo(18f, 13f)
            lineTo(22f, 9f)
        }
    }
}
